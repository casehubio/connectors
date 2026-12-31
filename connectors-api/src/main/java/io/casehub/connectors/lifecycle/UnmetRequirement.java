package io.casehub.connectors.lifecycle;

import java.util.List;

public record UnmetRequirement(String capability, String resource, List<String> sub, String reason, List<ResolutionOption> options) {}
