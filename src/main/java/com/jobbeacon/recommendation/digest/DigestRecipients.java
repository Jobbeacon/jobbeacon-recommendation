package com.jobbeacon.recommendation.digest;

import com.jobbeacon.recommendation.backend.BackendClient;
import com.jobbeacon.recommendation.backend.dto.BackendIdPage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Who a digest is computed for: the users with a CV or saved jobs, i.e. the ones recommendations can know something
 * about. Whether a user wants the digest is decided by Jobbeacon-notification, which owns the preference.
 */
@Component
@RequiredArgsConstructor
public class DigestRecipients {

    private final BackendClient backendClient;
    private final JobMatchDigestProperties properties;

    /** Pages through the backend in id order; a failing page call ends the walk with its exception. */
    public void forEach(Consumer<UUID> recipient) {
        int pageSize = properties.recipientPageSize();
        UUID after = null;
        List<UUID> ids;
        do {
            BackendIdPage page = backendClient.findCandidateIds(after, pageSize);
            ids = page.ids();
            ids.forEach(recipient);
            after = ids.isEmpty() ? after : ids.getLast();
        } while (ids.size() == pageSize);
    }
}
