package com.zeronotzeroit.zcommerce.checkout.model;

/** Server-priced checkout snapshot. Never bind this type to a browser-supplied JSON total. */
public record OrderDraft(String id, String receiptToken, String requestKey, Buyer buyer, String note, String status,
                         String paymentMethod, String paymentStatus, String paymentMode, int subtotal, int delivery, int total) {
    public record Buyer(String name, String email, String phone, String address, String area) {}
    @Override public String toString() { return "OrderDraft[id=" + id + ", status=" + status + "]"; }
}
