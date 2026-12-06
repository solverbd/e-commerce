package com.zeronotzeroit.zcommerce.studio.service.impl;

import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.util.*;
import org.springframework.stereotype.Service;

/** Read-only projection of posted collections. The printout and register use the same ledger entry. */
@Service
public class MoneyReceipts {

    private final MarketRepository db;

    MoneyReceipts(MarketRepository db) {
        this.db = db;
    }

    // The original order/shipment determines simulation status, not the shop’s current provider settings.
    private static final String POSTINGS = """
        SELECT CONCAT('MR-', e.id) AS receipt_no, e.id AS journal_id, e.entry_day, e.source_ref, e.memo,
               SUM(l.debit) AS amount, CASE WHEN refund.id IS NULL THEN 'Received' ELSE 'Reversed' END AS state,
               CASE WHEN o.payment_mode IN ('demo','sandbox') THEN o.payment_mode
                    WHEN o.payment_method='COD' AND s.mode_name IN ('demo','sandbox') THEN s.mode_name
                    ELSE 'recorded' END AS environment
        FROM gl_entries e JOIN gl_lines l ON l.entry_id=e.id
        LEFT JOIN market_orders o ON o.id=SUBSTRING_INDEX(e.source_ref,':',-1)
             AND (e.source_ref LIKE 'deposit:%' OR e.source_ref LIKE 'delivery:%')
        LEFT JOIN shipments s ON s.order_id=o.id
        LEFT JOIN gl_entries refund ON e.source_ref LIKE 'deposit:%' AND refund.source_ref=CONCAT('refund:',o.id)
        WHERE l.account_code IN ('1000','1010') AND l.debit>0
          AND (e.source_ref LIKE 'collection:%' OR e.source_ref LIKE 'deposit:%' OR e.source_ref LIKE 'delivery:%')
        """;
    private static final String GROUP =
        " GROUP BY e.id, refund.id, o.payment_method, o.payment_mode, s.mode_name";

    public static String registerQuery() {
        return (
            "SELECT r.entry_day,r.receipt_no,r.source_ref,r.memo,r.amount,r.state,r.environment FROM (" +
            POSTINGS +
            GROUP +
            ") r WHERE 1=1"
        );
    }

    public List<Map<String, Object>> forOrder(String id) {
        return posted("deposit:" + id, "delivery:" + id);
    }

    List<Map<String, Object>> forInvoice(String id) {
        return posted("collection:" + id);
    }

    private List<Map<String, Object>> posted(String... refs) {
        String placeholders = String.join(",", Collections.nCopies(refs.length, "?"));
        return db.rows(
            "SELECT r.receipt_no AS `number`,r.journal_id,r.entry_day AS payment_day,r.amount,r.environment FROM (" +
                POSTINGS +
                " AND e.source_ref IN (" +
                placeholders +
                ")" +
                GROUP +
                ") r WHERE r.state='Received' ORDER BY r.entry_day,r.journal_id",
            (Object[]) refs
        );
    }
}
