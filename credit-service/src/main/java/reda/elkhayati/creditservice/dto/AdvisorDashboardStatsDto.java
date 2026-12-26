package reda.elkhayati.creditservice.dto;

public record AdvisorDashboardStatsDto(
        long pendingCount,
        long acceptedCount,
        long rejectedCount,
        double averageProcessingTimeHours
) {}
