package com.fruitpop.market.authentication;

public enum StaffRole {
    MANAGER("Manager"), VENDOR("Vendor"), REPRESENTATIVE("Representative");

    private final String label;
    StaffRole(String label) { this.label = label; }
    public String label() { return label; }
}
