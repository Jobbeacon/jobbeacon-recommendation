package com.jobbeacon.recommendation.digest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jobbeacon.recommendation.digest.JobMatchDigestSender.Outcome;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class JobMatchDigestRunTest {

  private static final LocalDate DAY = LocalDate.of(2026, 11, 30);

  private final DigestRecipients recipients = mock(DigestRecipients.class);
  private final JobMatchDigestSender sender = mock(JobMatchDigestSender.class);
  private final JobMatchDigestRun run = new JobMatchDigestRun(recipients, sender);

  @Test
  void aFailingUserDoesNotStopTheOthers() {
    UUID sent = UUID.randomUUID();
    UUID failing = UUID.randomUUID();
    UUID empty = UUID.randomUUID();
    givenRecipients(List.of(failing, sent, empty));
    when(sender.send(failing, "2026-11-30")).thenThrow(new IllegalStateException("neo4j down"));
    when(sender.send(sent, "2026-11-30")).thenReturn(Outcome.SENT);
    when(sender.send(empty, "2026-11-30")).thenReturn(Outcome.NO_JOBS);

    assertThat(run.run(DAY)).containsExactlyInAnyOrderEntriesOf(
        Map.of(Outcome.SENT, 1, Outcome.NO_JOBS, 1, Outcome.FAILED, 1));
  }

  @Test
  void unreadableRecipientsEndTheRunWithoutThrowing() {
    doThrow(new IllegalStateException("backend down")).when(recipients).forEach(any());

    assertThat(run.run(DAY)).isEmpty();
  }

  @SuppressWarnings("unchecked")
  private void givenRecipients(List<UUID> userIds) {
    doAnswer(call -> {
      userIds.forEach(((Consumer<UUID>) call.getArgument(0)));
      return null;
    }).when(recipients).forEach(any());
  }
}
