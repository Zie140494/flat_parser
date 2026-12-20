package com.flatparser.model;

public enum SourceSite {
    AVITO("Avito"),
    CIAN("ЦИАН"),
    DOMCLICK("ДомКлик");

    private final String displayName;

    SourceSite(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
