package com.zeronotzeroit.zcommerce.notifications;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.util.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Write a notification in the same transaction as the business change. Only the worker calls providers. */
@Service
public class CommerceEvents {

    // Check again at each claim: maintenance may start after the batch was selected.
    private static final String OPEN_STORE =
        " AND EXISTS (SELECT 1 FROM site_settings WHERE id=1 AND maintenance=false)";
    private final MarketRepository db;
    private final DeliveryTransport transport;

    CommerceEvents(MarketRepository db, DeliveryTransport transport) {
        this.db = db;
        this.transport = transport;
    }

    private static String headline(String event) {
        return switch (event) {
            case "order.created" -> "Order received";
            case "order.confirmed" -> "Order confirmed";
            case "order.packed" -> "Order packed and ready for dispatch";
            case "order.dispatched" -> "Order handed to the courier";
            case "order.delivered" -> "Order delivered";
            case "order.cancelled" -> "Order cancelled";
            case "payment.received" -> "Payment received · order placed";
            case "payment.collected" -> "Cash on delivery collected";
            case "report.generated" -> "Report ready";
            case "chat.handoff" -> "Customer requested a representative";
            case "chat.message" -> "New message from a customer";
            case "chat.reply" -> "Support reply posted";
            case "chat.closed" -> "Support conversation closed";
            case "customer.registered" -> "Customer account created";
            case "role.permissions.changed" -> "Staff role permissions updated";
            case "invoice.issued" -> "Invoice issued";
            case "quotation.issued" -> "Quotation issued";
            case "quotation.accepted" -> "Quotation accepted";
            case "document.paid" -> "Invoice collection recorded";
            case "document.void" -> "Trade document voided";
            case "journal.posted" -> "Journal entry posted";
            default -> event.replace('.', ' ');
        };
    }

    private void enqueue(
        String channel,
        String event,
        String key,
        String ref,
        String audience,
        String to,
        String note,
        boolean previewOnly
    ) {
        String state = previewOnly ? "Preview" : transport.state(channel, audience, to);
        if (state.equals("Pending") && yes(db.settings(), "maintenance")) state = "Preview";
        String subject = headline(event);
        db.write(
            """
            INSERT INTO commerce_deliveries(id,channel,event_name,event_key,resource_ref,audience,recipient,state_name,subject_line,body_text)
            VALUES(?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE id=commerce_deliveries.id
            """,
            UUID.randomUUID().toString(),
            channel,
            event,
            key,
            ref,
            audience,
            to,
            state,
            subject,
            subject + "\nReference: " + ref + "\n" + note
        );
    }

    private void operations(String event, String key, String ref, String note) {
        enqueue("Email", event, key, ref, "Operations", transport.operationsInbox(), note, false);
    }

    public void order(String event, String id) {
        String key = event + ":" + id;
        var order = db.one(
            """
            SELECT o.status,o.payment_mode,s.mode_name AS shipping_mode FROM market_orders o
            LEFT JOIN shipments s ON s.order_id=o.id WHERE o.id=?
            """,
            id
        );
        var simulated = Set.of("demo", "sandbox");
        boolean previewOnly =
            simulated.contains(val(order, "paymentMode")) || simulated.contains(val(order, "shippingMode"));
        String note =
            (previewOnly ? "Test payment or shipment — preview only. " : "") +
            "Order status: " +
            val(order, "status") +
            ".";
        for (var c : db.rows("SELECT email FROM order_notice_contacts WHERE order_id=?", id)) {
            enqueue("Email", event, key, id, "Buyer", val(c, "email"), note, previewOnly);
        }
        enqueue("Email", event, key, id, "Operations", transport.operationsInbox(), note, previewOnly);
    }

    public void business(String event, String ref, String unique) {
        operations(event, event + ":" + unique, ref, "Open the business studio for details.");
    }

    public void report(String id, String unique, String title, String period, int rows) {
        operations(
            "report.generated",
            "report:" + unique,
            id,
            title + "\nPeriod: " + period + "\nRows: " + rows + ". Sign in to Reports to view the data."
        );
    }

    public void chat(String id, String event, long messageId) {
        // Never transmit message text, customer details, bearer tokens or private receipt links.
        String key = "chat:" + messageId,
            note = "Open the support inbox for this conversation.";
        enqueue("Webhook", event, key, id, "Desk", "", note, false);
        operations(event, key, id, note);
    }

    public Map<String, Object> activity() {
        return Map.of(
            "emailLive",
            transport.mailLive(),
            "webhookLive",
            transport.hookLive(),
            "operationsInboxConfigured",
            !transport.operationsInbox().isEmpty(),
            "recent",
            db.rows(
                """
                SELECT id,channel,event_name,resource_ref,state_name,audience,subject_line,body_text,created_at
                FROM commerce_deliveries ORDER BY created_at DESC,id LIMIT 40
                """
            )
        );
    }

    public void retry(String id) {
        var row = db.one("SELECT channel,audience,recipient FROM commerce_deliveries WHERE id=?", id);
        require(
            transport
                    .state(val(row, "channel"), val(row, "audience"), val(row, "recipient"))
                    .equals("Pending") &&
                !yes(db.settings(), "maintenance"),
            "Check the live settings and recipient before retrying."
        );
        require(
            db.write(
                    "UPDATE commerce_deliveries SET state_name='Pending' WHERE id=? AND state_name='Failed'" +
                        OPEN_STORE,
                    id
                ) ==
                1,
            "Only an explicitly rejected delivery can be retried while the store is open."
        );
    }

    @Scheduled(fixedDelay = 10000, initialDelay = 20000)
    public void dispatch() {
        db.write(
            "UPDATE commerce_deliveries SET state_name='Needs review' WHERE state_name='Sending' AND attempted_at < CURRENT_TIMESTAMP - INTERVAL 10 MINUTE"
        );
        if (yes(db.settings(), "maintenance")) return;
        for (var row : db.rows(
            "SELECT * FROM commerce_deliveries WHERE state_name='Pending' ORDER BY created_at,id LIMIT 8"
        )) {
            String id = val(row, "id");
            if (
                db.write(
                    "UPDATE commerce_deliveries SET state_name='Sending',attempted_at=CURRENT_TIMESTAMP WHERE id=? AND state_name='Pending'" +
                        OPEN_STORE,
                    id
                ) !=
                1
            ) continue;
            String state;
            try {
                state = transport.send(row);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                state = "Needs review";
            } catch (Exception ex) {
                state = "Needs review";
            }
            db.write(
                "UPDATE commerce_deliveries SET state_name=? WHERE id=? AND state_name='Sending'",
                state,
                id
            );
            if (Thread.currentThread().isInterrupted()) break;
        }
    }
}
