package com.pollpulse.voting;

import java.util.List;

/**
 * Outcome of one voter import or auto-registration run.
 *
 * <p>{@code notFound} and {@code ineligible} list the emails that were skipped,
 * so the administrator can fix the source data and upload again.
 */
public record ImportReport(
        int imported,
        int duplicates,
        List<String> notFound,
        List<String> ineligible) {
}
