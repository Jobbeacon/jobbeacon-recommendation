package com.jobbeacon.recommendation.digest;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Starts the digest on its schedule. Only one instance of this service runs (see the README), so there is no lock
 * against a second one starting the same run.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.job-match-digest", name = "enabled", havingValue = "true")
public class JobMatchDigestScheduler {

    private final JobMatchDigestRun digestRun;
    private final JobMatchDigestProperties properties;

    @Scheduled(cron = "${app.job-match-digest.cron}", zone = "${app.job-match-digest.zone}")
    public void runDaily() {
        digestRun.run(LocalDate.now(properties.zone()));
    }
}
