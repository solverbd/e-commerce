package com.zeronotzeroit.zcommerce.studio.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.zeronotzeroit.zcommerce.notifications.CommerceEvents;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Ledger {
    private final CommerceEvents notices;

    final MarketRepository db;

    Ledger(MarketRepository d, CommerceEvents notices) {
        db = d;
        this.notices = notices;
    }

    record Leg(String code, BigDecimal dr, BigDecimal cr, String party) {}

    static Leg dr(String code, Object n) {
        return new Leg(code, amount(n), BigDecimal.ZERO, "");
    }

    static Leg cr(String code, Object n) {
        return new Leg(code, BigDecimal.ZERO, amount(n), "");
    }

    @Transactional
    String post(String ref, LocalDate date, String memo, List<Leg> legs) {
        var policy = db.one("SELECT books_closed FROM market_policy WHERE id=1 FOR UPDATE");
        var old = db.rows("SELECT id FROM gl_entries WHERE source_ref=?", ref);
        if (!old.isEmpty()) return val(old.get(0), "id");
        require(
            !date.isAfter(today()) &&
                (policy.get("booksClosed") == null || date.isAfter(day(val(policy, "booksClosed")))),
            "Posting date is in the future or in a closed period."
        );
        var nonzero = legs
            .stream()
            .filter(l -> l.dr.signum() != 0 || l.cr.signum() != 0)
            .toList();
        require(nonzero.size() >= 2, "At least two posting lines are required.");
        BigDecimal total = BigDecimal.ZERO;
        for (var l : nonzero) {
            require(
                l.dr.signum() >= 0 && l.cr.signum() >= 0 && (l.dr.signum() == 0) ^ (l.cr.signum() == 0),
                "Each line must contain only a debit or a credit."
            );
            db.one("SELECT code FROM gl_accounts WHERE code=?", l.code);
            total = total.add(l.dr).subtract(l.cr);
        }
        require(total.signum() == 0, "Debits and credits must balance exactly.");
        var id = number("JE");
        db.write("INSERT INTO gl_entries(id,source_ref,entry_day,memo) VALUES(?,?,?,?)", id, ref, date, memo);
        int n = 0;
        for (var l : nonzero)
            db.write("INSERT INTO gl_lines VALUES(?,?,?,?,?,?)", id, ++n, l.code, l.party, l.dr, l.cr);
        notices.business("journal.posted",id,id);
        return id;
    }

    @Transactional
    String manual(Map<String, Object> b) {
        String key = field(b, "requestKey", 32, 64);
        require(
            b.get("lines") instanceof List<?> l && l.size() >= 2 && l.size() <= 50,
            "Use 2–50 journal lines."
        );
        var legs = new ArrayList<Leg>();
        for (Object x : (List<?>) b.get("lines")) {
            require(x instanceof Map, "Invalid line.");
            @SuppressWarnings("unchecked")
            var l = (Map<String, Object>) x;
            legs.add(
                new Leg(
                    field(l, "account", 1, 8),
                    amount(l.get("debit")),
                    amount(l.get("credit")),
                    field(l, "party", 0, 100)
                )
            );
        }
        return post("manual:" + key, day(val(b, "date")), field(b, "memo", 3, 240), legs);
    }

    @Transactional
    String reverse(String id) {
        var e = db.one("SELECT * FROM gl_entries WHERE id=? FOR UPDATE", id);
        require(
            val(e, "sourceRef").startsWith("manual:"),
            "Reverse originating documents through their own workflow."
        );
        return post(
            "reverse:" + id,
            today(),
            "Reversal of " + id,
            db
                .rows("SELECT * FROM gl_lines WHERE entry_id=?", id)
                .stream()
                .map(l ->
                    new Leg(
                        val(l, "accountCode"),
                        amount(l.get("credit")),
                        amount(l.get("debit")),
                        val(l, "party")
                    )
                )
                .toList()
        );
    }

    public void deposit(String id, Object total) {
        post("deposit:" + id, today(), "Prepayment for " + id, List.of(dr("1010", total), cr("2100", total)));
    }

    public void voidDeposit(String id, Object total) {
        if (db.count("SELECT COUNT(*) FROM gl_entries WHERE source_ref=?", "deposit:" + id) > 0) post(
            "refund:" + id,
            today(),
            "Voided demo advance " + id,
            List.of(dr("2100", total), cr("1010", total))
        );
    }

    public void delivered(Map<String, Object> o) {
        String id = val(o, "id");
        var ts = db.rows("SELECT * FROM sale_terms WHERE order_id=?", id);
        var t = ts.isEmpty()
            ? Map.<String, Object>of("vendorMode", "Multi", "commissionPct", 0, "costTotal", 0)
            : ts.get(0);
        var legs = new ArrayList<Leg>();
        boolean cod = "COD".equals(o.get("paymentMethod"));
        legs.add(
            dr(
                cod
                    ? "1000"
                    : db.count("SELECT COUNT(*) FROM gl_entries WHERE source_ref=?", "deposit:" + id) > 0
                      ? "2100"
                      : "1010",
                o.get("total")
            )
        );
        // Store-funded vouchers: vendor merchandise dues and commission remain on gross prices.
        legs.add(dr("5300", o.get("discount")));
        legs.add(cr("4200", o.get("delivery")));
        if ("Multi".equals(t.get("vendorMode"))) {
            for (var v : db.rows(
                "SELECT vendor_id,SUM(price*quantity) AS gross FROM order_lines WHERE order_id=? GROUP BY vendor_id",
                id
            )) {
                var gross = amount(v.get("gross"));
                var commission = gross
                    .multiply(amount(t.get("commissionPct")))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                legs.add(cr("4100", commission));
                legs.add(new Leg("2000", BigDecimal.ZERO, gross.subtract(commission), val(v, "vendorId")));
            }
        } else {
            legs.add(cr("4000", o.get("subtotal")));
            legs.add(dr("5000", t.get("costTotal")));
            legs.add(cr("1200", t.get("costTotal")));
        }
        post("delivery:" + id, today(), "Delivered sale " + id, legs);
    }

    public List<Map<String, Object>> balance(LocalDate from, LocalDate to) {
        return db.rows(
            "SELECT a.code,a.name,a.kind,COALESCE(s.dr,0) AS debit,COALESCE(s.cr,0) AS credit,COALESCE(s.dr,0)-COALESCE(s.cr,0) AS net FROM gl_accounts a LEFT JOIN (SELECT l.account_code,SUM(l.debit) AS dr,SUM(l.credit) AS cr FROM gl_lines l JOIN gl_entries e ON e.id=l.entry_id WHERE e.entry_day BETWEEN ? AND ? GROUP BY l.account_code) s ON s.account_code=a.code ORDER BY a.code",
            from,
            to
        );
    }
}
