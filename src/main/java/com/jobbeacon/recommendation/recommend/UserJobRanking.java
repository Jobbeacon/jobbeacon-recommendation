package com.jobbeacon.recommendation.recommend;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.jobbeacon.recommendation.backend.BackendClient;
import com.jobbeacon.recommendation.backend.dto.BackendContentJobs;
import com.jobbeacon.recommendation.config.RecommendationProperties;
import com.jobbeacon.recommendation.graph.GraphProjectionService;
import com.jobbeacon.recommendation.recommend.RankFusion.Source;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.neo4j.driver.exceptions.ClientException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Ranks the jobs found for one user by three sources, fused by their ranks (see {@link RankFusion}): Personalized
 * PageRank on the active projection (skills and behaviour, also of similar users), jobs with the words of a title the
 * user looks for, and jobs closest in meaning to their desired titles and CV. Either of the last two finds jobs the
 * graph does not lead to.
 *
 * <p>The PageRank result is cached per user and projection, so it runs at most once per user between two rebuilds; a
 * new projection has a new name and thus starts fresh cache entries.
 */
@Slf4j
@Component
public class UserJobRanking {

    /** What Neo4j reports when a GDS procedure itself fails, e.g. for a projection or source node that isn't there. */
    static final String PROCEDURE_FAILED = "Neo.ClientError.Procedure.ProcedureCallFailed";
    /** Most jobs the backend finds per content source. */
    private static final int MAX_CONTENT_JOBS = 200;
    private static final String NO_PROJECTION = "";

    private final RecommendationGraphRepository graphRepository;
    private final GraphProjectionService projectionService;
    private final BackendClient backendClient;
    private final RecommendationProperties properties;
    private final Cache<RankingKey, List<ScoredJob>> graphRankings;

    public UserJobRanking(
        RecommendationGraphRepository graphRepository,
        GraphProjectionService projectionService,
        BackendClient backendClient,
        RecommendationProperties properties
    ) {
        this.graphRepository = graphRepository;
        this.projectionService = projectionService;
        this.backendClient = backendClient;
        this.properties = properties;
        this.graphRankings = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(properties.cacheTtl())
            .build();
    }

    /** Best first; empty when no source knows anything about the user. */
    public List<ScoredJob> rank(UUID userId) {
        return fuse(graphRanking(userId), contentJobs(userId));
    }

    private List<ScoredJob> graphRanking(UUID userId) {
        String graphName = projectionService.activeGraphName().orElse(NO_PROJECTION);
        List<ScoredJob> cached = graphRankings.getIfPresent(new RankingKey(userId, graphName));
        if (cached != null) {
            return cached;
        }
        List<ScoredJob> ranking;
        try {
            ranking = pageRank(userId, graphName);
        } catch (ClientException e) {
            // Anything else (a missing GDS plugin, bad credentials, a broken query) is a fault to surface, not a user
            // without a ranking.
            if (!PROCEDURE_FAILED.equals(e.code())) {
                throw e;
            }
            // The projection may have been replaced (and dropped) between reading its name and running PageRank.
            String current = projectionService.activeGraphName().orElse(NO_PROJECTION);
            if (current.equals(graphName)) {
                // Normally a user whose every relationship is older than the interaction window or points at expired
                // jobs, and so is not in the projection. GDS reports other failures with the same code, hence the
                // warning, and hence no caching: the next request tries again.
                log.warn("PageRank failed for user {}, ranking without the graph: {}", userId, e.getMessage());
                return List.of();
            }
            graphName = current;
            ranking = pageRank(userId, graphName);
        }
        graphRankings.put(new RankingKey(userId, graphName), ranking);
        return ranking;
    }

    private List<ScoredJob> pageRank(UUID userId, String graphName) {
        return graphName.equals(NO_PROJECTION)
            ? List.of()
            : graphRepository.personalizedRanking(graphName, userId, properties.poolSize());
    }

    /** The sources found from what the user looks for only add to the list, so it does without them when they fail. */
    private BackendContentJobs contentJobs(UUID userId) {
        try {
            return backendClient.findContentJobs(new BackendContentJobs.Request(userId,
                Math.min(properties.titlePoolSize(), MAX_CONTENT_JOBS),
                Math.min(properties.semanticPoolSize(), MAX_CONTENT_JOBS)));
        } catch (FeignException e) {
            log.warn("Finding jobs by title and meaning failed for user {}: {}", userId, e.getMessage());
            return BackendContentJobs.NONE;
        }
    }

    private List<ScoredJob> fuse(List<ScoredJob> graph, BackendContentJobs content) {
        RecommendationProperties.Fusion fusion = properties.fusion();
        return RankFusion.fuse(List.of(
            new Source(graph.stream().map(ScoredJob::jobId).toList(), fusion.graphWeight()),
            new Source(content.titleJobIds(), fusion.titleWeight()),
            new Source(content.semanticJobIds(), fusion.semanticWeight())), fusion.k());
    }

    private record RankingKey(UUID userId, String graphName) {
    }
}
