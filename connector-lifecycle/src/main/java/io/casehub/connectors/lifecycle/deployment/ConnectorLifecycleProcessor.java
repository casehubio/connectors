package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifestLoader;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.DependencyResolver;
import io.casehub.connectors.lifecycle.OAuthConfigRegistry;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import jakarta.inject.Singleton;
import org.jboss.jandex.ClassType;
import org.jboss.jandex.DotName;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class ConnectorLifecycleProcessor {

    private static final Logger LOG = Logger.getLogger(ConnectorLifecycleProcessor.class.getName());

    @BuildStep
    ManifestBuildItem discoverManifests() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        return new ManifestBuildItem(manifests);
    }

    @BuildStep
    GoalBuildItem discoverGoals() {
        var parser = new io.casehub.desiredstate.goal.yaml.GoalYamlParser();
        var cl     = Thread.currentThread().getContextClassLoader();
        var goals  = new ArrayList<io.casehub.desiredstate.goal.GoalDefinition>();
        try {
            var urls = cl.getResources("META-INF/desiredstate/goals/");
            while (urls.hasMoreElements()) {
                var url = urls.nextElement();
                if ("jar".equals(url.getProtocol())) {
                    var jarConn = (java.net.JarURLConnection) url.openConnection();
                    var jar     = jarConn.getJarFile();
                    var entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        var entry = entries.nextElement();
                        if (entry.getName().startsWith("META-INF/desiredstate/goals/")
                            && (entry.getName().endsWith(".yaml") || entry.getName().endsWith(".yml"))) {
                            try (var is = cl.getResourceAsStream(entry.getName())) {
                                if (is != null) { goals.add(parser.parse(is).goal()); }
                            }
                        }
                    }
                } else if ("file".equals(url.getProtocol())) {
                    var discovery = new io.casehub.desiredstate.goal.yaml.GoalDiscovery();
                    goals.addAll(discovery.discover(cl));
                    break;
                }
            }
        } catch (java.io.IOException e) {
            throw new RuntimeException("Failed to discover goal definitions", e);
        }
        return new GoalBuildItem(goals);
    }

    @BuildStep
    @io.quarkus.deployment.annotations.Produce(io.quarkus.deployment.builditem.ServiceStartBuildItem.class)
    void validateGoalGraph(ManifestBuildItem manifestItem, GoalBuildItem goalItem) {
        var mode = org.eclipse.microprofile.config.ConfigProvider.getConfig()
                                                                 .getOptionalValue("casehub.goal-graph.validation", String.class)
                                                                 .orElse("warn");
        if ("off".equals(mode)) {return;}

        boolean strict = "strict".equals(mode);
        var     result = GoalGraphValidator.validate(goalItem.getGoals(), manifestItem.getManifests());

        if (strict) {
            for (var warning : result.warnings()) {
                LOG.severe(warning);
            }
        } else {
            for (var warning : result.warnings()) {
                LOG.warning(warning);
            }
        }

        boolean fail = result.hasErrors() || (strict && !result.warnings().isEmpty());
        if (fail) {
            var message = new StringBuilder("Goal graph validation failed:\n");
            for (var error : result.errors()) {
                message.append("  ERROR: ").append(error).append("\n");
            }
            if (strict) {
                for (var warning : result.warnings()) {
                    message.append("  ERROR (strict): ").append(warning).append("\n");
                }
            }
            throw new RuntimeException(message.toString());
        }
    }


    @BuildStep
    SyntheticBeanBuildItem registerDefaultCredentialFacade() {
        return SyntheticBeanBuildItem.configure(ProviderCredentialFacade.class)
                .scope(Singleton.class)
                .defaultBean()
                .addType(ClassType.create(DotName.createSimple(ProviderCredentialFacade.class.getName())))
                .creator(DefaultFacadeCreator.class)
                .done();
    }

    @BuildStep
    List<SyntheticBeanBuildItem> registerSyntheticBeans(
            ManifestBuildItem manifestItem,
            io.quarkus.deployment.builditem.CombinedIndexBuildItem combinedIndex) {
        var index  = combinedIndex.getComputingIndex();
        var result = new ArrayList<SyntheticBeanBuildItem>();
        for (var manifest : manifestItem.getManifests()) {
            var decl = manifest.connector();
            if (decl.produces() == null) {continue;}

            String[] fieldNames    = extractFieldNames(decl);
            String[] fieldDefaults = extractFieldDefaults(decl);

            for (var bean : decl.produces()) {
                if (bean.className() == null) {continue;}
                var configurator = SyntheticBeanBuildItem
                                           .configure(DotName.createSimple(bean.className()))
                                           .scope(Singleton.class)
                                           .setRuntimeInit()
                                           .creator(ConnectorBeanCreator.class)
                                           .param("connectorId", decl.id())
                                           .param("className", bean.className())
                                           .param("fieldNames", fieldNames)
                                           .param("fieldDefaults", fieldDefaults);

                var classInfo = index.getClassByName(DotName.createSimple(bean.className()));
                if (classInfo != null) {
                    for (var iface : classInfo.interfaceNames()) {
                        configurator.addType(ClassType.create(iface));
                    }
                    var superClass = classInfo.superName();
                    if (superClass != null && !DotName.OBJECT_NAME.equals(superClass)) {
                        configurator.addType(ClassType.create(superClass));
                    }
                }

                configurator.addInjectionPoint(ClassType.create(
                        DotName.createSimple(ProviderCredentialFacade.class.getName())));

                if (bean.constructorArgs() != null && !bean.constructorArgs().isEmpty()) {
                    var kinds = new String[bean.constructorArgs().size()];
                    var names = new String[bean.constructorArgs().size()];

                    for (int i = 0; i < bean.constructorArgs().size(); i++) {
                        var arg = bean.constructorArgs().get(i);
                        if (arg.field() != null) {
                            kinds[i] = "field";
                            names[i] = arg.field();
                        } else if (arg.bean() != null) {
                            kinds[i] = "bean";
                            names[i] = arg.bean();
                            configurator.addInjectionPoint(ClassType.create(
                                    DotName.createSimple(arg.bean())));
                        } else {
                            kinds[i] = "value";
                            names[i] = arg.value();
                        }
                    }

                    configurator.param("argKinds", kinds);
                    configurator.param("argNames", names);
                }

                if (bean.qualifier() != null) {
                    configurator.addQualifier().annotation(DotName.createSimple(
                            "jakarta.inject.Named")).addValue("value", bean.qualifier()).done();
                }

                result.add(configurator.done());
            }
        }
        return result;
    }

    @BuildStep
    SyntheticBeanBuildItem registerRegistry(ManifestBuildItem manifestItem) {
        return SyntheticBeanBuildItem.configure(ConnectorRegistry.class)
                .scope(Singleton.class)
                .setRuntimeInit()
                .creator(RegistryBeanCreator.class)
                .addInjectionPoint(ClassType.create(
                        DotName.createSimple(ProviderCredentialFacade.class.getName())))
                .done();
    }

    @BuildStep
    SyntheticBeanBuildItem registerResourceRegistry() {
        return SyntheticBeanBuildItem.configure(io.casehub.connectors.resource.ResourceRegistry.class)
                .scope(Singleton.class)
                .setRuntimeInit()
                .creator(ResourceRegistryBeanCreator.class)
                .done();
    }

    @BuildStep
    SyntheticBeanBuildItem registerResourceRegistrar() {
        return SyntheticBeanBuildItem.configure(io.casehub.connectors.resource.ConnectorResourceRegistrar.class)
                                     .scope(Singleton.class)
                                     .setRuntimeInit()
                                     .creator(ConnectorResourceRegistrarCreator.class)
                                     .addInjectionPoint(ClassType.create(
                                             DotName.createSimple(io.casehub.connectors.resource.ResourceRegistry.class.getName())))
                                     .addInjectionPoint(ClassType.create(
                                             DotName.createSimple(ProviderCredentialFacade.class.getName())))
                                     .done();
    }


    @BuildStep
    SyntheticBeanBuildItem registerDependencyResolver() {
        return SyntheticBeanBuildItem.configure(DependencyResolver.class)
                                     .scope(Singleton.class)
                                     .setRuntimeInit()
                                     .creator(DependencyResolverCreator.class)
                                     .done();
    }

    @BuildStep
    SyntheticBeanBuildItem registerOAuthConfigRegistry() {
        return SyntheticBeanBuildItem.configure(OAuthConfigRegistry.class)
                                     .scope(Singleton.class)
                                     .setRuntimeInit()
                                     .creator(OAuthConfigRegistryCreator.class)
                                     .done();
    }

    @BuildStep
    SyntheticBeanBuildItem registerGoalRegistry(GoalBuildItem goalItem) {
        if (goalItem.getGoals().isEmpty()) {return null;}
        return SyntheticBeanBuildItem.configure(io.casehub.desiredstate.goal.GoalRegistry.class)
                                     .scope(Singleton.class)
                                     .setRuntimeInit()
                                     .creator(GoalRegistryCreator.class)
                                     .done();
    }

    @BuildStep
    SyntheticBeanBuildItem registerGoalBackedPreFlight(GoalBuildItem goalItem) {
        if (goalItem.getGoals().isEmpty()) {return null;}
        return SyntheticBeanBuildItem.configure(io.casehub.connectors.lifecycle.GoalBackedPreFlight.class)
                                     .scope(Singleton.class)
                                     .setRuntimeInit()
                                     .creator(GoalBackedPreFlightCreator.class)
                                     .done();
    }


    private static String[] extractFieldNames(ConnectorManifest.ConnectorDeclaration decl) {
        if (decl.auth() == null || decl.auth().fields() == null) return new String[0];
        return decl.auth().fields().stream()
                .map(ConnectorManifest.FieldDeclaration::name)
                .toArray(String[]::new);
    }

    private static String[] extractFieldDefaults(ConnectorManifest.ConnectorDeclaration decl) {
        if (decl.auth() == null || decl.auth().fields() == null) return new String[0];
        return decl.auth().fields().stream()
                .map(f -> f.defaultValue() != null ? f.defaultValue() : "")
                .toArray(String[]::new);
    }
}
