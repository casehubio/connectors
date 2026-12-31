package io.casehub.connectors.lifecycle;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

public record ConnectorManifest(ConnectorDeclaration connector) {

    public record ConnectorDeclaration(
            String id,
            String platform,
            String description,
            @JsonProperty("icon-url") String iconUrl,
            AuthDeclaration auth,
            List<BeanDeclaration> produces,
            List<RequirementDeclaration> requires,
            List<CapabilityDeclaration> provides,
            List<ResourceDeclaration> resources,
            @JsonProperty("setup-playbook") String setupPlaybook,
            HealthDeclaration health) {

        public String credentialKey() {
            return auth() != null && auth().family() != null
                    ? auth().family() : id();
        }
    }

    public record AuthDeclaration(
            String type,
            String family,
            List<String> flows,
            OAuthDeclaration oauth,
            List<FieldDeclaration> fields,
            @JsonProperty("name-field") String nameField,
            ConsentStrategy consent,
            @JsonProperty("console-url") String consoleUrl,
            @JsonProperty("console-label") String consoleLabel,
            String instructions,
            @JsonProperty("flow-declarations") Map<String, FlowDeclaration> flowDeclarations) {

        public AuthDeclaration(String type, String family, List<String> flows,
                               OAuthDeclaration oauth, List<FieldDeclaration> fields,
                               String nameField) {
            this(type, family, flows, oauth, fields, nameField, null, null, null, null, null);
        }
    }

    public record FieldDeclaration(
            String name,
            Boolean required,
            String description,
            Boolean sensitive,
            @JsonProperty("default") String defaultValue,
            String help,
            String example) {

        public FieldDeclaration {
            if (name == null || name.isBlank()) {throw new IllegalArgumentException("field name required");}
            if (required == null) {required = true;}
            if (sensitive == null) {sensitive = true;}
        }

        public FieldDeclaration(String name, String description) {
            this(name, true, description, true, null, null, null);
        }

        public boolean isRequired()  {return required;}

        public boolean isSensitive() {return sensitive;}
    }

    public record BeanDeclaration(
            @JsonProperty("class") String className,
            String scope,
            String type,
            String qualifier,
            @JsonProperty("constructor-args") List<ConstructorArg> constructorArgs) {}

    public record ConstructorArg(
            String field,
            String bean,
            String value) {

        public ConstructorArg {
            long set = java.util.stream.Stream.of(field, bean, value)
                    .filter(java.util.Objects::nonNull).count();
            if (set != 1)
                throw new IllegalArgumentException("exactly one of field, bean, or value required");
        }
    }

    public record HealthDeclaration(
            String endpoint,
            String type,
            String socket,
            String method,
            String interval) {

        public HealthDeclaration(String endpoint, String interval) {
            this(endpoint, null, null, null, interval);
        }
    }

    public record CapabilityDeclaration(String capability, List<String> sub) {
        public CapabilityDeclaration {
            if (capability == null || capability.isBlank()) {throw new IllegalArgumentException("capability required");}
            if (sub == null) {sub = List.of();}
        }

        public CapabilityDeclaration(String capability) {
            this(capability, List.of());
        }
    }

    public record ResourceDeclaration(String resource, List<String> operations) {
        public ResourceDeclaration {
            if (resource == null || resource.isBlank()) {throw new IllegalArgumentException("resource type required");}
            if (operations == null) {operations = List.of();}
        }
    }

    public record RequirementDeclaration(String capability, String resource, List<String> sub, String reason) {
        public RequirementDeclaration {
            boolean hasCapability = capability != null && !capability.isBlank();
            boolean hasResource = resource != null && !resource.isBlank();
            if (hasCapability == hasResource) {throw new IllegalArgumentException("exactly one of capability or resource required");}
            if (sub == null) {sub = List.of();}
        }
    }

    public enum ConsentStrategy {AGGREGATED, INCREMENTAL}

    public enum GrantType {AUTHORIZATION_CODE, CLIENT_CREDENTIALS}

    public record FlowDeclaration(
            GrantType grant,
            List<String> scopes,
            @JsonProperty("token-url") String tokenUrl,
            @JsonProperty("per-user") Boolean perUser) {

        public boolean isPerUser() {
            return perUser != null && perUser;
        }
    }

    public record OAuthDeclaration(
            @JsonProperty("auth-url") String authUrl,
            @JsonProperty("token-url") String tokenUrl,
            @JsonProperty("redirect-uri") String redirectUri,
            List<String> scopes,
            @JsonProperty("access-type") String accessType,
            String prompt) {}


}
