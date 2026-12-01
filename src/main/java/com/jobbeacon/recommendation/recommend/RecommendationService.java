package com.jobbeacon.recommendation.recommend;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.jobbeacon.recommendation.backend.dto.BackendJobSummary;
import com.jobbeacon.recommendation.config.RecommendationProperties;
import com.jobbeacon.recommendation.web.ApiException;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Builds the recommended jobs feed of the frontend:
 * <ol>
 *   <li>Rank: see {@link UserJobRanking}.</li>
 *   <li>Fill: when the sources know too little about the user (no CV, no activity, or no projection yet) the pool is
 *   topped up with the newest jobs.</li>
 *   <li>Adjust: see {@link UserJobState}. Hidden jobs are left out, seen jobs move to the end, and the job preference
 *   raises or lowers the rest.</li>
 *   <li>Shuffle: personalized jobs first, then the newest, each part in a random order weighted by score (see
 *   {@link WeightedShuffle}), so every request shows a different list.</li>
 * </ol>
 */
@Service
public class RecommendationService {

    static final String INVALID_SIZE = "recommendation_invalid_size";
    /** How many cards to ask the backend for; it accepts 1000. */
    private static final int MAX_CARDS = 500;
    private static final int MAX_MATCHED_SKILLS = 3;
    private static final String NEWEST_JOBS_KEY = "";

    private final UserJobRanking ranking;
    private final UserJobStateReader stateReader;
    private final JobCardLoader cardLoader;
    private final RecommendationGraphRepository graphRepository;
    private final RecommendationProperties properties;
    private final Cache<String, List<UUID>> newestJobs;

    public RecommendationService(
        UserJobRanking ranking,
        UserJobStateReader stateReader,
        JobCardLoader cardLoader,
        RecommendationGraphRepository graphRepository,
        RecommendationProperties properties
    ) {
        this.ranking = ranking;
        this.stateReader = stateReader;
        this.cardLoader = cardLoader;
        this.graphRepository = graphRepository;
        this.properties = properties;
        this.newestJobs = Caffeine.newBuilder()
            .maximumSize(1)
            .expireAfterWrite(properties.fallbackTtl())
            .build();
    }

    public RecommendedJobsResponse recommend(UUID userId, int size) {
        if (size < 1 || size > properties.maxSize()) {
            throw ApiException.badRequest(INVALID_SIZE);
        }

        List<ScoredJob> ranked = ranking.rank(userId);
        // Fetched with room for the jobs that are filtered out below, which come out of the same list.
        List<UUID> newest = newestJobs.get(NEWEST_JOBS_KEY, key -> graphRepository.newestJobs(properties.poolSize() * 2));
        List<UUID> candidates = Stream.concat(ranked.stream().map(ScoredJob::jobId), newest.stream()).distinct().toList();
        UserJobState state = stateReader.read(userId, candidates);

        List<ScoredJob> personalized = state.newJobsBestFirst(ranked);
        List<ScoredJob> fallback = fallback(newest, personalized, state);

        RandomGenerator random = ThreadLocalRandom.current();
        // Seen jobs only show up when nothing else is left, the one seen longest ago first.
        List<UUID> ordered = Stream.of(
                shuffled(personalized, random),
                shuffled(fallback, random),
                state.seen().stream())
            .flatMap(ids -> ids)
            .limit(MAX_CARDS)
            .toList();

        List<BackendJobSummary> content = cardLoader.load(ordered, size);
        List<UUID> shown = content.stream().map(BackendJobSummary::id).toList();
        return new RecommendedJobsResponse(content, anyPersonalized(shown, personalized, state), matchedSkills(userId, shown));
    }

    /** The best of the newest jobs that are not in the list already, as many as the pool is short of. */
    private List<ScoredJob> fallback(List<UUID> newest, List<ScoredJob> personalized, UserJobState state) {
        Set<UUID> listed = personalized.stream().map(ScoredJob::jobId).collect(Collectors.toSet());
        List<UUID> unlisted = newest.stream()
            .filter(id -> !listed.contains(id) && state.isNew(id))
            .toList();
        // Newer jobs weigh more, so they still tend to come first after the shuffle.
        return IntStream.range(0, unlisted.size())
            .mapToObj(rank -> state.boosted(new ScoredJob(unlisted.get(rank), 1.0 / (rank + 1))))
            .sorted(Comparator.comparingDouble(ScoredJob::score).reversed())
            .limit(Math.max(0, properties.poolSize() - personalized.size()))
            .toList();
    }

    private Stream<UUID> shuffled(List<ScoredJob> jobs, RandomGenerator random) {
        return WeightedShuffle.shuffle(jobs, properties.samplingTemperature(), random).stream().map(ScoredJob::jobId);
    }

    private static boolean anyPersonalized(List<UUID> shown, List<ScoredJob> personalized, UserJobState state) {
        Set<UUID> personalizedIds = personalized.stream().map(ScoredJob::jobId).collect(Collectors.toSet());
        return shown.stream().anyMatch(id ->
            personalizedIds.contains(id) || PreferenceBoost.factor(state.match(id)) > 1.0);
    }

    private Map<UUID, List<String>> matchedSkills(UUID userId, List<UUID> shown) {
        return shown.isEmpty() ? Map.of() : graphRepository.matchedSkills(userId, shown, MAX_MATCHED_SKILLS);
    }
}
