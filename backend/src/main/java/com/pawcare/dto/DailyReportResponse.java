package com.pawcare.dto;

public record DailyReportResponse(
    String date,
    KennelCapacity smallCapacity,
    KennelCapacity largeCapacity,
    int completedCount,
    int totalOriginalPrice,
    int totalRescheduleFee,
    int totalDiscount,
    int totalFinalAmount) {

  public record KennelCapacity(int used, int remaining, int total) {}
}
