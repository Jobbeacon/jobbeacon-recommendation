package com.jobbeacon.recommendation.recommend;

import com.jobbeacon.recommendation.backend.BackendClient;
import com.jobbeacon.recommendation.backend.dto.BackendJobSummary;
import com.jobbeacon.recommendation.backend.dto.IdsRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Turns ranked job ids into the cards that are shown or sent. */
@Component
@RequiredArgsConstructor
public class JobCardLoader {

    private final BackendClient backendClient;

    /**
     * The first {@code size} cards in the given order. Jobs the backend no longer has or that expired since the last
     * sync are skipped, and so are copies of a card already in the list (the crawler stored some postings twice, and
     * companies repost the same opening); later jobs take their place.
     */
    public List<BackendJobSummary> load(Collection<UUID> jobIds, int size) {
        if (jobIds.isEmpty() || size < 1) {
            return List.of();
        }
        Map<UUID, BackendJobSummary> byId = backendClient.findJobSummaries(new IdsRequest(jobIds)).stream()
            .collect(Collectors.toMap(BackendJobSummary::id, Function.identity(), (first, second) -> first));
        Set<CardKey> listed = new HashSet<>();
        return jobIds.stream()
            .map(byId::get)
            .filter(Objects::nonNull)
            .filter(card -> listed.add(CardKey.of(card)))
            .limit(size)
            .toList();
    }

    /** What makes two cards look the same to a user. */
    private record CardKey(String title, String companyName, Set<String> location) {

        static CardKey of(BackendJobSummary card) {
            return new CardKey(
                card.title() == null ? card.id().toString() : card.title().trim().toLowerCase(),
                card.companyName(),
                card.location() == null ? Set.of() : Set.copyOf(card.location()));
        }
    }
}
