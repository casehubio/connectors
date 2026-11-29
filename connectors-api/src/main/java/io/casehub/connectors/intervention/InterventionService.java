package io.casehub.connectors.intervention;

import java.util.List;
import java.util.Optional;

public interface InterventionService {
    InterventionRequest submit(String url, String reason, String screenshotRef);
    List<InterventionRequest> pending();
    Optional<InterventionRequest> resolve(String id);
}
