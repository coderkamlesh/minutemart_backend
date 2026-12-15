package com.minutemart.quickcommerce.inventory.internal.enums;



public enum AuditKind {
    COUNT("stock_count"), ADJUSTMENT("stock_adjustment");

    private final String table;

    AuditKind(String table) {
        this.table = table;
    }

    public String table() {
        return table;
    }
}
