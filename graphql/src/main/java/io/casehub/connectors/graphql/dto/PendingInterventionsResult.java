package io.casehub.connectors.graphql.dto;

import java.time.Instant;
import java.util.List;

public record PendingInterventionsResult(List<InterventionEntry> interventions) {
    public record InterventionEntry(String id, String url, String reason,
                                     String screenshotRef, Instant submittedAt) {}
}
