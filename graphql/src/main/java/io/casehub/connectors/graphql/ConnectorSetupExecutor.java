package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ConnectorSetupResult;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.yaml.step.runner.PlaybookRunConfig;
import io.casehub.yaml.step.runner.PlaybookRunnerCore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.ConfigProvider;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class ConnectorSetupExecutor {

    private final ConnectorRegistry registry;
    private final ProviderCredentialFacade credentialFacade;
    private final PlaybookRunnerCore playbookRunner;
    private final java.util.function.Consumer<ConnectorSetupCompleted> setupCompletedCallback;

    @Inject
    public ConnectorSetupExecutor(Instance<ConnectorRegistry> registryInstance,
                                  Instance<ProviderCredentialFacade> credentialFacadeInstance,
                                  Instance<PlaybookRunnerCore> playbookRunnerInstance,
                                  jakarta.enterprise.event.Event<ConnectorSetupCompleted> setupCompletedEvent) {
        this(registryInstance.isResolvable() ? registryInstance.get() : new ConnectorRegistry(),
             credentialFacadeInstance.isResolvable()
                     ? credentialFacadeInstance.get()
                     : new InMemoryCredentialFacade(Map.of()),
             playbookRunnerInstance.isResolvable() ? playbookRunnerInstance.get() : null,
             event -> setupCompletedEvent.fireAsync(event));
    }

    ConnectorSetupExecutor(ConnectorRegistry registry,
                           ProviderCredentialFacade credentialFacade,
                           PlaybookRunnerCore playbookRunner) {
        this(registry, credentialFacade, playbookRunner, event -> {});
    }

    ConnectorSetupExecutor(ConnectorRegistry registry,
                           ProviderCredentialFacade credentialFacade,
                           PlaybookRunnerCore playbookRunner,
                           java.util.function.Consumer<ConnectorSetupCompleted> setupCompletedCallback) {
        this.registry                = registry;
        this.credentialFacade        = credentialFacade;
        this.playbookRunner          = playbookRunner;
        this.setupCompletedCallback  = setupCompletedCallback;
    }

    ConnectorSetupExecutor(ConnectorRegistry registry,
                           ProviderCredentialFacade credentialFacade) {
        this(registry, credentialFacade, null);
    }

    public ConnectorSetupResult execute(String connectorId, boolean force, boolean dryRun) {
        var manifest = registry.manifest(connectorId)
                               .orElseThrow(() -> new IllegalArgumentException(
                                       "Unknown connector '" + connectorId + "'"));

        var status = registry.status(connectorId);
        if ((status == ConnectorStatus.READY || status == ConnectorStatus.SETTING_UP) && !force) {
            if (status == ConnectorStatus.SETTING_UP) {
                return new ConnectorSetupResult(connectorId, false, dryRun,
                                                "Connector setup in progress", List.of());
            }
            return new ConnectorSetupResult(connectorId, true, dryRun,
                                            "Connector already configured", List.of());
        }

        var fields = manifest.connector().auth() != null
                     ? manifest.connector().auth().fields() : List.<FieldDeclaration>of();
        var missing = fields.stream()
                            .filter(FieldDeclaration::isRequired)
                            .filter(f -> credentialFacade.resolve(connectorId, f.name()).isEmpty())
                            .map(FieldDeclaration::name)
                            .toList();

        if (!missing.isEmpty()) {
            return new ConnectorSetupResult(connectorId, false, dryRun,
                                            "Missing required credentials: " + missing, missing);
        }

        var setupPlaybook = manifest.connector().setupPlaybook();
        if (setupPlaybook == null) {
            if (!dryRun) {
                registry.setStatus(connectorId, ConnectorStatus.READY, null);
                setupCompletedCallback.accept(new ConnectorSetupCompleted(connectorId, ConnectorStatus.READY));
            }
            return new ConnectorSetupResult(connectorId, true, dryRun,
                                            "All required credentials configured — no setup playbook", List.of());
        }

        if (!dryRun) {
            registry.setStatus(connectorId, ConnectorStatus.SETTING_UP, null);
        }

        var vars = buildVars(connectorId, fields);
        try {
            return executePlaybook(connectorId, setupPlaybook, vars, dryRun);
        } catch (Exception e) {
            if (!dryRun) {
                registry.setStatus(connectorId, ConnectorStatus.ERROR, e.getMessage());
            }
            return new ConnectorSetupResult(connectorId, false, dryRun,
                    "Setup playbook failed: " + e.getMessage(), List.of());
        }
    }

    private Map<String, Object> buildVars(String connectorId,
                                          List<FieldDeclaration> fields) {
        var vars = new LinkedHashMap<String, Object>();
        for (var field : fields) {
            var value = credentialFacade.resolve(connectorId, field.name());
            if (value.isPresent()) {
                vars.put(field.name(), value.get());
            } else if (field.defaultValue() != null) {
                vars.put(field.name(), field.defaultValue());
            }
        }
        addEnvironmentVars(vars);
        return vars;
    }

    private void addEnvironmentVars(Map<String, Object> vars) {
        try {
            var config = ConfigProvider.getConfig();
            for (var key : List.of("webhook-base-url", "webhook-secret")) {
                config.getOptionalValue("casehub.connectors." + key, String.class)
                        .ifPresent(v -> vars.putIfAbsent(key, v));
            }
        } catch (IllegalStateException e) {
            // No config provider available (unit tests without CDI)
        }
    }

    private ConnectorSetupResult executePlaybook(String connectorId, String setupPlaybook,
                                                 Map<String, Object> vars, boolean dryRun) {
        if (playbookRunner == null) {
            registry.setStatus(connectorId, ConnectorStatus.ERROR,
                               "Playbook runner not available");
            return new ConnectorSetupResult(connectorId, false, dryRun,
                                            "Playbook runner not available", List.of());
        }

        var playbookPath = resolvePlaybookPath(setupPlaybook);
        if (playbookPath == null) {
            registry.setStatus(connectorId, ConnectorStatus.ERROR,
                               "Playbook root not found on classpath");
            return new ConnectorSetupResult(connectorId, false, dryRun,
                                            "Playbook root not found on classpath", List.of());
        }

        var config = new PlaybookRunConfig(dryRun, vars, null, null);
        var result = playbookRunner.run(playbookPath, config);

        if (result.success()) {
            if (!dryRun) {
                registry.setStatus(connectorId, ConnectorStatus.READY, null);
                setupCompletedCallback.accept(new ConnectorSetupCompleted(connectorId, ConnectorStatus.READY));
            }
            return new ConnectorSetupResult(connectorId, true, dryRun,
                                            "Setup playbook completed successfully", List.of());
        } else {
            if (!dryRun) {registry.setStatus(connectorId, ConnectorStatus.ERROR, result.error());}
            return new ConnectorSetupResult(connectorId, false, dryRun,
                                            "Setup playbook failed: " + result.error(), List.of());
        }
    }

    Path resolvePlaybookPath(String setupPlaybook) {
        var playbooksRoot = PlaybookRunnerCore.resolveClasspathRoot("playbooks");
        if (playbooksRoot == null) {return null;}
        var playbookName = setupPlaybook.startsWith("playbooks/")
                           ? setupPlaybook.substring("playbooks/".length())
                           : setupPlaybook;
        return playbooksRoot.resolve(playbookName);
    }

}
