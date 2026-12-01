package com.jobbeacon.recommendation.digest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jobbeacon.recommendation.backend.BackendClient;
import com.jobbeacon.recommendation.backend.dto.BackendIdPage;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DigestRecipientsTest {

  private final BackendClient backendClient = mock(BackendClient.class);
  private final DigestRecipients recipients = new DigestRecipients(backendClient,
      new JobMatchDigestProperties(true, "0 0 8 * * *", ZoneId.of("Asia/Ho_Chi_Minh"), 10, 2));

  @Test
  void pagesUntilAShortPage() {
    UUID a = UUID.randomUUID();
    UUID b = UUID.randomUUID();
    UUID c = UUID.randomUUID();
    when(backendClient.findCandidateIds(null, 2)).thenReturn(new BackendIdPage(List.of(a, b)));
    when(backendClient.findCandidateIds(b, 2)).thenReturn(new BackendIdPage(List.of(c)));

    List<UUID> seen = new ArrayList<>();
    recipients.forEach(seen::add);

    assertThat(seen).containsExactly(a, b, c);
  }
}
