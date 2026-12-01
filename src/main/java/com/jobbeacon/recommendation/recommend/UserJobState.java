package com.jobbeacon.recommendation.recommend;

import com.jobbeacon.recommendation.backend.dto.BackendRecommendationContext.PreferenceMatch;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What changed for a user since the projection was built, read live: jobs to hide (saved, recently apply-clicked),
 * jobs already seen (the one seen longest ago first) and how each job fits their job preference.
 */
public record UserJobState(Set<UUID> hidden, Set<UUID> seen, Map<UUID, PreferenceMatch> matches) {

    public boolean isNew(UUID jobId) {
        return !hidden.contains(jobId) && !seen.contains(jobId);
    }

    public PreferenceMatch match(UUID jobId) {
        return matches.get(jobId);
    }

    /** The score raised or lowered by the job preference (see {@link PreferenceBoost}). */
    public ScoredJob boosted(ScoredJob job) {
        return new ScoredJob(job.jobId(), job.score() * PreferenceBoost.factor(match(job.jobId())));
    }

    /** The given jobs that are neither hidden nor seen, boosted by the preference, best first. */
    public List<ScoredJob> newJobsBestFirst(List<ScoredJob> jobs) {
        return jobs.stream()
            .filter(job -> isNew(job.jobId()))
            .map(this::boosted)
            .sorted(Comparator.comparingDouble(ScoredJob::score).reversed())
            .toList();
    }
}
