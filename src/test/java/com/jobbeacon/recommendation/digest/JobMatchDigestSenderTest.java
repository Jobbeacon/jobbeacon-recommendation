package com.jobbeacon.recommendation.digest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.jobbeacon.recommendation.backend.dto.BackendJobSummary;
import com.jobbeacon.recommendation.digest.JobMatchDigestSender.Outcome;
import com.jobbeacon.recommendation.messaging.EventPublisher;
import com.jobbeacon.recommendation.recommend.TopPersonalizedJobs;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JobMatchDigestSenderTest {

  private static final UUID USER = UUID.randomUUID();

  private final TopPersonalizedJobs topPersonalizedJobs = mock(TopPersonalizedJobs.class);
  private final EventPublisher publisher = mock(EventPublisher.class);
  private final JobMatchDigestSender sender = new JobMatchDigestSender(topPersonalizedJobs, publisher,
      new JobMatchDigestProperties(true, "0 0 8 * * *", ZoneId.of("Asia/Ho_Chi_Minh"), 10, 500));

  @Test
  void publishesTheTopJobsUnderTheDigestKey() {
    BackendJobSummary card = new BackendJobSummary(UUID.randomUUID(), "Java Developer", "Acme", 10_000_000L,
        25_000_000L, List.of("Hà Nội"), "VND", "https://cdn.example.com/acme.png", null);
    when(topPersonalizedJobs.find(USER, 10)).thenReturn(List.of(card));
    when(publisher.publish(anyString(), anyString(), any(), any())).thenReturn(true);

    assertThat(sender.send(USER, "2026-11-30")).isEqualTo(Outcome.SENT);
    verify(publisher).publish("recommendation.job-match.digest", "JOB_MATCH_DIGEST", USER,
        new JobMatchDigestPayload("2026-11-30",
            List.of(new JobMatchDigestPayload.Job(card.id(), "Java Developer", "Acme", null, 10_000_000L,
                25_000_000L, "VND", List.of("Hà Nội"), "https://cdn.example.com/acme.png"))));
  }

  @Test
  void noPersonalizedJobsMeansNoDigest() {
    when(topPersonalizedJobs.find(USER, 10)).thenReturn(List.of());

    assertThat(sender.send(USER, "2026-11-30")).isEqualTo(Outcome.NO_JOBS);
    verifyNoInteractions(publisher);
  }

  @Test
  void aDroppedEventIsReportedAsFailed() {
    when(topPersonalizedJobs.find(USER, 10)).thenReturn(List.of(mock(BackendJobSummary.class)));
    when(publisher.publish(anyString(), anyString(), any(), any())).thenReturn(false);

    assertThat(sender.send(USER, "2026-11-30")).isEqualTo(Outcome.FAILED);
  }
}
