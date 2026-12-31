package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.BrowserAuthResult;
import io.casehub.connectors.graphql.dto.ConnectorDetailedStatus;
import io.casehub.connectors.graphql.dto.ConnectorDiscoverResult;
import io.casehub.connectors.graphql.dto.ConnectorHealthResult;
import io.casehub.connectors.graphql.dto.ConnectorSetupResult;
import io.casehub.connectors.graphql.dto.CredentialInputResult;
import io.casehub.connectors.graphql.dto.InterventionResolveResult;
import io.casehub.connectors.graphql.dto.InterventionResult;
import io.casehub.connectors.graphql.dto.PendingInterventionsResult;
import io.casehub.connectors.graphql.dto.SetupStatusResult;
import io.casehub.connectors.intervention.InterventionQueue;
import io.casehub.connectors.intervention.InterventionService;
import io.casehub.connectors.lifecycle.ConfigAwareCredentialFacade;
import io.casehub.connectors.lifecycle.ConnectivityChecker;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorRegistry.RegisteredConnector;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.desiredstate.goal.GoalDefinition;
import io.casehub.desiredstate.goal.GoalPlanner;
import io.casehub.desiredstate.goal.GoalPlanningException;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.GoalRequirement;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.platform.api.mcp.McpDomain;
import io.casehub.platform.api.mcp.PlatformMutation;
import io.casehub.platform.api.mcp.PlatformQuery;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
@McpDomain(value = "connectors/lifecycle", app = "connectors",
        summary = "Connector lifecycle — discovery, configuration status, setup, health")
public class ConnectorLifecycleOperations {

    private final ConnectorRegistry registry;
    private final ProviderCredentialFacade credentialFacade;
    private final CredentialFormService formService;
    private final OAuthConsentService oauthConsentService;
    private final ConnectorSetupExecutor setupExecutor;
    private final InterventionService    interventionService;
    private final BrowserAuthWaiter      browserAuthWaiter;
    private final GoalRegistry           goalRegistry;
    private final GoalStateEvaluator     goalStateEvaluator;
    private final GoalPlanner            goalPlanner;
    private final io.casehub.connectors.mobile.spi.MobilePlatformService mobilePlatformService;


    @Inject
    public ConnectorLifecycleOperations(Instance<ConnectorRegistry> registryInstance,
                                        Instance<ProviderCredentialFacade> credentialFacadeInstance,
                                        Instance<CredentialFormService> formServiceInstance,
                                        Instance<OAuthConsentService> oauthConsentServiceInstance,
                                        Instance<ConnectorSetupExecutor> setupExecutorInstance,
                                        Instance<InterventionService> interventionServiceInstance,
                                        Instance<BrowserAuthWaiter> browserAuthWaiterInstance,
                                        Instance<GoalRegistry> goalRegistryInstance,
                                        Instance<GoalStateEvaluator> goalStateEvaluatorInstance,
                                        Instance<GoalPlanner> goalPlannerInstance,
                                        Instance<io.casehub.connectors.mobile.spi.MobilePlatformService> mobilePlatformServiceInstance) {
        this(registryInstance.isResolvable() ? registryInstance.get() : new ConnectorRegistry(),
             credentialFacadeInstance.isResolvable()
             ? credentialFacadeInstance.get()
             : new InMemoryCredentialFacade(Map.of()),
             formServiceInstance.isResolvable() ? formServiceInstance.get() : null,
             oauthConsentServiceInstance.isResolvable() ? oauthConsentServiceInstance.get() : null,
             setupExecutorInstance.isResolvable() ? setupExecutorInstance.get() : null,
             interventionServiceInstance.isResolvable()
             ? interventionServiceInstance.get()
             : new InterventionQueue(java.time.Duration.ofMinutes(10)),
             browserAuthWaiterInstance.isResolvable() ? browserAuthWaiterInstance.get() : null,
             goalRegistryInstance.isResolvable() ? goalRegistryInstance.get() : null,
             goalStateEvaluatorInstance.isResolvable() ? goalStateEvaluatorInstance.get() : null,
             goalPlannerInstance.isResolvable() ? goalPlannerInstance.get() : null,
             mobilePlatformServiceInstance.isResolvable() ? mobilePlatformServiceInstance.get() : null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade) {
        this(registry, credentialFacade, null, null, null, new InterventionQueue(java.time.Duration.ofMinutes(10)), null, null, null, null, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService) {
        this(registry, credentialFacade, formService, null, null, new InterventionQueue(java.time.Duration.ofMinutes(10)), null, null, null, null, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService,
                                 OAuthConsentService oauthConsentService) {
        this(registry, credentialFacade, formService, oauthConsentService, null, new InterventionQueue(java.time.Duration.ofMinutes(10)), null, null, null, null, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService,
                                 OAuthConsentService oauthConsentService,
                                 ConnectorSetupExecutor setupExecutor) {
        this(registry, credentialFacade, formService, oauthConsentService, setupExecutor,
             new InterventionQueue(java.time.Duration.ofMinutes(10)), null, null, null, null, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService,
                                 OAuthConsentService oauthConsentService,
                                 ConnectorSetupExecutor setupExecutor,
                                 InterventionService interventionService) {
        this(registry, credentialFacade, formService, oauthConsentService,
             setupExecutor, interventionService, null, null, null, null, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService,
                                 OAuthConsentService oauthConsentService,
                                 ConnectorSetupExecutor setupExecutor,
                                 InterventionService interventionService,
                                 BrowserAuthWaiter browserAuthWaiter) {
        this(registry, credentialFacade, formService, oauthConsentService,
             setupExecutor, interventionService, browserAuthWaiter, null, null, null, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService,
                                 OAuthConsentService oauthConsentService,
                                 ConnectorSetupExecutor setupExecutor,
                                 InterventionService interventionService,
                                 BrowserAuthWaiter browserAuthWaiter,
                                 GoalRegistry goalRegistry,
                                 GoalStateEvaluator goalStateEvaluator) {
        this(registry, credentialFacade, formService, oauthConsentService,
             setupExecutor, interventionService, browserAuthWaiter, goalRegistry, goalStateEvaluator, null, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService,
                                 OAuthConsentService oauthConsentService,
                                 ConnectorSetupExecutor setupExecutor,
                                 InterventionService interventionService,
                                 BrowserAuthWaiter browserAuthWaiter,
                                 GoalRegistry goalRegistry,
                                 GoalStateEvaluator goalStateEvaluator,
                                 GoalPlanner goalPlanner) {
        this(registry, credentialFacade, formService, oauthConsentService,
             setupExecutor, interventionService, browserAuthWaiter, goalRegistry, goalStateEvaluator, goalPlanner, null);
    }

    ConnectorLifecycleOperations(ConnectorRegistry registry,
                                 ProviderCredentialFacade credentialFacade,
                                 CredentialFormService formService,
                                 OAuthConsentService oauthConsentService,
                                 ConnectorSetupExecutor setupExecutor,
                                 InterventionService interventionService,
                                 BrowserAuthWaiter browserAuthWaiter,
                                 GoalRegistry goalRegistry,
                                 GoalStateEvaluator goalStateEvaluator,
                                 GoalPlanner goalPlanner,
                                 io.casehub.connectors.mobile.spi.MobilePlatformService mobilePlatformService) {
        this.registry            = registry;
        this.credentialFacade    = credentialFacade;
        this.formService         = formService;
        this.oauthConsentService = oauthConsentService;
        this.setupExecutor       = setupExecutor;
        this.interventionService = interventionService;
        this.browserAuthWaiter   = browserAuthWaiter;
        this.goalRegistry        = goalRegistry;
        this.goalStateEvaluator  = goalStateEvaluator;
        this.goalPlanner         = goalPlanner;
        this.mobilePlatformService = mobilePlatformService;
    }


    @PlatformQuery("List all manifest-discovered connectors with auth requirements and configuration status")
    public ConnectorDiscoverResult connectorDiscover(String platform) {
        var all = registry.all().stream()
                .filter(r -> platform == null || r.manifest().connector().platform().equals(platform))
                .map(this::toDiscoveredConnector)
                .toList();
        return new ConnectorDiscoverResult(all);
    }

    @PlatformQuery("Detailed credential and health status for a specific connector or all connectors")
    public List<ConnectorDetailedStatus> connectorStatus(String connectorId) {
        if (connectorId != null) {
            var manifest = registry.manifest(connectorId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Unknown connector '" + connectorId + "'. Available: "
                            + registry.all().stream().map(r -> r.manifest().connector().id()).toList()));
            var status = registry.status(connectorId);
            return List.of(toDetailedStatus(connectorId, manifest, status));
        }
        return registry.all().stream()
                .map(r -> toDetailedStatus(
                        r.manifest().connector().id(), r.manifest(), r.status()))
                .toList();
    }

    @PlatformMutation("Execute setup playbook for a connector")
    public ConnectorSetupResult connectorSetup(String connectorId, boolean force, boolean dryRun) {
        if (setupExecutor != null) {
            return setupExecutor.execute(connectorId, force, dryRun);
        }
        var manifest = registry.manifest(connectorId)
                               .orElseThrow(() -> new IllegalArgumentException(
                                       "Unknown connector '" + connectorId + "'"));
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
        return new ConnectorSetupResult(connectorId, true, dryRun,
                                        "All required credentials configured", List.of());
    }

    @PlatformQuery("Health check summary across all configured connectors")
    public ConnectorHealthResult connectorHealth() {
        var entries = registry.configured().stream()
                .map(this::toHealthEntry)
                .toList();
        return new ConnectorHealthResult(entries);
    }

    @PlatformMutation("Open a browser form for secure credential entry — values never enter LLM context")
    public CredentialInputResult credentialInput(String connectorId) {
        var manifest = registry.manifest(connectorId)
                               .orElseThrow(() -> new IllegalArgumentException(
                                       "Unknown connector '" + connectorId + "'. Available: "
                                       + registry.all().stream().map(r -> r.manifest().connector().id()).toList()));

        var auth = manifest.connector().auth();
        if (auth != null && auth.oauth() != null && oauthConsentService != null) {
            var credentialKey = manifest.connector().credentialKey();
            var request = oauthConsentService.buildAuthorizationUrl(credentialKey);
            return new CredentialInputResult(connectorId,
                    "Open the OAuth authorization URL to grant access. "
                    + "Tokens are stored directly — they never appear in this conversation.",
                    request.url());
        }

        if (formService == null) {
            return new CredentialInputResult(connectorId,
                                             "Credential form service not available", null);
        }

        var token   = formService.createSession(connectorId, manifest);
        var formUrl = "/api/connectors/lifecycle/credential-form?token=" + token;

        return new CredentialInputResult(connectorId,
                                         "Open the form URL to enter credentials securely. "
                                         + "Values are stored directly — they never appear in this conversation.",
                                         formUrl);
    }

    @PlatformMutation("Request human intervention during connector setup — pauses the flow until resolved")
    public InterventionResult setupRequestIntervention(String url, String reason, String screenshotRef) {
        var request = interventionService.submit(url, reason, screenshotRef);
        return new InterventionResult(request.id(), request.url(), request.reason(),
                                      request.screenshotRef(), request.submittedAt());
    }

    @PlatformQuery("List pending intervention requests awaiting human resolution")
    public PendingInterventionsResult setupPendingInterventions() {
        var entries = interventionService.pending().stream()
                                         .map(r -> new PendingInterventionsResult.InterventionEntry(
                                                 r.id(), r.url(), r.reason(), r.screenshotRef(), r.submittedAt()))
                                         .toList();
        return new PendingInterventionsResult(entries);
    }

    @PlatformMutation("Mark an intervention as resolved — resumes the setup flow")
    public InterventionResolveResult setupResolveIntervention(String interventionId) {
        var resolved = interventionService.resolve(interventionId);
        return new InterventionResolveResult(resolved.isPresent(), interventionId);
    }

    @PlatformMutation("Wait for OAuth callback — blocks until credentials arrive or timeout triggers intervention")
    public BrowserAuthResult setupAwaitCallback(String connectorId, Integer timeoutSeconds, String authUrl) {
        var manifest = registry.manifest(connectorId)
                               .orElseThrow(() -> new IllegalArgumentException(
                                       "Unknown connector '" + connectorId + "'"));
        if (browserAuthWaiter == null) {
            throw new IllegalStateException("BrowserAuthWaiter not available");
        }

        var credentialKey = manifest.connector().credentialKey();
        var timeout       = java.time.Duration.ofSeconds(timeoutSeconds != null ? timeoutSeconds : 30);

        try {
            var key = browserAuthWaiter.awaitCallback(credentialKey, timeout)
                                       .get(timeout.toSeconds() + 5, java.util.concurrent.TimeUnit.SECONDS);
            return BrowserAuthResult.completed(key);
        } catch (Exception e) {
            var url = authUrl != null ? authUrl : "OAuth URL for " + connectorId;
            var intervention = interventionService.submit(url,
                                                          "OAuth callback timeout — possible CAPTCHA or consent not completed", null);
            return BrowserAuthResult.interventionRequested(intervention.id(), url);
        }
    }


    @PlatformQuery("Goal-aware setup status — returns goal chain with satisfaction states for the pages goal-progress component")
    public SetupStatusResult connectorSetupStatus(String connectorId) {return connectorSetupStatus(connectorId, new java.util.HashSet<>(java.util.Set.of(connectorId)));}

    private SetupStatusResult connectorSetupStatus(String connectorId, java.util.Set<String> visited) {
        var manifest = registry.manifest(connectorId)
                               .orElseThrow(() -> new IllegalArgumentException(
                                       "Unknown connector '" + connectorId + "'"));
        var decl   = manifest.connector();
        var status = registry.status(connectorId);
        var goals  = new java.util.ArrayList<SetupStatusResult.GoalNode>();
        var plannerGraph = buildGraphFromPlanner(connectorId);
        boolean usePlannerEdges = plannerGraph != null;

        if (plannerGraph != null) {
            goals.addAll(plannerGraph.goalNodes());
        } else {
            if (decl.requires() != null) {
                for (var req : decl.requires()) {
                    var capLabel = req.capability() + (req.sub() != null && !req.sub().isEmpty()
                                                       ? " (" + String.join(", ", req.sub()) + ")" : "");
                    var providers = registry.all().stream()
                                            .filter(r -> r.manifest().connector().provides() != null
                                                         && r.manifest().connector().provides().stream()
                                                             .anyMatch(p -> p.capability().equals(req.capability())))
                                            .toList();
                    boolean satisfied = providers.stream()
                                                 .anyMatch(r -> r.status() == ConnectorStatus.READY);
                    goals.add(new SetupStatusResult.GoalNode(
                            "capability:" + req.capability(),
                            capLabel + " provider",
                            satisfied ? "satisfied" : "blocked",
                            satisfied ? "Provided by " + providers.stream()
                                                                  .filter(r -> r.status() == ConnectorStatus.READY)
                                                                  .map(r -> r.manifest().connector().id())
                                                                  .findFirst().orElse("unknown")
                                      : req.reason()));
                }
            }

            if (goalRegistry != null && goalStateEvaluator != null) {
                var connectorGoals = goalRegistry.all().stream()
                                                 .filter(g -> g.name().startsWith(connectorId + "-"))
                                                 .filter(g -> g.provides().isEmpty())
                                                 .toList();
                var discoveredCapabilities = new java.util.LinkedHashSet<String>();
                for (var goal : connectorGoals) {
                    for (var req : goal.requires()) {
                        if (req instanceof GoalRequirement.Capability cap) {
                            String capKey = cap.sub() != null ? cap.name() + "/" + cap.sub() : cap.name();
                            discoveredCapabilities.add(capKey);
                        }
                    }
                }
                for (String capKey : discoveredCapabilities) {
                    if (goals.stream().noneMatch(g -> g.id().equals("capability:" + capKey))) {
                        var candidates = goalRegistry.resolutionCandidates(capKey, goalStateEvaluator);
                        boolean satisfied = candidates.stream()
                                                      .anyMatch(c -> c.available() && goalStateEvaluator.isSatisfied(c.goal()));
                        if (!candidates.isEmpty()) {
                            String description;
                            if (satisfied) {
                                var satisfiedGoal = candidates.stream()
                                        .filter(c -> goalStateEvaluator.isSatisfied(c.goal()))
                                        .findFirst().orElse(null);
                                description = satisfiedGoal != null
                                        ? satisfiedGoal.goal().description()
                                        : "Resolved";
                            } else {
                                description = "Choose a resolution path";
                            }
                            goals.add(new SetupStatusResult.GoalNode(
                                    "capability:" + capKey,
                                    capKey,
                                    satisfied ? "satisfied" : "blocked",
                                    description));
                        }
                    }
                }
            }
        }

        var fields = decl.auth() != null && decl.auth().fields() != null ? decl.auth().fields() : List.<FieldDeclaration>of();
        var credKey = decl.credentialKey();
        var missingFields = fields.stream()
                                  .filter(FieldDeclaration::isRequired)
                                  .filter(f -> {
                                      if (credentialFacade != null && credentialFacade.resolve(credKey, f.name()).isPresent()) return false;
                                      return f.defaultValue() == null;
                                  })
                                  .toList();

        if (!missingFields.isEmpty()) {
            goals.add(new SetupStatusResult.GoalNode(
                    "credentials:" + connectorId,
                    "Enter credentials",
                    goals.stream().anyMatch(g -> "blocked".equals(g.status())) ? "pending" : "active",
                    "Provide " + missingFields.stream().map(FieldDeclaration::description).toList()));
        } else {
            goals.add(new SetupStatusResult.GoalNode(
                    "credentials:" + connectorId,
                    "Credentials configured",
                    "satisfied",
                    null));
        }

        boolean connectivitySatisfied = true;
        ConnectivityChecker.ConnectivityResult cachedConnectivityResult = null;
        if (decl.health() != null && (decl.health().endpoint() != null || "json-rpc".equals(decl.health().type()))) {
            boolean credsSatisfied = missingFields.isEmpty();
            String connectivityStatus;
            if (status == ConnectorStatus.READY) {
                connectivityStatus = "satisfied";
            } else if (!credsSatisfied || goals.stream().anyMatch(g -> "blocked".equals(g.status()))) {
                connectivityStatus = "pending";
                connectivitySatisfied = false;
            } else if ("json-rpc".equals(decl.health().type())) {
                var resolvedFields = new java.util.LinkedHashMap<String, String>();
                for (var f : fields) {
                    credentialFacade.resolve(credKey, f.name())
                            .or(() -> java.util.Optional.ofNullable(f.defaultValue()))
                            .ifPresent(v -> resolvedFields.put(f.name(), v));
                }
                var configLookup = (this.credentialFacade instanceof ConfigAwareCredentialFacade caf)
                        ? caf.configLookup() : (java.util.function.Function<String, java.util.Optional<String>>) k -> java.util.Optional.empty();
                var resolvedSocket = ConnectivityChecker.resolveConfigExpressions(
                        ConnectivityChecker.interpolateFields(decl.health().socket(), resolvedFields), configLookup);
                cachedConnectivityResult = ConnectivityChecker.checkJsonRpc(resolvedSocket, decl.health().method());
                if ("connected".equals(cachedConnectivityResult.status())) {
                    connectivityStatus = "satisfied";
                } else {
                    connectivityStatus = "active";
                    connectivitySatisfied = false;
                }
            } else {
                var resolvedFields = new java.util.LinkedHashMap<String, String>();
                for (var f : fields) {
                    credentialFacade.resolve(credKey, f.name())
                            .or(() -> java.util.Optional.ofNullable(f.defaultValue()))
                            .ifPresent(v -> resolvedFields.put(f.name(), v));
                }
                var configLookup = (this.credentialFacade instanceof ConfigAwareCredentialFacade caf)
                        ? caf.configLookup() : (java.util.function.Function<String, java.util.Optional<String>>) k -> java.util.Optional.empty();
                cachedConnectivityResult = ConnectivityChecker.check(decl.health().endpoint(), resolvedFields, configLookup);
                if ("connected".equals(cachedConnectivityResult.status())) {
                    connectivityStatus = "satisfied";
                } else {
                    connectivityStatus = "active";
                    connectivitySatisfied = false;
                }
            }
            goals.add(new SetupStatusResult.GoalNode(
                    "connectivity:" + connectorId,
                    "Check connectivity",
                    connectivityStatus,
                    "satisfied".equals(connectivityStatus) ? "Connected" : "Verifying service connectivity"));
        }

        if (decl.setupPlaybook() != null) {
            boolean priorSatisfied = missingFields.isEmpty() && connectivitySatisfied && goals.stream().noneMatch(g -> "blocked".equals(g.status()));
            goals.add(new SetupStatusResult.GoalNode(
                    "setup:" + connectorId,
                    "Run setup",
                    status == ConnectorStatus.READY ? "satisfied"
                                                    : priorSatisfied ? "active" : "pending",
                    decl.setupPlaybook()));
        }

        goals.add(new SetupStatusResult.GoalNode(
                "ready:" + connectorId,
                connectorId + " ready",
                status == ConnectorStatus.READY ? "satisfied" : "pending",
                null));

        var overallStatus = status == ConnectorStatus.READY ? "READY"
                                                            : status == ConnectorStatus.ERROR ? "ERROR" : "SETUP_REQUIRED";

        var activeGoalNode = goals.stream()
                                  .filter(g -> !"satisfied".equals(g.status()))
                                  .findFirst().orElse(null);

        SetupStatusResult.ActiveGoalContent activeContent = null;
        if (activeGoalNode != null) {
            if (usePlannerEdges && !activeGoalNode.id().startsWith("credentials:")
                    && !activeGoalNode.id().startsWith("connectivity:")
                    && !activeGoalNode.id().startsWith("setup:")
                    && !activeGoalNode.id().startsWith("ready:")) {
                var capRequires = activeGoalNode.requires().stream()
                        .filter(r -> "capability".equals(r.type()))
                        .toList();
                if (!capRequires.isEmpty() && goalRegistry != null && goalStateEvaluator != null) {
                    var capName = capRequires.getFirst().name();
                    var candidates = goalRegistry.resolutionCandidates(capName, goalStateEvaluator);
                    if (!candidates.isEmpty()) {
                        var goalCandidates = candidates.stream()
                                .map(c -> {
                                    var capReqs = c.goal().requires().stream()
                                            .filter(r -> r instanceof GoalRequirement.Capability)
                                            .map(r -> {
                                                var cap = (GoalRequirement.Capability) r;
                                                return cap.sub() != null ? cap.name() + "/" + cap.sub() : cap.name();
                                            })
                                            .toList();
                                    var providers = capReqs.stream()
                                            .flatMap(req -> registry.all().stream()
                                                    .filter(r -> r.manifest().connector().provides() != null
                                                                 && r.manifest().connector().provides().stream()
                                                                     .anyMatch(p -> capabilityMatches(p, req)))
                                                    .map(r -> new SetupStatusResult.ProviderOption(
                                                            r.manifest().connector().id(),
                                                            r.manifest().connector().description(),
                                                            r.status().name(),
                                                            "/api/connectors/lifecycle/credential-form?connector=" + r.manifest().connector().id() + "&returnTo=" + connectorId)))
                                            .toList();
                                    return new SetupStatusResult.GoalCandidate(
                                            c.goal().name(),
                                            c.goal().description(),
                                            c.available(),
                                            c.unmetRequires(),
                                            achieveType(c.goal()),
                                            providers);
                                })
                                .toList();
                        activeContent = SetupStatusResult.ActiveGoalContent.capabilityWithCandidates(activeGoalNode.id(), goalCandidates);
                    }
                }
                if (activeContent == null) {
                    var goalDef = goalRegistry != null ? goalRegistry.resolve(activeGoalNode.id()).orElse(null) : null;
                    var steps = new java.util.ArrayList<SetupStatusResult.WizardStep>();
                    if (goalDef != null) {
                        for (var achieveStep : goalDef.achieve()) {
                            if (achieveStep instanceof io.casehub.yaml.step.catalog.ResolvedStep.PluginStep ps) {
                                var uiParams = filterUiParams(ps.actionName(), ps.params());
                                steps.add(new SetupStatusResult.WizardStep(ps.actionName(), ps.actionName(), "pending", uiParams));
                            }
                        }
                    } else {
                        steps.addAll(activeGoalNode.achieveSteps().stream()
                                .map(s -> new SetupStatusResult.WizardStep(s, s, "pending"))
                                .toList());
                    }
                    if (!steps.isEmpty()) {
                        var first = steps.getFirst();
                        steps.set(0, new SetupStatusResult.WizardStep(first.id(), first.label(), "active", first.uiParams()));
                    }
                    activeContent = SetupStatusResult.ActiveGoalContent.setup(activeGoalNode.id(), steps);
                }
            } else if (activeGoalNode.id().startsWith("capability:")) {
                var capName = activeGoalNode.id().substring("capability:".length());
                if (goalRegistry != null && goalStateEvaluator != null) {
                    var candidates = goalRegistry.resolutionCandidates(capName, goalStateEvaluator);
                    if (!candidates.isEmpty()) {
                        var goalCandidates = candidates.stream()
                                                       .map(c -> {
                                                           var capReqs = c.goal().requires().stream()
                                                                   .filter(r -> r instanceof GoalRequirement.Capability)
                                                                   .map(r -> {
                                                                       var cap = (GoalRequirement.Capability) r;
                                                                       return cap.sub() != null ? cap.name() + "/" + cap.sub() : cap.name();
                                                                   })
                                                                   .toList();
                                                           var providers = capReqs.stream()
                                                                            .flatMap(req -> registry.all().stream()
                                                                                                    .filter(r -> r.manifest().connector().provides() != null
                                                                                                                 && r.manifest().connector().provides().stream()
                                                                                                                     .anyMatch(p -> capabilityMatches(p, req)))
                                                                                                    .map(r -> new SetupStatusResult.ProviderOption(
                                                                                                            r.manifest().connector().id(),
                                                                                                            r.manifest().connector().description(),
                                                                                                            r.status().name(),
                                                                                                            "/api/connectors/lifecycle/credential-form?connector=" + r.manifest().connector().id() + "&returnTo=" + connectorId)))
                                                                            .toList();
                                                           return new SetupStatusResult.GoalCandidate(
                                                                   c.goal().name(),
                                                                   c.goal().description(),
                                                                   c.available(),
                                                                   c.unmetRequires(),
                                                                   achieveType(c.goal()),
                                                                   providers);
                                                       })
                                                       .toList();
                        activeContent = SetupStatusResult.ActiveGoalContent.capabilityWithCandidates(activeGoalNode.id(), goalCandidates);
                    }
                }
                if (activeContent == null) {
                    var providerOptions = registry.all().stream()
                                                  .filter(r -> r.manifest().connector().provides() != null
                                                               && r.manifest().connector().provides().stream()
                                                                   .anyMatch(p -> p.capability().equals(capName)))
                                                  .map(r -> new SetupStatusResult.ProviderOption(
                                                          r.manifest().connector().id(),
                                                          r.manifest().connector().description(),
                                                          r.status().name(),
                                                          "/api/connectors/lifecycle/credential-form?connector=" + r.manifest().connector().id()))
                                                  .toList();
                    activeContent = SetupStatusResult.ActiveGoalContent.capability(activeGoalNode.id(), providerOptions);
                }
            } else if (activeGoalNode.id().startsWith("credentials:")) {
                var fieldList = fields.stream()
                                      .filter(f -> f.isRequired() || !f.isSensitive())
                                      .map(f -> {
                                          var resolved = credentialFacade != null ? credentialFacade.resolve(credKey, f.name()).orElse(null) : null;
                                          var credSource = credentialFacade != null ? credentialFacade.source(credKey, f.name()) : ProviderCredentialFacade.CredentialSource.NONE;
                                          if (resolved == null && f.defaultValue() != null) {
                                              resolved = f.defaultValue();
                                              credSource = ProviderCredentialFacade.CredentialSource.CONFIG;
                                          }
                                          String sourceLabel = switch (credSource) {
                                              case CREDENTIAL_STORE -> "credential_store";
                                              case CONFIG -> "config";
                                              case ENVIRONMENT -> "environment";
                                              default -> null;
                                          };
                                          boolean readOnly = sourceLabel != null && !"credential_store".equals(sourceLabel);
                                          return new SetupStatusResult.FormField(
                                                  f.name(), f.description(),
                                                  f.isSensitive() ? "password" : "text",
                                                  f.isRequired(), f.help(), f.example(),
                                                  resolved, sourceLabel, readOnly);
                                      })
                                      .toList();
                activeContent = SetupStatusResult.ActiveGoalContent.credentials(activeGoalNode.id(), fieldList);
            } else if (activeGoalNode.id().startsWith("connectivity:")) {
                if (cachedConnectivityResult == null) {
                    var resolvedFields = new java.util.LinkedHashMap<String, String>();
                    for (var f : fields) {
                        credentialFacade.resolve(credKey, f.name())
                                .or(() -> java.util.Optional.ofNullable(f.defaultValue()))
                                .ifPresent(v -> resolvedFields.put(f.name(), v));
                    }
                    var configLookup = (this.credentialFacade instanceof ConfigAwareCredentialFacade caf)
                            ? caf.configLookup() : (java.util.function.Function<String, java.util.Optional<String>>) k -> java.util.Optional.empty();
                    cachedConnectivityResult = ConnectivityChecker.check(decl.health().endpoint(), resolvedFields, configLookup);
                }
                activeContent = SetupStatusResult.ActiveGoalContent.connectivity(
                        activeGoalNode.id(),
                        new SetupStatusResult.ConnectivityResult(
                                cachedConnectivityResult.endpoint(), cachedConnectivityResult.status(),
                                cachedConnectivityResult.message(), cachedConnectivityResult.retryable()));
            } else if (activeGoalNode.id().startsWith("setup:")) {
                var setupSteps = List.of(new SetupStatusResult.WizardStep("playbook", decl.setupPlaybook(), "current"));
                activeContent = SetupStatusResult.ActiveGoalContent.setup(activeGoalNode.id(), setupSteps);
            } else {
                activeContent = SetupStatusResult.ActiveGoalContent.ready(activeGoalNode.id());
            }
        }

        var dependencies = resolveDependencies(connectorId, visited);
        List<SetupStatusResult.SetupEdge> edges;
        if (usePlannerEdges) {
            edges = new java.util.ArrayList<>(plannerGraph.edges());
            var lifecycleGoalIds = goals.stream()
                    .filter(g -> g.id().startsWith("credentials:") || g.id().startsWith("connectivity:")
                                 || g.id().startsWith("setup:") || g.id().startsWith("ready:"))
                    .map(SetupStatusResult.GoalNode::id)
                    .toList();
            for (int i = 0; i < lifecycleGoalIds.size() - 1; i++) {
                edges.add(new SetupStatusResult.SetupEdge(
                        lifecycleGoalIds.get(i), lifecycleGoalIds.get(i + 1), "lifecycle", null));
            }
            if (!lifecycleGoalIds.isEmpty()) {
                var rootGoalNames = goalRegistry.all().stream()
                        .filter(g -> g.name().startsWith(connectorId + "-"))
                        .filter(g -> g.provides().isEmpty())
                        .map(GoalDefinition::name)
                        .toList();
                for (var rootName : rootGoalNames) {
                    edges.add(new SetupStatusResult.SetupEdge(
                            rootName, lifecycleGoalIds.getFirst(), "lifecycle", null));
                }
            }
        } else {
            edges = buildEdges(goals);
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        var editableFields = fields.stream()
                .filter(f -> f.isRequired() || !f.isSensitive())
                .map(f -> {
                    var resolved = credentialFacade != null ? credentialFacade.resolve(credKey, f.name()).orElse(null) : null;
                    if (resolved == null && f.defaultValue() != null) resolved = f.defaultValue();
                    String displayValue = resolved;
                    String sourceLabel = null;
                    List<SetupStatusResult.ProviderOption> fieldProviderOptions = null;
                    if (resolved != null && resolved.startsWith("via:")) {
                        var providerId = resolved.substring(4);
                        sourceLabel = "via:" + providerId;
                        var actualValue = resolveProviderValue(providerId, f.name());
                        if (actualValue != null) displayValue = actualValue;
                        fieldProviderOptions = registry.all().stream()
                                .filter(r -> r.manifest().connector().auth() != null
                                             && r.manifest().connector().auth().family() == null
                                             && r.manifest().connector().auth().fields() != null
                                             && !r.manifest().connector().auth().fields().isEmpty())
                                .map(r -> new SetupStatusResult.ProviderOption(
                                        r.manifest().connector().id(),
                                        r.manifest().connector().description(),
                                        r.status().name(),
                                        null))
                                .toList();
                    }
                    return new SetupStatusResult.FormField(
                            f.name(), f.description(),
                            f.isSensitive() ? "password" : "text",
                            f.isRequired(), f.help(), f.example(),
                            displayValue, sourceLabel, false,
                            fieldProviderOptions);
                })
                .toList();
        vars.put("editableFields", editableFields);
        if (decl.auth() != null && decl.auth().nameField() != null) {
            var instanceInfos = registry.instances(connectorId).stream()
                    .map(i -> new SetupStatusResult.InstanceSummary(i.name(), i.status().name()))
                    .toList();
            vars.put("instances", instanceInfos);
            vars.put("nameField", decl.auth().nameField());
            var nameFieldDecl = fields.stream()
                    .filter(f -> f.name().equals(decl.auth().nameField()))
                    .findFirst().orElse(null);
            vars.put("nameFieldLabel", nameFieldDecl != null ? nameFieldDecl.description() : decl.auth().nameField());
            var addInstanceFields = fields.stream()
                    .map(f -> new SetupStatusResult.FormField(
                            f.name(), f.description(),
                            f.isSensitive() ? "password" : "text",
                            f.isRequired(), f.help(), f.example(),
                            null, null, false))
                    .toList();
            vars.put("addInstanceFields", addInstanceFields);
        }

        return new SetupStatusResult(connectorId, overallStatus, List.copyOf(goals), activeContent, dependencies, List.copyOf(edges), vars);
    }

    private record PlannerGraphResult(
            java.util.List<SetupStatusResult.GoalNode> goalNodes,
            java.util.List<SetupStatusResult.SetupEdge> edges) {}

    private PlannerGraphResult buildGraphFromPlanner(String connectorId) {
        if (goalPlanner == null || goalRegistry == null || goalStateEvaluator == null) {
            return null;
        }
        var rootGoals = goalRegistry.all().stream()
                                    .filter(g -> g.name().startsWith(connectorId + "-"))
                                    .filter(g -> g.provides().isEmpty())
                                    .toList();
        if (rootGoals.isEmpty()) {
            return null;
        }
        try {
            var graphGoals = new java.util.LinkedHashMap<String, SetupStatusResult.GoalNode>();
            var graphEdges = new java.util.ArrayList<SetupStatusResult.SetupEdge>();

            for (var rootGoal : rootGoals) {
                var resolved = goalPlanner.plan(rootGoal.name(), goalRegistry, goalStateEvaluator);
                for (var rg : resolved.goals()) {
                    if (!graphGoals.containsKey(rg.name())) {
                        var def = rg.definition();
                        var requires = def.requires().stream()
                                          .map(req -> switch (req) {
                                              case GoalRequirement.Named n -> new SetupStatusResult.RequirementNode(n.goalName(), "named");
                                              case GoalRequirement.Capability c -> new SetupStatusResult.RequirementNode(
                                                      c.sub() != null ? c.name() + "/" + c.sub() : c.name(),
                                                      "capability");
                                              default -> new SetupStatusResult.RequirementNode(req.toString(), "unknown");
                                          })
                                          .toList();
                        var achieveSteps = def.achieve().stream()
                                              .map(step -> {
                                                  if (step instanceof io.casehub.yaml.step.catalog.ResolvedStep.PluginStep ps) {
                                                      return ps.actionName();
                                                  }
                                                  return step.getClass().getSimpleName();
                                              })
                                              .toList();
                        graphGoals.put(rg.name(), new SetupStatusResult.GoalNode(
                                rg.name(), def.description(),
                                rg.alreadySatisfied() ? "satisfied" : "blocked",
                                def.description(),
                                List.copyOf(def.provides()), requires, achieveSteps));
                    }
                }
                for (var edge : resolved.edges()) {
                    var    req = edge.requirement();
                    String edgeType;
                    String edgeLabel;
                    if (req instanceof GoalRequirement.Named n) {
                        edgeType  = "named";
                        edgeLabel = n.goalName();
                    } else if (req instanceof GoalRequirement.Capability c) {
                        edgeType  = "capability";
                        edgeLabel = c.sub() != null ? c.name() + "/" + c.sub() : c.name();
                    } else {
                        edgeType  = "unknown";
                        edgeLabel = null;
                    }
                    graphEdges.add(new SetupStatusResult.SetupEdge(
                            edge.parent(), edge.child(), edgeType, edgeLabel));
                }
            }
            return new PlannerGraphResult(new java.util.ArrayList<>(graphGoals.values()), graphEdges);
        } catch (GoalPlanningException e) {
            java.util.logging.Logger.getLogger(ConnectorLifecycleOperations.class.getName())
                    .warning("Goal planner failed for " + connectorId + ": " + e.getMessage());
            return null;
        }
    }


    private List<SetupStatusResult.DependencyNode> resolveDependencies(String connectorId, java.util.Set<String> visited) {
        var deps          = new java.util.ArrayList<SetupStatusResult.DependencyNode>();
        var seenProviders = new java.util.LinkedHashSet<String>();

        // Collect unmet capabilities from manifest requires
        var manifest = registry.manifest(connectorId).orElse(null);
        if (manifest != null && manifest.connector().requires() != null) {
            for (var req : manifest.connector().requires()) {
                collectProviders(req.capability(), req.reason(), visited, seenProviders, deps);
            }
        }

        // Collect unmet capabilities from goal graph resolution candidates
        if (goalRegistry != null && goalStateEvaluator != null) {
            var connectorGoals = goalRegistry.all().stream()
                                             .filter(g -> g.name().startsWith(connectorId + "-"))
                                             .filter(g -> g.provides().isEmpty())
                                             .toList();
            for (var goal : connectorGoals) {
                for (var req : goal.requires()) {
                    if (req instanceof GoalRequirement.Capability cap) {
                        String capKey     = cap.sub() != null ? cap.name() + "/" + cap.sub() : cap.name();
                        var    candidates = goalRegistry.resolutionCandidates(capKey, goalStateEvaluator);
                        for (var candidate : candidates) {
                            for (var unmet : candidate.unmetRequires()) {
                                collectProviders(unmet, capKey, visited, seenProviders, deps);
                            }
                        }
                    }
                }
            }
        }

        return deps;
    }

    private static List<SetupStatusResult.SetupEdge> buildEdges(List<SetupStatusResult.GoalNode> goals) {
        if (goals.size() < 2) {return List.of();}
        var edges = new java.util.ArrayList<SetupStatusResult.SetupEdge>();
        for (int i = 0; i < goals.size() - 1; i++) {
            var from   = goals.get(i);
            var to     = goals.get(i + 1);
            edges.add(new SetupStatusResult.SetupEdge(from.id(), to.id(), "lifecycle", null));
        }
        return List.copyOf(edges);
    }

    private void collectProviders(String capability, String reason, java.util.Set<String> visited,
                                  java.util.Set<String> seenProviders, List<SetupStatusResult.DependencyNode> deps) {
        registry.all().stream()
                .filter(r -> r.manifest().connector().provides() != null
                             && r.manifest().connector().provides().stream()
                                 .anyMatch(p -> capabilityMatches(p, capability)))
                .filter(r -> r.status() != ConnectorStatus.READY)
                .forEach(r -> {
                    var providerId = r.manifest().connector().id();
                    if (!visited.contains(providerId) && seenProviders.add(providerId)) {
                        var providerVisited = new java.util.HashSet<>(visited);
                        providerVisited.add(providerId);
                        var providerStatus = connectorSetupStatus(providerId, providerVisited);
                        deps.add(new SetupStatusResult.DependencyNode(
                                providerId, reason, providerStatus.status(),
                                providerStatus.goals(), providerStatus.activeGoal(),
                                providerStatus.dependencies()));
                    }
                });
    }


    public void deleteCredential(String connectorId, String field) {
        var manifest = registry.manifest(connectorId).orElse(null);
        var credKey = manifest != null ? manifest.connector().credentialKey() : connectorId;
        credentialFacade.remove(credKey, field);
        registry.updateStatusByCredentialKey(credKey);
    }

    public void removeInstance(String connectorId, String instanceName) {
        var manifest = registry.manifest(connectorId)
                               .orElseThrow(() -> new IllegalArgumentException("Unknown connector '" + connectorId + "'"));
        var decl    = manifest.connector();
        var fields  = decl.auth() != null && decl.auth().fields() != null ? decl.auth().fields() : List.<FieldDeclaration>of();
        var credKey = decl.credentialKey();
        for (var field : fields) {
            credentialFacade.remove(credKey, field.name(), instanceName);
        }
        registry.removeInstance(connectorId, instanceName);
        registry.updateStatusByCredentialKey(credKey);
    }


    private static String achieveType(io.casehub.desiredstate.goal.GoalDefinition goal) {
        if (goal.achieve().isEmpty()) {return null;}
        var first = goal.achieve().getFirst();
        return first instanceof io.casehub.yaml.step.catalog.ResolvedStep.PluginStep ps ? ps.actionName() : null;
    }

    private java.util.Map<String, Object> filterUiParams(String stepType, java.util.Map<String, Object> params) {
        var allowed = switch (stepType) {
            case "prompt-field" -> java.util.Set.of("name", "label", "placeholder", "required");
            case "credential-input" -> java.util.Set.of("name", "label", "provider");
            case "wait-for-sms" -> java.util.Set.of("timeout", "pattern");
            case "select-number" -> java.util.Set.of("label", "options");
            case "request-intervention" -> java.util.Set.of("reason");
            case "capability-check" -> java.util.Set.of("capability", "operation");
            default -> java.util.Set.<String>of();
        };
        if (allowed.isEmpty()) {return java.util.Map.of();}
        var filtered = new java.util.LinkedHashMap<String, Object>();
        if (params != null) {
            for (var key : allowed) {
                var val = params.get(key);
                if (val != null) {filtered.put(key, val);}
            }
        }
        if ("select-number".equals(stepType) && !filtered.containsKey("options") && mobilePlatformService != null) {
            var numbers = new java.util.ArrayList<String>();
            for (var id : mobilePlatformService.ids()) {
                try {
                    var platform = mobilePlatformService.platform(id);
                    if (platform.supports(io.casehub.connectors.mobile.spi.MobilePlatform.NumberInfo.class)) {
                        platform.numberInfo().listNumbers().forEach(n -> numbers.add(n.number()));
                    }
                } catch (Exception e) {
                    // provider unavailability shouldn't break status queries
                }
            }
            if (!numbers.isEmpty()) {filtered.put("options", java.util.List.copyOf(numbers));}
        }
        if (filtered.isEmpty()) {return java.util.Map.of();}
        return java.util.Map.copyOf(filtered);
    }


    private String resolveProviderValue(String providerId, String fieldName) {
        if (credentialFacade == null) {return null;}
        var providerManifest = registry.manifest(providerId).orElse(null);
        if (providerManifest == null) {return null;}
        var providerCredKey = providerManifest.connector().credentialKey();
        var val = credentialFacade.resolve(providerCredKey, fieldName).orElse(null);
        if (val != null && !val.isBlank()) {return val;}
        var providerFields = providerManifest.connector().auth() != null
                && providerManifest.connector().auth().fields() != null
                ? providerManifest.connector().auth().fields() : List.<FieldDeclaration>of();
        for (var pf : providerFields) {
            if (!pf.isSensitive()) {
                val = credentialFacade.resolve(providerCredKey, pf.name()).orElse(null);
                if (val != null && !val.isBlank()) {return val;}
            }
        }
        return null;
    }

    private static boolean capabilityMatches(io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration provided, String required) {
        if (provided.capability().equals(required)) {return true;}
        if (provided.sub() != null) {
            return provided.sub().stream().anyMatch(s -> (provided.capability() + "/" + s).equals(required));
        }
        return false;
    }


    private ConnectorDiscoverResult.DiscoveredConnector toDiscoveredConnector(RegisteredConnector reg) {
        var decl = reg.manifest().connector();
        var fields = decl.auth() != null && decl.auth().fields() != null ? decl.auth().fields() : List.<FieldDeclaration>of();
        var connectorId = decl.id();

        var required = fields.stream().filter(FieldDeclaration::required).map(FieldDeclaration::name).toList();
        var optional = fields.stream().filter(f -> !f.required()).map(FieldDeclaration::name).toList();
        var missing = fields.stream()
                .filter(FieldDeclaration::required)
                .filter(f -> credentialFacade.resolve(connectorId, f.name()).isEmpty())
                .map(FieldDeclaration::name)
                .toList();

        return new ConnectorDiscoverResult.DiscoveredConnector(
                connectorId, decl.platform(), decl.description(), decl.iconUrl(),
                reg.status(),
                decl.auth() != null ? decl.auth().type() : null,
                required, optional, missing,
                decl.setupPlaybook());
    }

    private ConnectorDetailedStatus toDetailedStatus(
            String connectorId,
            io.casehub.connectors.lifecycle.ConnectorManifest manifest,
            ConnectorStatus status) {
        var decl = manifest.connector();
        var fields = decl.auth() != null && decl.auth().fields() != null ? decl.auth().fields() : List.<FieldDeclaration>of();

        var credentials = new LinkedHashMap<String, ConnectorDetailedStatus.CredentialFieldStatus>();
        for (var field : fields) {
            var configured = credentialFacade.resolve(connectorId, field.name()).isPresent();
            var source = credentialFacade.source(connectorId, field.name()).name();
            credentials.put(field.name(),
                    new ConnectorDetailedStatus.CredentialFieldStatus(
                            configured, source, field.defaultValue()));
        }

        var healthEndpoint = decl.health() != null ? decl.health().endpoint() : null;

        return new ConnectorDetailedStatus(
                connectorId, status, credentials,
                healthEndpoint, decl.setupPlaybook(), "NOT_RUN");
    }

    private ConnectorHealthResult.ConnectorHealthEntry toHealthEntry(RegisteredConnector reg) {
        var decl = reg.manifest().connector();
        var healthEndpoint = decl.health() != null ? decl.health().endpoint() : null;
        return new ConnectorHealthResult.ConnectorHealthEntry(
                decl.id(), reg.status(), healthEndpoint);
    }
}
