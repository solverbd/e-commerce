package com.zeronotzeroit.zcommerce.reports.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.zeronotzeroit.zcommerce.notifications.CommerceEvents;
import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.reports.service.ReportService;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.studio.service.impl.Ledger;
import com.zeronotzeroit.zcommerce.studio.service.impl.MoneyReceipts;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

/** All exports use explicit projections: no passwords, bearer tokens, addresses or provider secrets. */
@Service
class ReportServiceImpl implements ReportService {
    private final CommerceEvents notices;

    final MarketRepository db;
    final Ledger ledger;

    ReportServiceImpl(MarketRepository d, Ledger l, CommerceEvents notices) {
        db = d;
        ledger = l;
        this.notices = notices;
    }

    record Spec(String title, String columns, String query, String dateCol, String sort) {}

    static final Map<String, Spec> specs = new LinkedHashMap<>();

    static void add(String k, String title, String cols, String sql, String date, String sort) {
        specs.put(k, new Spec(title, cols, sql, date, sort));
    }

    static {
        add(
            "orders",
            "Sales orders",
            "id customerName status subtotal discount delivery total createdAt",
            "SELECT id,customer_name,status,subtotal,subtotal+delivery-total AS discount,delivery,total,created_at FROM market_orders",
            "created_at",
            "created_at,id"
        );
        add(
            "items",
            "Product sales",
            "orderId name vendorName quantity unit price amount",
            "SELECT l.order_id,l.name,l.vendor_name,l.quantity,l.unit,l.price,l.quantity*l.price AS amount FROM order_lines l JOIN market_orders o ON o.id=l.order_id AND o.status='Delivered'",
            "o.created_at",
            "o.created_at,l.order_id,l.product_id"
        );
        add(
            "payments",
            "Payments & collections",
            "id paymentMethod paymentStatus paymentMode total createdAt",
            "SELECT id,payment_method,payment_status,payment_mode,total,created_at FROM market_orders",
            "created_at",
            "created_at,id"
        );
        add(
            "shipping",
            "Courier bookings",
            "orderId provider modeName status referenceNo createdAt",
            "SELECT order_id,provider,mode_name,status,reference_no,created_at FROM shipments",
            "created_at",
            "created_at,order_id"
        );
        add(
            "inventory",
            "Stock on hand",
            "name vendorName unit weightGrams stock price",
            "SELECT f.name,s.name AS vendor_name,f.unit,f.weight_grams,f.stock,f.price FROM fruits f JOIN shops s ON s.id=f.vendor_id",
            "",
            "f.name"
        );
        add(
            "alerts",
            "Stock warnings",
            "name vendorName stock warnAt unit",
            "SELECT f.name,s.name AS vendor_name,f.stock,COALESCE(r.warn_at,20) AS warn_at,f.unit FROM fruits f JOIN shops s ON s.id=f.vendor_id LEFT JOIN fruit_rules r ON r.product_id=f.id WHERE f.stock<=COALESCE(r.warn_at,20)",
            "",
            "f.stock,f.name"
        );
        add(
            "customers",
            "Customer directory",
            "name phone area",
            "SELECT name,phone,area FROM customers",
            "",
            "name,phone"
        );
        add(
            "shops",
            "Vendor directory",
            "name location active",
            "SELECT name,location,active FROM shops",
            "",
            "name"
        );
        add(
            "journal",
            "General ledger",
            "entryDay id sourceRef memo accountCode name party debit credit",
            "SELECT e.entry_day,e.id,e.source_ref,e.memo,l.account_code,a.name,l.party,l.debit,l.credit FROM gl_entries e JOIN gl_lines l ON l.entry_id=e.id JOIN gl_accounts a ON a.code=l.account_code",
            "e.entry_day",
            "e.entry_day,e.id,l.line_no"
        );
        add("receipts", "Money receipt register", "entryDay receiptNo sourceRef memo amount state environment",
            MoneyReceipts.registerQuery(), "r.entry_day", "r.entry_day,r.receipt_no");
        add("trial", "Trial balance", "code name kind debit credit balanceDebit balanceCredit", "", "", " ");
        add("profit", "Profit & loss", "code name kind amount", "", "", "");
        add("balance", "Balance sheet", "code name kind amount", "", "", "");
        add(
            "settlements",
            "Vendor settlements",
            "entryDay party memo debit credit",
            "SELECT e.entry_day,l.party,e.memo,l.debit,l.credit FROM gl_entries e JOIN gl_lines l ON l.entry_id=e.id AND l.account_code='2000'",
            "e.entry_day",
            "e.entry_day,e.id"
        );
        for (String k : List.of("Quotation", "Invoice"))
            add(
                k.toLowerCase(Locale.ROOT),
                k + " register",
                "id customer issueDay stateName subtotal discount delivery total",
                "SELECT id,customer,issue_day,state_name,subtotal,subtotal+delivery-total AS discount,delivery,total FROM trade_docs WHERE kind='" +
                    k +
                    "'",
                "issue_day",
                "issue_day,id"
            );
        add(
            "people",
            "Employee directory",
            "name email designation department joinedOn salary active",
            "SELECT name,email,designation,department,joined_on,salary,active FROM employees",
            "",
            "name"
        );
        add(
            "attendance",
            "Attendance",
            "workDay name presence",
            "SELECT t.work_day,e.name,t.presence FROM attendance t JOIN employees e ON e.id=t.employee_id",
            "t.work_day",
            "t.work_day,e.name"
        );
        add(
            "payroll",
            "Payroll register",
            "payMonth name amount entryId entryDay",
            "SELECT p.pay_month,e.name,p.amount,p.entry_id,j.entry_day FROM payroll p JOIN employees e ON e.id=p.employee_id JOIN gl_entries j ON j.id=p.entry_id",
            "j.entry_day",
            "p.pay_month,e.name"
        );
        add(
            "reviews",
            "Product reviews",
            "name authorName stars commentText stateName createdAt",
            "SELECT f.name,r.author_name,r.stars,r.comment_text,r.state_name,r.created_at FROM fruit_reviews r JOIN fruits f ON f.id=r.product_id",
            "r.created_at",
            "r.created_at,r.id"
        );
        add(
            "subscribers",
            "Newsletter subscribers",
            "email stateName createdAt",
            "SELECT email,state_name,created_at FROM subscribers",
            "created_at",
            "created_at,id"
        );
        add(
            "campaigns",
            "Campaign register",
            "subjectLine stateName scheduledFor createdAt",
            "SELECT subject_line,state_name,scheduled_for,created_at FROM campaigns",
            "created_at",
            "created_at,id"
        );
        add(
            "support",
            "Support handoffs",
            "id stateName agentId createdAt",
            "SELECT id,state_name,agent_id,created_at FROM conversations",
            "created_at",
            "created_at,id"
        );
        add(
            "backups",
            "Backup history",
            "id triggerKind stateName byteCount createdAt",
            "SELECT id,trigger_kind,state_name,byte_count,created_at FROM backup_runs",
            "created_at",
            "created_at,id"
        );
        add(
            "integrations",
            "Integration activity",
            "provider eventName orderId status createdAt",
            "SELECT provider,event_name,order_id,status,created_at FROM integration_events",
            "created_at",
            "created_at,id"
        );
        add(
            "traffic",
            "Store visits",
            "visitDay views",
            "SELECT visit_day,views FROM market_visits",
            "visit_day",
            "visit_day"
        );
    }

    static final Map<String, String> vendorFilters = Map.of(
        "items",
        "l.vendor_id",
        "inventory",
        "f.vendor_id",
        "alerts",
        "f.vendor_id",
        "settlements",
        "l.party"
    );

    private static boolean visible(StaffPrincipal staff, String id) {
        if (!staff.admin() && !vendorFilters.containsKey(id)) return false;
        return switch (id) {
            case "orders", "items", "payments", "shipping" -> staff.can("orders");
            case "inventory", "alerts" -> staff.can("inventory");
            case "customers" -> staff.can("customers");
            case "shops" -> staff.can("vendors");
            case "people", "attendance", "payroll" -> staff.can("team");
            case "quotation", "invoice" -> staff.can("documents");
            case "subscribers", "campaigns" -> staff.can("news");
            case "support" -> staff.can("desk");
            case "reviews", "backups", "integrations" -> staff.can(id);
            case "traffic" -> staff.can("health");
            case "settlements" -> staff.admin() ? staff.can("books") : staff.can("reports");
            case "journal", "trial", "profit", "balance", "receipts" -> staff.can("books");
            default -> false;
        };
    }

    @Override
    public Object list(StaffPrincipal actor) {
        var staff = actor.workspace();
        return specs
            .entrySet()
            .stream()
            .filter(e -> visible(staff, e.getKey()))
            .map(e -> Map.of("id", e.getKey(), "name", e.getValue().title))
            .toList();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public Object generate(String id, Map<String,String> q, String requestKey, StaffPrincipal actor) {
        require(requestKey.matches("[a-zA-Z0-9-]{32,64}"), "Use a report request key.");
        var result=report(id,q,actor);
        notices.report(id, id + ":" + actor.actorId() + ":" + requestKey,
            val(result,"title"), val(result,"period"), ((List<?>) result.get("rows")).size());
        return result;
    }

    @Override
    public Map<String,Object> report(String id, Map<String, String> q, StaffPrincipal actor) {
        var staff = actor.workspace();
        if (
            !visible(staff,id)
        ) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.FORBIDDEN,
            "Report outside your assigned features."
        );
        var s = specs.get(id);
        require(s != null, "Unknown report.");
        LocalDate from = day(q.getOrDefault("from", "1900-01-01")),
            to = day(q.getOrDefault("to", today().toString()));
        require(!from.isAfter(to) && to.isBefore(LocalDate.of(9999, 12, 31)), "Choose a valid date range.");
        List<Map<String, Object>> rows;
        String period = s.dateCol.isEmpty() ? "Current snapshot" : from + " — " + to;
        if (s.query.isEmpty()) {
            boolean pl = id.equals("profit");
            var balances = ledger.balance(pl ? from : LocalDate.of(1900, 1, 1), to);
            period = pl ? from + " — " + to : "As of " + to;
            rows = new ArrayList<>();
            BigDecimal profit = BigDecimal.ZERO;
            for (var a : balances) {
                var net = new BigDecimal(val(a, "net"));
                String kind = val(a, "kind");
                boolean result = List.of("Income", "Expense").contains(kind);
                if (result) profit = profit.subtract(net);
                if (id.equals("trial")) {
                    a.put("balanceDebit", net.max(BigDecimal.ZERO));
                    a.put("balanceCredit", net.negate().max(BigDecimal.ZERO));
                    rows.add(a);
                } else if (result == pl) {
                    a.put("amount", List.of("Asset", "Expense").contains(kind) ? net : net.negate());
                    rows.add(a);
                }
            }
            if (!id.equals("trial")) rows.add(
                Map.of(
                    "code",
                    "—",
                    "name",
                    pl ? "Net income (loss)" : "Accumulated earnings",
                    "kind",
                    pl ? "Result" : "Equity",
                    "amount",
                    profit
                )
            );
        } else {
            String sql = s.query;
            var args = new ArrayList<Object>();
            if (!staff.admin()) {
                sql += (sql.contains(" WHERE ") ? " AND " : " WHERE ") + vendorFilters.get(id) + "=?";
                args.add(staff.vendor());
            }
            if (!s.dateCol.isEmpty()) {
                sql +=
                    (sql.contains(" WHERE ") ? " AND " : " WHERE ") +
                    s.dateCol +
                    ">=? AND " +
                    s.dateCol +
                    "<?";
                if (s.dateCol.endsWith("created_at")) {
                    args.add(java.sql.Timestamp.from(from.atStartOfDay(ZONE).toInstant()));
                    args.add(java.sql.Timestamp.from(to.plusDays(1).atStartOfDay(ZONE).toInstant()));
                } else {
                    args.add(from);
                    args.add(to.plusDays(1));
                }
            }
            rows = db.rows(sql + " ORDER BY " + s.sort + " LIMIT 20001", args.toArray());
            require(
                rows.size() <= 20000,
                "Narrow your report range to 20,000 rows or fewer. No partial file has been exported."
            );
        }
        return Map.of(
            "title",
            s.title,
            "period",
            period,
            "columns",
            s.columns.split(" "),
            "rows",
            rows,
            "generatedAt",
            Instant.now().toString()
        );
    }
}
