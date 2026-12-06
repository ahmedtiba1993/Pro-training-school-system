package com.tiba.pts.modules.trainingsession.dto.response;

public record PromotionStatisticsResponse(
    long planned, long enrollment, long inProgress, long closing, long totalEnrollments) {}
