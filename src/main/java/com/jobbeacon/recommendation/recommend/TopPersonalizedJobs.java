package com.jobbeacon.recommendation.recommend;

import com.jobbeacon.recommendation.backend.dto.BackendJobSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * A user's best personalized jobs, in plain ranking order: the same ranking and adjustments as the recommended jobs
 * feed, but not shuffled and never topped up with the newest jobs, so a user no source knows anything about gets an
 * empty list. Jobs the user saved, apply-clicked or has seen are left out.
 */
@Component
@RequiredArgsConstructor
public class TopPersonalizedJobs {

    private final UserJobRanking ranking;
    private final UserJobStateReader stateReader;
    private final JobCardLoader cardLoader;

    public List<BackendJobSummary> find(UUID userId, int limit) {
        List<ScoredJob> ranked = ranking.rank(userId);
        if (ranked.isEmpty() || limit < 1) {
            return List.of();
        }
        UserJobState state = stateReader.read(userId, ranked.stream().map(ScoredJob::jobId).toList());
        List<UUID> best = state.newJobsBestFirst(ranked).stream().map(ScoredJob::jobId).toList();
        return cardLoader.load(best, limit);
    }
}
