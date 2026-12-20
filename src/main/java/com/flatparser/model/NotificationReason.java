package com.flatparser.model;

public enum NotificationReason {
    NEW_LISTING("Новое объявление"),
    PRICE_DROP("Снижение цены");

    private final String description;

    NotificationReason(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
