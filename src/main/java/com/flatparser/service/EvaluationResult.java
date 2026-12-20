package com.flatparser.service;

public record EvaluationResult(
        int processed,
        int newListings,
        int priceChanges,
        int notificationsSent,
        int skippedInvalid
) {
    public EvaluationResult plus(EvaluationResult other) {
        return new EvaluationResult(
                this.processed + other.processed,
                this.newListings + other.newListings,
                this.priceChanges + other.priceChanges,
                this.notificationsSent + other.notificationsSent,
                this.skippedInvalid + other.skippedInvalid
        );
    }

    public static EvaluationResult empty() {
        return new EvaluationResult(0, 0, 0, 0, 0);
    }
}
