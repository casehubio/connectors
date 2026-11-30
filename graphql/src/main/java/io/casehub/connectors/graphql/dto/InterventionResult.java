package io.casehub.connectors.graphql.dto;

import java.time.Instant;

public record InterventionResult(String id, String url, String reason,
                                  String screenshotRef, Instant submittedAt) {}
