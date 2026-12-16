package com.wishmas.analytics;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Aggregate analytics. Counts and rates only: no wishlist contents, no message contents, no names
 * of participants and no assignment pairs.
 */
public final class AnalyticsDtos {

    private AnalyticsDtos() {}

    public record Rate(long done, long total) {}

    public record GiftProgress(long assignments, long notStarted, long planning, long purchased, long delivered, long exchanged) {}

    public record EventBreakdown(
            UUID eventId,
            String name,
            String status,
            long approved,
            long pending,
            long wishlistsCompleted,
            boolean matched,
            long assignments,
            long giftsDelivered) {}

    public record OrganizationAnalytics(
            UUID organizationId,
            long events,
            Map<String, Long> eventsByStatus,
            long participants,
            long registrations,
            Rate registrationCompletion,
            Rate wishlistCompletion,
            Rate matchingCompletion,
            GiftProgress giftProgress,
            Rate eventCompletion,
            List<EventBreakdown> perEvent) {}

    public record DayPoint(LocalDate day, long newUsers, long registrations, long newEvents, long newOrganizations,
                           long chatMessages, long wallPosts, long cardsSent) {}

    public record PlatformAnalytics(
            long organizations,
            long users,
            long events,
            long activeEvents,
            Map<String, Long> eventsByStatus,
            int days,
            List<DayPoint> trend) {}
}
