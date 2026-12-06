package com.zeronotzeroit.zcommerce.studio.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.zeronotzeroit.zcommerce.notifications.CommerceEvents;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.utility.MarketRules;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Issued documents and their printable appearance are snapshots, never live catalog projections. */
@Service
public class Documents {
    private final CommerceEvents notices;
    private final MoneyReceipts receipts;

    final MarketRepository db;
    final Ledger ledger;
    final Studio studio;

    Documents(MarketRepository d, Ledger l, Studio s, CommerceEvents notices, MoneyReceipts receipts) {
        db = d;
        ledger = l;
        studio = s;
        this.notices = notices;
        this.receipts = receipts;
    }

    Map<String, Object> appearance(String id) {
        var rows = db.rows(
            "SELECT template_label,show_address,show_weights,price_first FROM doc_appearance WHERE doc_id=?",
            id
        );
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    void freezeStyle(String id, Map<String, Object> s) {
        if (!s.isEmpty()) db.write(
            "INSERT INTO doc_appearance VALUES(?,?,?,?,?)",
            id,
            s.getOrDefault("templateLabel", s.get("title")),
            yes(s, "showAddress"),
            yes(s, "showWeights"),
            yes(s, "priceFirst")
        );
    }

    public Map<String, Object> detail(String id) {
        var d = db.one(
            "SELECT d.*,d.subtotal+d.delivery-d.total AS discount FROM trade_docs d WHERE id=?",
            id
        );
        if ("Invoice".equals(d.get("kind")) && "Paid".equals(d.get("stateName"))) {
            d.put("moneyReceipts",d.get("orderId")==null ? receipts.forInvoice(id) : receipts.forOrder(val(d,"orderId")));
        }
        d.put("appearance", appearance(id));
        d.put("lines", db.rows("SELECT * FROM trade_lines WHERE doc_id=? ORDER BY line_no", id));
        return d;
    }

    @Transactional
    Map<String, Object> create(Map<String, Object> b) {
        String kind = val(b, "kind");
        require(List.of("Quotation", "Invoice").contains(kind), "Select a document type.");
        var cfg = studio.publicSettings();
        var p = studio.policy();
        String layout = val(b, "layout");
        if (layout.isEmpty()) layout = val(p, "invoiceStyle");
        require(LAYOUTS.contains(layout), "Unknown document template.");
        String customer = field(b, "customer", 2, 90),
            address = field(b, "address", 0, 400),
            heading = field(b, "heading", 0, 90),
            footer = b.containsKey("footer") ? field(b, "footer", 0, 300) : val(p, "invoiceFooter");
        var style = val(b, "templateId").isEmpty()
            ? Map.<String, Object>of()
            : db.one("SELECT * FROM stationery_templates WHERE id=?", val(b, "templateId"));
        String accent = val(b, "accent").isEmpty() ? val(cfg, "accent") : val(b, "accent");
        if (!style.isEmpty()) {
            layout = val(style, "layoutName");
            if (heading.isEmpty()) heading = val(style, "heading");
            if (!b.containsKey("footer")) footer = val(style, "footerNote");
            if (!b.containsKey("accent")) accent = val(style, "accent");
        }
        LocalDate valid = kind.equals("Quotation") ? day(val(b, "validUntil")) : null;
        require(valid == null || !valid.isBefore(today()), "Quotation expiry cannot be in the past.");
        require(
            b.get("lines") instanceof List<?> ls && !ls.isEmpty() && ls.size() <= 50,
            "Choose 1–50 items."
        );
        List<Map<String, Object>> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        long weight = 0;
        for (Object x : (List<?>) b.get("lines")) {
            require(x instanceof Map, "Invalid document line.");
            @SuppressWarnings("unchecked")
            var l = (Map<String, Object>) x;
            int q = num(l, "quantity", 1, 9999);
            String desc, unit;
            BigDecimal price;
            int grams;
            if (!val(l, "productId").isEmpty()) {
                var f = db.one(
                    "SELECT f.*,s.active FROM fruits f JOIN shops s ON s.id=f.vendor_id WHERE f.id=?",
                    val(l, "productId")
                );
                require(
                    yes(f, "listed") && yes(f, "active") && eligible(cfg, f.get("vendorId")),
                    "This product is unavailable in the current market."
                );
                desc = val(f, "name");
                unit = val(f, "unit");
                price = amount(f.get("price"));
                grams = (int) f.get("weightGrams");
            } else {
                desc = field(l, "description", 2, 100);
                unit = val(l, "unit");
                grams = grams(unit, num(l, "weightGrams", 1, 100000));
                price = amount(l.get("price"));
                require(
                    price.signum() > 0 && price.compareTo(BigDecimal.valueOf(1000000)) <= 0,
                    "Enter a valid line price."
                );
            }
            subtotal = subtotal.add(price.multiply(BigDecimal.valueOf(q)));
            weight += (long) q * grams;
            lines.add(
                Map.of("description", desc, "unit", unit, "quantity", q, "price", price, "weightGrams", grams)
            );
        }
        var fee = amount(MarketRules.fee(cfg, subtotal, weight));
        String id = number(kind.equals("Invoice") ? "INV" : "QT");
        insert(
            id,
            kind,
            kind.equals("Invoice") ? "Issued" : "Open",
            null,
            null,
            customer,
            address,
            valid,
            layout,
            val(cfg, "name"),
            color(accent),
            heading.isEmpty() ? kind : heading,
            footer,
            subtotal,
            fee,
            subtotal.add(fee),
            weight,
            lines
        );
        notices.business(kind.toLowerCase(Locale.ROOT)+".issued",id,id);
        freezeStyle(id, style);
        if (kind.equals("Invoice")) accrue(id, subtotal, fee);
        return detail(id);
    }

    private void insert(
        String id,
        String kind,
        String state,
        String order,
        String quote,
        String customer,
        String address,
        LocalDate valid,
        String layout,
        String brand,
        String accent,
        String heading,
        String footer,
        BigDecimal sub,
        BigDecimal fee,
        BigDecimal total,
        long weight,
        List<Map<String, Object>> lines
    ) {
        db.write(
            "INSERT INTO trade_docs VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            id,
            kind,
            state,
            order,
            quote,
            customer,
            address,
            today(),
            valid,
            layout,
            brand,
            accent,
            heading,
            footer,
            sub,
            fee,
            total,
            weight
        );
        int n = 0;
        for (var l : lines)
            db.write(
                "INSERT INTO trade_lines VALUES(?,?,?,?,?,?,?)",
                id,
                ++n,
                l.get("description"),
                l.get("quantity"),
                l.get("unit"),
                l.get("weightGrams"),
                l.get("price")
            );
    }

    private void accrue(String id, BigDecimal subtotal, BigDecimal fee) {
        ledger.post(
            "invoice:" + id,
            today(),
            "Issued standalone invoice " + id,
            List.of(Ledger.dr("1100", subtotal.add(fee)), Ledger.cr("4000", subtotal), Ledger.cr("4200", fee))
        );
    }

    public void forOrder(Map<String, Object> o) {
        String oid = val(o, "id");
        if (db.count("SELECT COUNT(*) FROM trade_docs WHERE order_id=?", oid) > 0) return;
        var p = studio.policy();
        var ls = db.rows(
            "SELECT name AS description,quantity,unit,weight_grams,price FROM order_lines WHERE order_id=? ORDER BY name",
            oid
        );
        long g = ls
            .stream()
            .mapToLong(l -> (long) (int) l.get("quantity") * (int) l.get("weightGrams"))
            .sum();
        var defs = db.rows("SELECT * FROM stationery_templates WHERE is_default=true");
        var style = defs.isEmpty() ? Map.<String, Object>of() : defs.get(0);
        String invoice = number("INV");
        insert(
            invoice,
            "Invoice",
            "Paid",
            oid,
            null,
            val(o, "customerName"),
            val(o, "address") + ", " + val(o, "area"),
            null,
            (String) style.getOrDefault("layoutName", p.get("invoiceStyle")),
            val(db.settings(), "name"),
            (String) style.getOrDefault("accent", p.get("accent")),
            val(style, "heading").isEmpty() ? "Sales invoice" : val(style, "heading"),
            (String) style.getOrDefault("footerNote", p.get("invoiceFooter")),
            amount(o.get("subtotal")),
            amount(o.get("delivery")),
            amount(o.get("total")),
            g,
            ls
        );
        notices.business("invoice.issued",invoice,invoice);
        freezeStyle(invoice, style);
    }

    @Transactional
    Map<String, Object> transition(String id, String action) {
        var d = db.one("SELECT * FROM trade_docs WHERE id=? FOR UPDATE", id);
        String state = val(d, "stateName");
        var sub = amount(d.get("subtotal"));
        var fee = amount(d.get("delivery"));
        if (action.equals("Convert")) {
            var existing = db.rows("SELECT id FROM trade_docs WHERE quote_id=?", id);
            if (!existing.isEmpty()) return detail(val(existing.get(0), "id"));
            require(
                "Quotation".equals(d.get("kind")) &&
                    state.equals("Open") &&
                    !day(val(d, "validUntil")).isBefore(today()),
                "Only an unexpired open quotation can be accepted."
            );
            String inv = number("INV");
            insert(
                inv,
                "Invoice",
                "Issued",
                null,
                id,
                val(d, "customer"),
                val(d, "address"),
                null,
                val(d, "layoutName"),
                val(d, "brand"),
                val(d, "accent"),
                "Sales invoice",
                val(d, "footerNote"),
                sub,
                fee,
                sub.add(fee),
                ((Number) d.get("totalGrams")).longValue(),
                db.rows("SELECT * FROM trade_lines WHERE doc_id=? ORDER BY line_no", id)
            );
            notices.business("quotation.accepted",id,id);
            notices.business("invoice.issued",inv,inv);
            freezeStyle(inv, appearance(id));
            accrue(inv, sub, fee);
            db.write("UPDATE trade_docs SET state_name='Accepted' WHERE id=?", id);
            return detail(inv);
        }
        if (action.equals("Paid")) {
            require(
                "Invoice".equals(d.get("kind")) && state.equals("Issued") && d.get("orderId") == null,
                "Only an outstanding standalone invoice can be collected."
            );
            ledger.post(
                "collection:" + id,
                today(),
                "Invoice collection " + id,
                List.of(Ledger.dr("1000", d.get("total")), Ledger.cr("1100", d.get("total")))
            );
        } else if (action.equals("Void")) {
            require(List.of("Issued", "Open").contains(state), "This document cannot be voided.");
            if (state.equals("Issued")) ledger.post(
                "void:" + id,
                today(),
                "Void invoice " + id,
                List.of(Ledger.dr("4000", sub), Ledger.dr("4200", fee), Ledger.cr("1100", d.get("total")))
            );
        } else throw bad("Invalid document action.");
        db.write("UPDATE trade_docs SET state_name=? WHERE id=?", action, id);
        notices.business("document."+action.toLowerCase(Locale.ROOT),id,id);
        return detail(id);
    }
}
