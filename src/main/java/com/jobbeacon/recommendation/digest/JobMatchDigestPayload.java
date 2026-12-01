package com.jobbeacon.recommendation.digest;

import com.jobbeacon.recommendation.backend.dto.BackendJobSummary;

import java.util.List;
import java.util.UUID;

/**
 * Payload of {@code recommendation.job-match.digest}, as Jobbeacon-notification's JobMatchDigestPayload reads it.
 * {@code digestKey} names the run (its date), so a user gets one digest per day however many times it is sent.
 */
public record JobMatchDigestPayload(String digestKey, List<Job> jobs) {

    /**
     * What a job card in the digest shows. Salary is sent raw (as the backend stores it) and formatted by the
     * notification service, which owns how it is presented.
     *
     * @param url left out: the notification service links to the job's page on the frontend, whose address it knows
     */
    public record Job(
        UUID jobId,
        String title,
        String company,
        String url,
        Long minSalary,
        Long maxSalary,
        String currency,
        List<String> locations,
        String companyLogoUrl
    ) {

        static Job of(BackendJobSummary card) {
            return new Job(card.id(), card.title(), card.companyName(), null, card.minSalary(), card.maxSalary(),
                card.currency(), card.location() == null ? List.of() : card.location(), card.companyLogoUrl());
        }
    }

    static JobMatchDigestPayload of(String digestKey, List<BackendJobSummary> cards) {
        return new JobMatchDigestPayload(digestKey, cards.stream().map(Job::of).toList());
    }
}
