package com.jobbeacon.recommendation.recommend;

import com.jobbeacon.recommendation.backend.BackendClient;
import com.jobbeacon.recommendation.backend.dto.BackendRecommendationContext;
import com.jobbeacon.recommendation.backend.dto.BackendRecommendationContext.PreferenceMatch;
import com.jobbeacon.recommendation.config.RecommendationProperties;
import com.jobbeacon.recommendation.interaction.JobInteractionType;
import com.jobbeacon.recommendation.interaction.UserJobInteraction;
import com.jobbeacon.recommendation.interaction.UserJobInteractionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reads a user's {@link UserJobState}: saved jobs and preference fit from the backend, interactions from this service. */
@Component
@RequiredArgsConstructor
public class UserJobStateReader {

    private final BackendClient backendClient;
    private final UserJobInteractionRepository interactionRepository;
    private final RecommendationProperties properties;

    /** @param jobIds the jobs whose preference fit is needed */
    public UserJobState read(UUID userId, Collection<UUID> jobIds) {
        BackendRecommendationContext context =
            backendClient.findRecommendationContext(new BackendRecommendationContext.Request(userId, List.copyOf(jobIds)));
        List<UserJobInteraction> interactions = interactionRepository.findByUserIdOldestFirst(userId);
        Set<UUID> hidden = hidden(context.savedJobIds(), interactions);
        return new UserJobState(hidden, seen(interactions, hidden), matches(context.matches()));
    }

    /** Saved jobs and recent apply clicks. They may not have applied in the end, so an old click no longer hides. */
    private Set<UUID> hidden(Collection<UUID> savedJobIds, List<UserJobInteraction> interactions) {
        Set<UUID> hidden = new HashSet<>(savedJobIds);
        Instant appliedSince = Instant.now().minus(properties.appliedHiddenFor());
        interactions.stream()
            .filter(interaction -> interaction.getId().getInteractionType() == JobInteractionType.APPLY_CLICKED)
            .filter(interaction -> interaction.getLastAt().isAfter(appliedSince))
            .forEach(interaction -> hidden.add(interaction.getId().getJobId()));
        return hidden;
    }

    /** Interactions come oldest first, so the set keeps the one seen longest ago first. */
    private static Set<UUID> seen(List<UserJobInteraction> interactions, Set<UUID> hidden) {
        return interactions.stream()
            .map(interaction -> interaction.getId().getJobId())
            .filter(jobId -> !hidden.contains(jobId))
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static Map<UUID, PreferenceMatch> matches(List<PreferenceMatch> matches) {
        return matches.stream()
            .collect(Collectors.toMap(PreferenceMatch::jobId, Function.identity(), (first, second) -> first));
    }
}
