package com.zeronotzeroit.zcommerce.authentication;

public enum StaffRole {
    SUPER_ADMIN("Super Admin"), SUPER_MANAGEMENT("Super Management"), MANAGER("Manager"), VENDOR("Vendor"), REPRESENTATIVE("Representative");

    private final String label;
    StaffRole(String label) { this.label = label; }
    public String label() { return label; }
}
