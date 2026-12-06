package com.zeronotzeroit.zcommerce.checkout.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static org.springframework.http.HttpStatus.*;

import com.zeronotzeroit.zcommerce.notifications.CommerceEvents;
import com.zeronotzeroit.zcommerce.authentication.Credentials;
import com.zeronotzeroit.zcommerce.checkout.model.OrderDraft;
import com.zeronotzeroit.zcommerce.checkout.repository.OrderRepository;
import com.zeronotzeroit.zcommerce.integrations.Connections;
import com.zeronotzeroit.zcommerce.studio.service.impl.Documents;
import com.zeronotzeroit.zcommerce.studio.service.impl.MoneyReceipts;
import com.zeronotzeroit.zcommerce.studio.service.impl.Ledger;
import com.zeronotzeroit.zcommerce.studio.service.impl.Studio;
import com.zeronotzeroit.zcommerce.utility.MarketRules;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class Orders {
    private final CommerceEvents notices;
    private final MoneyReceipts moneyReceipts;


    private final OrderRepository repository;

    final Studio studio;
    final Ledger ledger;
    final Documents docs;

    final Coupons coupons;
    final Connections ports;

    Orders(OrderRepository repository, Studio studio, Ledger ledger, Documents docs, Coupons coupons, Connections ports, CommerceEvents notices, MoneyReceipts moneyReceipts) {
        this.ports = ports;
        this.moneyReceipts = moneyReceipts;
        this.notices = notices;
        this.coupons = coupons;
        this.studio = studio;
        this.ledger = ledger;
        this.docs = docs;
        this.repository = repository;
    }

    public Map<String, Object> get(String id) {
        return repository.get(id);
    }

    public Map<String, Object> authorized(String id, String token) {
        var r = get(id);
        if (!Credentials.same(val(r, "receiptToken"), token)) throw new ResponseStatusException(
            NOT_FOUND,
            "Order not found."
        );
        return r;
    }

    public Map<String, Object> receipt(Map<String, Object> r, boolean includeToken) {
        String id = val(r, "id");
        r.put("discount", discount(id));
        r.remove("requestKey");
        if (!includeToken) r.remove("receiptToken");
        r.put("items", repository.items(id));
        r.put("shipment", repository.shipment(id).orElse(null));
        if (Set.of("Paid","Collected").contains(val(r,"paymentStatus"))) r.put("moneyReceipts",moneyReceipts.forOrder(id));
        repository.invoiceId(id).ifPresent(invoice -> r.put("invoice", docs.detail(invoice)));
        return r;
    }

    public void event(String event, String id) {
        notices.order(event,id);
        for (var provider : List.of("analytics", "crm")) repository.enqueueIfEnabled(provider, event, id);
    }

    private record Cart(
        int subtotal,
        int fee,
        long grams,
        java.math.BigDecimal cost,
        List<Map<String, Object>> goods
    ) {}

    private Cart price(Map<String, Object> b, Map<String, Object> cfg, boolean lock) {
        require(
            b.get("items") instanceof List<?> &&
                !((List<?>) b.get("items")).isEmpty() &&
                ((List<?>) b.get("items")).size() <= 50,
            "Your basket must contain 1–50 items."
        );
        var wanted = new TreeMap<String, Integer>();
        for (Object raw : (List<?>) b.get("items")) {
            require(raw instanceof Map, "Invalid basket item.");
            @SuppressWarnings("unchecked")
            var line = (Map<String, Object>) raw;
            String pid = field(line, "productId", 1, 42);
            require(!wanted.containsKey(pid), "Duplicate basket item.");
            wanted.put(pid, num(line, "quantity", 1, 99));
        }
        int subtotal = 0;
        long grams = 0;
        var cost = java.math.BigDecimal.ZERO;
        var goods = new ArrayList<Map<String, Object>>();
        for (var e : wanted.entrySet()) {
            var p = repository.saleProduct(e.getKey(), lock);
            if (
                !MarketRules.eligible(cfg, p.get("vendorId")) ||
                !yes(p, "listed") ||
                !yes(p, "active") ||
                num(p, "stock", 0, 1000000) < e.getValue()
            ) throw new ResponseStatusException(
                CONFLICT,
                val(p, "name") + " is no longer available in that quantity."
            );
            subtotal = Math.addExact(subtotal, Math.multiplyExact(num(p, "price", 1, 100000), e.getValue()));
            grams += (long) (int) p.get("weightGrams") * e.getValue();
            cost = cost.add(
                MarketRules.amount(p.get("unitCost")).multiply(java.math.BigDecimal.valueOf(e.getValue()))
            );
            p.put("quantity", e.getValue());
            goods.add(p);
        }
        int fee = MarketRules.fee(cfg, MarketRules.amount(subtotal), grams);
        return new Cart(subtotal, fee, grams, cost, goods);
    }

    int discount(String order) {
        return repository.discount(order);
    }

    Optional<Map<String, Object>> checkoutReceipt(String key, String phone, String buyerId) {
        return repository.checkout(key, phone, buyerId).map(order -> receipt(order, true));
    }

    @Transactional(readOnly = true)
    Map<String, Object> preview(Map<String, Object> b) {
        String phone = phone(b),
            code = field(b, "couponCode", 1, 40);
        var cart = price(b, studio.publicSettings(), false);
        var offer = coupons.offer(code, phone, cart.subtotal(), false);
        return Map.of(
            "subtotal",
            cart.subtotal(),
            "delivery",
            cart.fee(),
            "discount",
            offer.discount(),
            "total",
            cart.subtotal() + cart.fee() - offer.discount()
        );
    }

    @Transactional
    Map<String, Object> place(Map<String, Object> b, String buyerId) {
        String key = field(b, "requestKey", 32, 64),
            phone = phone(b);
        require(key.matches("[a-zA-Z0-9-]+"), "Invalid checkout key.");
        // Linearize checkout against a model switch, before taking the catalog snapshot.
        var terms = studio.lockPolicy();
        var previous = checkoutReceipt(key, phone, buyerId);
        if (previous.isPresent()) return previous.get();
        var cfg = studio.publicSettings();
        if (yes(cfg, "maintenance")) throw new ResponseStatusException(
            SERVICE_UNAVAILABLE,
            "Checkout is paused for maintenance. Please visit again soon."
        );
        String name = field(b, "name", 2, 90),
            address = field(b, "address", 8, 400),
            area = val(b, "area"),
            note = field(b, "note", 0, 400),
            pay = val(b, "paymentMethod");
        require(AREAS.contains(area), "Select a delivery area in Dhaka.");
        require(List.of("COD", "Online").contains(pay), "Choose a payment method.");
        var gateway = repository.paymentGateway();
        boolean online = pay.equals("Online");
        require(
            !online || yes(gateway, "enabled"),
            "Online payment is unavailable. Choose cash on delivery."
        );
        boolean external = online && yes(gateway, "liveMode");
        if (external) ports.ready("sslcommerz");
        boolean emailUpdates = yes(b,"emailUpdates");
        String email = external || emailUpdates ? MarketRules.email(b) : "";
        var cart = price(b, cfg, true);
        var offer = coupons.offer(val(b, "couponCode"), phone, cart.subtotal(), true);
        int total = cart.subtotal() + cart.fee() - offer.discount();
        require(!online || total > 0, "Nothing to pay online. Select cash on delivery for this free order.");
        if (offer.discount() > 0 && b.containsKey("expectedTotal")) require(
            num(b, "expectedTotal", 0, Integer.MAX_VALUE) == total,
            "Your basket price has changed. Apply the coupon again."
        );
        String id = "ZC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
        var buyer = new OrderDraft.Buyer(name, email, phone, address, area);
        repository.insert(new OrderDraft(id, Credentials.token(), key, buyer, note,
            online ? "Awaiting payment" : "Placed", pay, online ? "Pending" : "Due on delivery",
            online ? (external ? ports.routes().target("sslcommerz") : "demo") : "cod", cart.subtotal(), cart.fee(), total));
        repository.attachBuyer(id, buyerId);
        if (emailUpdates) repository.noticeEmail(id,email);
        coupons.redeem(offer, id);
        for (var product : cart.goods()) repository.reserveLine(id, product);
        repository.saveTerms(id, val(cfg, "vendorMode"), MarketRules.amount(terms.get("commissionPct")), cart.grams(), cart.cost());
        event("order.created", id);
        return receipt(get(id), true);
    }

    @Transactional
    public void paid(String id, String mode) {
        var r = repository.lock(id);
        require(mode.equals(r.get("paymentMode")), "Payment mode mismatch.");
        if ("Paid".equals(r.get("paymentStatus"))) return;
        require("Awaiting payment".equals(r.get("status")), "This payment reservation is no longer active.");
        repository.markPaid(id);
        ledger.deposit(id, r.get("total"));
        event("payment.received", id);
    }

    @Transactional
    public void change(String id, String to) {
        var r = repository.lock(id);
        String from = val(r, "status");
        if (from.equals(to)) return;
        var allowed = Map.of(
            "Awaiting payment",
            List.of("Cancelled"),
            "Placed",
            List.of("Confirmed", "Cancelled"),
            "Confirmed",
            List.of("Packed", "Cancelled"),
            "Packed",
            List.of("Cancelled"),
            "Dispatched",
            List.of("Delivered")
        );
        require(
            allowed.getOrDefault(from, List.of()).contains(to),
            "This order cannot move from " + from + " to " + to + "."
        );
        if (to.equals("Cancelled")) {
            require(
                !repository.hasShipment(id),
                "A shipment already exists; reconcile it with the courier first."
            );
            require(
                !(
                    List.of("live", "sandbox").contains(r.get("paymentMode")) &&
                    "Paid".equals(r.get("paymentStatus"))
                ),
                "A paid live order requires a verified gateway refund before cancellation."
            );
            repository.restock(id);
            coupons.release(id);
            ledger.voidDeposit(id, r.get("total"));
            repository.paymentStatus(id, "Voided");
        }
        repository.status(id, to);
        if (to.equals("Packed")) repository.packAll(id);
        if (to.equals("Delivered") && "COD".equals(r.get("paymentMethod"))) {
            repository.paymentStatus(id, "Collected");
            if (((Number)r.get("total")).intValue()>0) notices.order("payment.collected",id);
        }
        if (to.equals("Delivered")) {
            r.put("discount", discount(id));
            ledger.delivered(r);
            docs.forOrder(r);
        }
        event("order." + to.toLowerCase(Locale.ROOT), id);
    }
}
