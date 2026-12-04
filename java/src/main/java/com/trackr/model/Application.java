package com.trackr.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record Application(
        long id,
        String company,
        String role,
        String source,
        String portalUrl,
        ApplicationStatus status,
        LocalDate deadline,
        LocalDate lastUpdated,
        String referralStatus
) {
    public long daysUntilDeadline(LocalDate today) {
        return ChronoUnit.DAYS.between(today, deadline);
    }

    public boolean isDeadlineWithin(LocalDate today, long days) {
        long remaining = daysUntilDeadline(today);
        return remaining >= 0 && remaining <= days;
    }

    public boolean isStale(LocalDate today, long staleAfterDays) {
        return status != ApplicationStatus.REJECTED
                && status != ApplicationStatus.OFFER
                && ChronoUnit.DAYS.between(lastUpdated, today) >= staleAfterDays;
    }
}
