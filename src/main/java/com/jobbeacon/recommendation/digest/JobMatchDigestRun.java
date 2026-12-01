package com.jobbeacon.recommendation.digest;

import com.jobbeacon.recommendation.digest.JobMatchDigestSender.Outcome;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * One run of the daily digest: every recipient in turn. A user that fails is logged and skipped, so one bad user
 * cannot cost everyone else their digest; a run that fails as a whole (the backend down) is not retried until the
 * next day, which the notification service's per-day dedupe would make safe to do by hand.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobMatchDigestRun {

    private final DigestRecipients recipients;
    private final JobMatchDigestSender sender;

    public Map<Outcome, Integer> run(LocalDate digestDate) {
        String digestKey = digestDate.toString();
        Map<Outcome, Integer> outcomes = new EnumMap<>(Outcome.class);
        log.info("Job match digest {} started", digestKey);
        try {
            recipients.forEach(userId -> outcomes.merge(sendSafely(userId, digestKey), 1, Integer::sum));
        } catch (Exception e) {
            log.error("Job match digest {} stopped early, reading recipients failed: {}", digestKey, e.getMessage(), e);
        }
        log.info("Job match digest {} finished: {}", digestKey, outcomes);
        return outcomes;
    }

    private Outcome sendSafely(UUID userId, String digestKey) {
        try {
            return sender.send(userId, digestKey);
        } catch (Exception e) {
            log.warn("Job match digest {} failed for user {}: {}", digestKey, userId, e.getMessage());
            return Outcome.FAILED;
        }
    }
}
