package com.fruitpop.market;

import static com.fruitpop.market.Data.*;
import static com.fruitpop.market.Studio.*;

import jakarta.servlet.http.HttpServletRequest;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff/studio")
class StudioController {

    final Data db;
    final StaffAccess auth;
    final Ledger ledger;
    final Documents docs;
    final Studio studio;

    StudioController(Data d, StaffAccess a, Ledger l, Documents docs, Studio s) {
        db = d;
        auth = a;
        ledger = l;
        this.docs = docs;
        studio = s;
    }

    @GetMapping("/books")
    Object books(HttpServletRequest r) {
        auth.owner(r);
        return Map.of(
            "accounts",
            db.rows("SELECT * FROM gl_accounts ORDER BY code"),
            "balances",
            ledger.balance(LocalDate.of(1900, 1, 1), today()),
            "vendors",
            db.rows(
                "SELECT s.id,s.name,COALESCE(SUM(l.credit-l.debit),0) AS outstanding FROM shops s LEFT JOIN gl_lines l ON l.party=s.id AND l.account_code='2000' GROUP BY s.id,s.name ORDER BY s.name"
            ),
            "entries",
            db.rows(
                "SELECT e.*,SUM(l.debit) AS amount FROM gl_entries e JOIN gl_lines l ON l.entry_id=e.id GROUP BY e.id,e.source_ref,e.entry_day,e.memo,e.created_at ORDER BY e.created_at DESC,e.id DESC LIMIT 100"
            ),
            "policy",
            studio.policy()
        );
    }

    @PostMapping("/settle")
    @Transactional
    Object settle(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        studio.lockPolicy();
        String vendor = field(b, "vendorId", 1, 42),
            ref = "settle:" + field(b, "requestKey", 32, 64);
        var old = db.rows("SELECT id FROM gl_entries WHERE source_ref=?", ref);
        if (!old.isEmpty()) return old.get(0);
        var shop = db.one("SELECT name FROM shops WHERE id=?", vendor);
        var due = new BigDecimal(
            val(
                db.one(
                    "SELECT COALESCE(SUM(credit-debit),0) AS due FROM gl_lines WHERE account_code='2000' AND party=?",
                    vendor
                ),
                "due"
            )
        );
        var n = amount(b.get("amount"));
        require(
            n.signum() > 0 && n.compareTo(due) <= 0,
            "Payout must not exceed the outstanding vendor balance."
        );
        String id = ledger.post(
            ref,
            today(),
            "Vendor settlement · " + shop.get("name"),
            List.of(new Ledger.Leg("2000", n, BigDecimal.ZERO, vendor), Ledger.cr("1010", n))
        );
        return Map.of("id", id);
    }

    @GetMapping("/journal/{id}")
    Object entry(@PathVariable String id, HttpServletRequest r) {
        auth.owner(r);
        return db.rows(
            "SELECT l.*,a.name FROM gl_lines l JOIN gl_accounts a ON a.code=l.account_code WHERE entry_id=? ORDER BY line_no",
            id
        );
    }

    @PostMapping("/journal")
    Object post(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        return Map.of("id", ledger.manual(b));
    }

    @PostMapping("/journal/{id}/reverse")
    Object reverse(@PathVariable String id, HttpServletRequest r) {
        auth.owner(r);
        return Map.of("id", ledger.reverse(id));
    }

    @PostMapping("/close-period")
    @Transactional
    Object closePeriod(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        var cfg = db.one("SELECT books_closed FROM market_policy WHERE id=1 FOR UPDATE");
        LocalDate end = day(val(b, "through"));
        require(
            end.isBefore(today()) &&
                (cfg.get("booksClosed") == null || end.isAfter(day(val(cfg, "booksClosed")))),
            "Choose a completed period after the last close."
        );
        db.write("UPDATE market_policy SET books_closed=? WHERE id=1", end);
        return Map.of("closed", end);
    }

    @PostMapping("/templates")
    @Transactional
    Object template(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        studio.lockPolicy();
        String id = val(b, "id"),
            title = field(b, "title", 2, 60),
            layout = val(b, "layoutName"),
            heading = field(b, "heading", 0, 90),
            footer = field(b, "footerNote", 0, 300),
            accent = color(val(b, "accent"));
        require(LAYOUTS.contains(layout), "Choose a base layout.");
        boolean a = yes(b, "showAddress"),
            w = yes(b, "showWeights"),
            p = yes(b, "priceFirst");
        require(
            db.count("SELECT COUNT(*) FROM stationery_templates WHERE title=? AND id<>?", title, id) == 0,
            "A template with this name already exists."
        );
        if (id.isEmpty()) {
            id = id();
            db.write(
                "INSERT INTO stationery_templates VALUES(?,?,?,?,?,?,?,?,?,false)",
                id,
                title,
                layout,
                heading,
                footer,
                accent,
                a,
                w,
                p
            );
        } else {
            db.one("SELECT id FROM stationery_templates WHERE id=?", id);
            db.write(
                "UPDATE stationery_templates SET title=?,layout_name=?,heading=?,footer_note=?,accent=?,show_address=?,show_weights=?,price_first=? WHERE id=?",
                title,
                layout,
                heading,
                footer,
                accent,
                a,
                w,
                p,
                id
            );
        }
        return Map.of("id", id);
    }

    @GetMapping("/documents")
    Object docs(HttpServletRequest r) {
        auth.owner(r);
        return db.rows("SELECT * FROM trade_docs ORDER BY issue_day DESC,id DESC LIMIT 250");
    }

    @GetMapping("/documents/{id}")
    Object detail(@PathVariable String id, HttpServletRequest r) {
        auth.owner(r);
        return docs.detail(id);
    }

    @PostMapping("/documents")
    Object create(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        return docs.create(b);
    }

    @PostMapping("/documents/{id}")
    Object update(@PathVariable String id, @RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        return docs.transition(id, val(b, "action"));
    }

    @GetMapping("/team")
    Object team(HttpServletRequest r) {
        auth.owner(r);
        return Map.of(
            "people",
            db.rows(
                "SELECT id,name,email,designation,department,joined_on,salary,active,support_agent FROM employees ORDER BY name"
            ),
            "attendance",
            db.rows(
                "SELECT t.*,e.name FROM attendance t JOIN employees e ON e.id=t.employee_id ORDER BY t.work_day DESC,e.name LIMIT 100"
            ),
            "payroll",
            db.rows(
                "SELECT p.*,e.name FROM payroll p JOIN employees e ON e.id=p.employee_id ORDER BY pay_month DESC,e.name LIMIT 100"
            )
        );
    }

    @PostMapping("/team")
    @Transactional
    Object person(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        String id = val(b, "id"),
            name = field(b, "name", 2, 90),
            email = email(b),
            title = field(b, "designation", 2, 80),
            dept = field(b, "department", 2, 80),
            pw = field(b, "password", 0, 180);
        boolean agent = yes(b, "supportAgent");
        var salary = amount(b.get("salary"));
        require(salary.compareTo(BigDecimal.valueOf(10000000)) <= 0, "Salary exceeds limit.");
        require(pw.isEmpty() || pw.length() >= 12, "Agent password must have at least 12 characters.");
        boolean fresh = id.isEmpty();
        if (fresh) id = id();
        var old = fresh
            ? Map.<String, Object>of()
            : db.one("SELECT * FROM employees WHERE id=? FOR UPDATE", id);
        String hash = pw.isEmpty() ? val(old, "passwordHash") : StaffAccess.hash(pw);
        require(!agent || !hash.isEmpty(), "Set a password for representative access.");
        require(
            db.count("SELECT COUNT(*) FROM employees WHERE email=? AND id<>?", email, id) == 0,
            "Employee email already in use."
        );
        var joined = day(val(b, "joinedOn"));
        if (fresh) db.write(
            "INSERT INTO employees VALUES(?,?,?,?,?,?,?,?,?,?)",
            id,
            name,
            email,
            title,
            dept,
            joined,
            salary,
            yes(b, "active"),
            agent,
            hash
        );
        else db.write(
            "UPDATE employees SET name=?,email=?,designation=?,department=?,joined_on=?,salary=?,active=?,support_agent=?,password_hash=? WHERE id=?",
            name,
            email,
            title,
            dept,
            joined,
            salary,
            yes(b, "active"),
            agent,
            hash,
            id
        );
        if (!pw.isBlank() || !yes(b, "active") || !agent) auth.revoke("rep:" + id);
        return Map.of("id", id);
    }

    @PostMapping("/attendance")
    Object attendance(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        String id = val(b, "employeeId"),
            status = val(b, "presence");
        var e = db.one("SELECT joined_on FROM employees WHERE active=true AND id=?", id);
        var d = day(val(b, "day"));
        require(
            !d.isAfter(today()) &&
                !d.isBefore(day(val(e, "joinedOn"))) &&
                List.of("Present", "Absent", "Leave").contains(status),
            "Check the work date and attendance status."
        );
        db.write(
            "INSERT INTO attendance VALUES(?,?,?) ON DUPLICATE KEY UPDATE presence=?",
            id,
            d,
            status,
            status
        );
        return Map.of("ok", true);
    }

    @PostMapping("/payroll")
    @Transactional
    Object pay(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        String id = val(b, "employeeId"),
            month = val(b, "month");
        var e = db.one("SELECT * FROM employees WHERE id=? AND active=true FOR UPDATE", id);
        YearMonth m;
        try {
            m = YearMonth.parse(month);
        } catch (Exception x) {
            throw bad("Choose a payroll month.");
        }
        require(
            !m.isAfter(YearMonth.from(today())) && !m.isBefore(YearMonth.from(day(val(e, "joinedOn")))),
            "Month must fall within employment."
        );
        require(
            db.count("SELECT COUNT(*) FROM payroll WHERE employee_id=? AND pay_month=?", id, month) == 0,
            "Payroll already recorded for this month."
        );
        var n = amount(e.get("salary"));
        require(n.signum() > 0, "Set a monthly salary first.");
        String ref = ledger.post(
            "payroll:" + id + ":" + month,
            today(),
            "Payroll · " + e.get("name") + " · " + month,
            List.of(Ledger.dr("5100", n), Ledger.cr("1010", n))
        );
        db.write("INSERT INTO payroll VALUES(?,?,?,?)", id, month, n, ref);
        return Map.of("entry", ref);
    }

    @GetMapping("/reviews")
    Object reviews(HttpServletRequest r) {
        auth.owner(r);
        return db.rows(
            "SELECT r.*,f.name FROM fruit_reviews r JOIN fruits f ON f.id=r.product_id ORDER BY r.created_at DESC LIMIT 250"
        );
    }

    @PostMapping("/reviews/{id}")
    Object moderate(@PathVariable String id, @RequestBody Map<String, Object> b, HttpServletRequest r) {
        auth.owner(r);
        String s = val(b, "state");
        require(List.of("Published", "Hidden").contains(s), "Choose publish or hide.");
        db.one("SELECT id FROM fruit_reviews WHERE id=?", id);
        db.write("UPDATE fruit_reviews SET state_name=? WHERE id=?", s, id);
        return Map.of("ok", true);
    }
}
