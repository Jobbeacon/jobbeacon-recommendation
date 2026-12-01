package com.jobbeacon.recommendation.recommend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobbeacon.recommendation.backend.dto.BackendJobSummary;
import com.jobbeacon.recommendation.backend.dto.BackendRecommendationContext.PreferenceMatch;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TopPersonalizedJobsTest {

  private static final UUID USER = UUID.randomUUID();

  private final UserJobRanking ranking = mock(UserJobRanking.class);
  private final UserJobStateReader stateReader = mock(UserJobStateReader.class);
  private final JobCardLoader cardLoader = mock(JobCardLoader.class);
  private final TopPersonalizedJobs top = new TopPersonalizedJobs(ranking, stateReader, cardLoader);

  @Test
  void bestNewJobsFirstWithoutHiddenOrSeenOnes() {
    ScoredJob best = new ScoredJob(UUID.randomUUID(), 0.9);
    ScoredJob saved = new ScoredJob(UUID.randomUUID(), 0.8);
    ScoredJob seen = new ScoredJob(UUID.randomUUID(), 0.7);
    ScoredJob preferred = new ScoredJob(UUID.randomUUID(), 0.5);
    when(ranking.rank(USER)).thenReturn(List.of(best, saved, seen, preferred));
    when(stateReader.read(any(), any())).thenReturn(new UserJobState(Set.of(saved.jobId()), Set.of(seen.jobId()),
        Map.of(preferred.jobId(), new PreferenceMatch(preferred.jobId(), true, true, true, null))));
    List<BackendJobSummary> cards = List.of(mock(BackendJobSummary.class));
    when(cardLoader.load(List.of(preferred.jobId(), best.jobId()), 10)).thenReturn(cards);

    assertThat(top.find(USER, 10)).isSameAs(cards);
  }

  @Test
  void aUserNoSourceKnowsGetsNothingRatherThanTheNewestJobs() {
    when(ranking.rank(USER)).thenReturn(List.of());

    assertThat(top.find(USER, 10)).isEmpty();
    verify(stateReader, never()).read(any(), any());
    verify(cardLoader, never()).load(any(), org.mockito.ArgumentMatchers.anyInt());
  }
}
