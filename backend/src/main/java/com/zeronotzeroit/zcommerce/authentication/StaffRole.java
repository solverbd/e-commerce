package com.zeronotzeroit.zcommerce.authentication;

public enum StaffRole {
    SUPER_ADMIN("Super Admin"),
    SUPER_MANAGEMENT("Super Management"),
    MANAGER("Manager"),
    VENDOR("Vendor"),
    REPRESENTATIVE("Representative"),
    ADMIN("Admin"),
    ACCOUNTANT("Accountant"),
    DIGITAL_MARKETER("Digital Marketer"),
    PRODUCT_MANAGER("Product Manager"),
    CUSTOMER_SERVICE("Customer Service"),
    SALESPERSON("Salesperson");

    public boolean storeStaff() {
        return this != VENDOR && this != REPRESENTATIVE;
    }

    private final String label;

    StaffRole(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
