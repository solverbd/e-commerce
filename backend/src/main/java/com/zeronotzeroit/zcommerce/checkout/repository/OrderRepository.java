package com.zeronotzeroit.zcommerce.checkout.repository;

import com.zeronotzeroit.zcommerce.checkout.model.OrderDraft;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Repository;

/** Persistence and locking for order placement and transitions. The service owns the transaction and decisions. */
@Repository
public class OrderRepository {
    private final MarketRepository db;
    public OrderRepository(MarketRepository db) { this.db = db; }

    public Map<String, Object> get(String id) { return db.one("SELECT * FROM market_orders WHERE id=?", id); }
    public Map<String, Object> lock(String id) { return db.one("SELECT * FROM market_orders WHERE id=? FOR UPDATE", id); }
    public Optional<Map<String, Object>> checkout(String key, String phone, String buyer) {
        // An idempotent retry must belong to the same account (or both checkouts must be guests).
        return db.rows("SELECT o.* FROM market_orders o LEFT JOIN buyer_orders b ON b.order_id=o.id WHERE o.request_key=? AND o.phone=? AND b.buyer_id <=> ?", key, phone, buyer).stream().findFirst();
    }
    public void attachBuyer(String order,String buyer) {
        if (buyer != null) db.write("INSERT INTO buyer_orders(order_id,buyer_id) VALUES(?,?)",order,buyer);
    }
    public void noticeEmail(String order,String email) {
        db.write("INSERT INTO order_notice_contacts(order_id,email) VALUES(?,?)",order,email);
    }

    public List<Map<String, Object>> items(String id) {
        return db.rows("SELECT * FROM order_lines WHERE order_id=? ORDER BY name,product_id", id);
    }
    public Optional<Map<String, Object>> shipment(String id) {
        return db.rows("SELECT provider,mode_name,status,reference_no FROM shipments WHERE order_id=?", id).stream().findFirst();
    }
    public Optional<String> invoiceId(String id) {
        return db.rows("SELECT id FROM trade_docs WHERE order_id=?", id).stream().map(r -> (String) r.get("id")).findFirst();
    }
    public int discount(String id) {
        return db.count("SELECT COALESCE(SUM(discount_amount),0) FROM coupon_redemptions WHERE order_id=?", id);
    }
    public Map<String, Object> paymentGateway() {
        return db.one("SELECT enabled,live_mode FROM integrations WHERE code='sslcommerz'");
    }
    public Map<String, Object> saleProduct(String id, boolean lock) {
        return db.one("""
            SELECT f.*,s.name AS vendor_name,s.active,COALESCE(fr.unit_cost,0) AS unit_cost
            FROM fruits f JOIN shops s ON s.id=f.vendor_id LEFT JOIN fruit_rules fr ON fr.product_id=f.id WHERE f.id=?
            """ + (lock ? " FOR UPDATE" : ""), id);
    }

    public void insert(OrderDraft sale) {
        var buyer = sale.buyer();
        db.write("""
            INSERT INTO customers(phone,name,address,area) VALUES(?,?,?,?)
            ON DUPLICATE KEY UPDATE name=?,address=?,area=?
            """, buyer.phone(), buyer.name(), buyer.address(), buyer.area(), buyer.name(), buyer.address(), buyer.area());
        db.write("""
            INSERT INTO market_orders(id,receipt_token,request_key,customer_name,customer_email,phone,address,area,note,status,
                                      payment_method,payment_status,payment_mode,subtotal,delivery,total)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """, sale.id(), sale.receiptToken(), sale.requestKey(), buyer.name(), buyer.email(), buyer.phone(), buyer.address(),
            buyer.area(), sale.note(), sale.status(), sale.paymentMethod(), sale.paymentStatus(), sale.paymentMode(),
            sale.subtotal(), sale.delivery(), sale.total());
    }
    public void reserveLine(String orderId, Map<String, Object> product) {
        db.write("UPDATE fruits SET stock=stock-? WHERE id=?", product.get("quantity"), product.get("id"));
        db.write("""
            INSERT INTO order_lines(order_id,product_id,vendor_id,name,vendor_name,price,quantity,unit,photo,weight_grams)
            VALUES(?,?,?,?,?,?,?,?,?,?)
            """, orderId, product.get("id"), product.get("vendorId"), product.get("name"), product.get("vendorName"),
            product.get("price"), product.get("quantity"), product.get("unit"), product.get("photo"), product.get("weightGrams"));
    }
    public void saveTerms(String id, String mode, BigDecimal commission, long grams, BigDecimal cost) {
        db.write("INSERT INTO sale_terms VALUES(?,?,?,?,?)", id, mode, commission, grams, cost);
    }
    public void markPaid(String id) {
        db.write("UPDATE market_orders SET payment_status='Paid',status='Placed' WHERE id=?", id);
    }
    public boolean hasShipment(String id) {
        return db.count("SELECT COUNT(*) FROM shipments WHERE order_id=?", id) != 0;
    }
    public void restock(String id) {
        // Acquire fruit locks in the same product order as checkout.
        for (var p : db.rows("SELECT product_id,quantity FROM order_lines WHERE order_id=? ORDER BY product_id", id)) {
            db.write("UPDATE fruits SET stock=stock+? WHERE id=?", p.get("quantity"), p.get("productId"));
        }
    }
    public void paymentStatus(String id, String status) {
        db.write("UPDATE market_orders SET payment_status=? WHERE id=?", status, id);
    }
    public void packAll(String id) { db.write("UPDATE order_lines SET packed=true WHERE order_id=?", id); }
    public void status(String id, String status) { db.write("UPDATE market_orders SET status=? WHERE id=?", status, id); }

    public void enqueueIfEnabled(String provider, String event, String id) {
        db.write("""
            INSERT INTO integration_events(id,provider,event_name,order_id,status,message,mode_name)
            SELECT ?,code,?,?,'Pending','',CASE WHEN live_mode THEN 'live' ELSE 'demo' END
            FROM integrations WHERE code=? AND enabled=true
            """, UUID.randomUUID().toString(), event, id, provider);
    }
}
