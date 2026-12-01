package com.jobbeacon.recommendation.digest;

import com.jobbeacon.recommendation.backend.dto.BackendJobSummary;
import com.jobbeacon.recommendation.messaging.EventPublisher;
import com.jobbeacon.recommendation.recommend.TopPersonalizedJobs;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Builds one user's digest from their best personalized jobs and hands it to the notification service. */
@Component
@RequiredArgsConstructor
public class JobMatchDigestSender {

    static final String ROUTING_KEY = "recommendation.job-match.digest";
    static final String EVENT_TYPE = "JOB_MATCH_DIGEST";

    private final TopPersonalizedJobs topPersonalizedJobs;
    private final EventPublisher eventPublisher;
    private final JobMatchDigestProperties properties;

    public Outcome send(UUID userId, String digestKey) {
        List<BackendJobSummary> jobs = topPersonalizedJobs.find(userId, properties.jobsPerDigest());
        if (jobs.isEmpty()) {
            return Outcome.NO_JOBS;
        }
        boolean published = eventPublisher.publish(ROUTING_KEY, EVENT_TYPE, userId, JobMatchDigestPayload.of(digestKey, jobs));
        return published ? Outcome.SENT : Outcome.FAILED;
    }

    public enum Outcome {
        SENT,
        /** Nothing personalized to send, so no digest rather than a list of unrelated jobs. */
        NO_JOBS,
        FAILED
    }
}
