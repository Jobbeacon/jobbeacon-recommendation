package com.jobbeacon.recommendation.digest;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

/**
 * The daily "jobs that match you" digest.
 *
 * @param enabled           off: the schedule does not run at all
 * @param cron              when it runs, as a Spring cron expression in {@code zone}
 * @param zone              the zone of {@code cron}, also the one whose date names a digest
 * @param jobsPerDigest     most jobs in one digest
 * @param recipientPageSize how many recipient ids are read from the backend per call
 */
@ConfigurationProperties(prefix = "app.job-match-digest")
public record JobMatchDigestProperties(
        boolean enabled,
        String cron,
        ZoneId zone,
        int jobsPerDigest,
        int recipientPageSize
) {
}
