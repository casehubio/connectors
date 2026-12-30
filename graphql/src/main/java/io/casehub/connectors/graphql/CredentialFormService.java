package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.SetupStatusResult;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.platform.api.authn.CredentialType;
import io.casehub.platform.api.authn.StaticCredentialRecord;
import io.casehub.platform.api.authn.StaticCredentialStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class CredentialFormService {

    private final StaticCredentialStore credentialStore;
    private final ProviderCredentialFacade credentialFacade;
    private final ConnectorRegistry registry;
    private final Map<String, FormSession> sessions = new ConcurrentHashMap<>();
    private final java.util.function.Consumer<CredentialStored> credentialStoredCallback;


    record FormSession(String connectorId, ConnectorManifest manifest, boolean consumed, String returnTo) {
        FormSession(String connectorId, ConnectorManifest manifest, boolean consumed) {
            this(connectorId, manifest, consumed, null);
        }
    }

    @Inject
    public CredentialFormService(StaticCredentialStore credentialStore,
                                 Instance<ProviderCredentialFacade> credentialFacadeInstance,
                                 Instance<ConnectorRegistry> registryInstance,
                                 jakarta.enterprise.event.Event<CredentialStored> credentialStoredEvent) {
        this.credentialStore = credentialStore;
        this.credentialFacade = credentialFacadeInstance.isResolvable()
                ? credentialFacadeInstance.get() : null;
        this.registry = registryInstance.isResolvable()
                ? registryInstance.get() : null;
        this.credentialStoredCallback = event -> credentialStoredEvent.fireAsync(event);
    }

    CredentialFormService(StaticCredentialStore credentialStore) {
        this.credentialStore = credentialStore;
        this.credentialFacade = null;
        this.registry = null;
        this.credentialStoredCallback = event -> {};
    }

    CredentialFormService(StaticCredentialStore credentialStore,
                          ProviderCredentialFacade credentialFacade,
                          ConnectorRegistry registry) {
        this(credentialStore, credentialFacade, registry, event -> {});
    }

    CredentialFormService(StaticCredentialStore credentialStore,
                          ProviderCredentialFacade credentialFacade,
                          ConnectorRegistry registry,
                          java.util.function.Consumer<CredentialStored> credentialStoredCallback) {
        this.credentialStore = credentialStore;
        this.credentialFacade = credentialFacade;
        this.registry = registry;
        this.credentialStoredCallback = credentialStoredCallback;
    }

    public String createSession(String connectorId, ConnectorManifest manifest) {
        var token = UUID.randomUUID().toString();
        sessions.put(token, new FormSession(connectorId, manifest, false));
        return token;
    }

    public String createSession(String connectorId, ConnectorManifest manifest, String returnTo) {
        var token = UUID.randomUUID().toString();
        sessions.put(token, new FormSession(connectorId, manifest, false, returnTo));
        return token;
    }


    public Optional<FormSession> session(String token) {
        return Optional.ofNullable(sessions.get(token));
    }

    public String generateFormHtml(String token, SetupStatusResult setupStatus) {
        var session = sessions.get(token);
        if (session == null) {return errorPage("Invalid or expired form link.");}
        if (session.consumed()) {return errorPage("This form has already been submitted.");}

        var connectorId = session.connectorId();
        var description = session.manifest().connector().description();
        var activeGoal  = setupStatus.activeGoal();

        var sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">");
        if (session.returnTo() != null && !session.returnTo().isBlank()) {
            sb.append("<title>Configure ").append(esc(connectorId)).append(" — ").append(esc(session.returnTo())).append(" setup</title>");
        } else {
            sb.append("<title>Configure ").append(esc(connectorId)).append("</title>");
        }
        sb.append("<script type=\"module\" src=\"/pages-status-step-list.js\"><");
        sb.append("/script>");
        sb.append("<style>");
        sb.append("*{box-sizing:border-box;margin:0;padding:0}");
        sb.append("body{font-family:system-ui,-apple-system,sans-serif;background:#f5f5f5;padding:2rem}");
        sb.append(".setup-layout{max-width:760px;margin:0 auto;display:flex;gap:1.5rem}");
        sb.append(".goal-sidebar{width:220px;flex-shrink:0;padding-top:.5rem}");
        sb.append(".card{flex:1;background:#fff;border-radius:8px;box-shadow:0 1px 3px rgba(0,0,0,.12);padding:2rem}");
        sb.append("h1{font-size:1.25rem;margin-bottom:.25rem}");
        sb.append(".desc{color:#666;margin-bottom:1rem;font-size:.9rem}");
        sb.append(".instructions{color:#444;font-size:.85rem;margin-bottom:1.5rem;line-height:1.5}");
        sb.append("label{display:block;font-weight:600;margin-bottom:.25rem;font-size:.9rem}");
        sb.append(".help{color:#666;font-size:.8rem;margin-bottom:.25rem}");
        sb.append(".optional{color:#999;font-weight:400}");
        sb.append("input{width:100%;padding:.5rem;border:1px solid #ccc;border-radius:4px;font-size:.9rem;margin-bottom:1rem}");
        sb.append("input:focus{outline:none;border-color:#2563eb;box-shadow:0 0 0 2px rgba(37,99,235,.2)}");
        sb.append("button{width:100%;padding:.6rem;background:#2563eb;color:#fff;border:none;border-radius:4px;font-size:1rem;cursor:pointer}");
        sb.append("button:hover{background:#1d4ed8}");
        sb.append(".provider-list{display:flex;flex-direction:column;gap:.75rem}");
        sb.append(".provider-card{display:flex;align-items:center;gap:1rem;padding:1rem;border:1px solid #e5e7eb;border-radius:8px;text-decoration:none;color:inherit;transition:border-color .15s,box-shadow .15s}");
        sb.append(".provider-card:hover{border-color:#2563eb;box-shadow:0 1px 3px rgba(37,99,235,.15)}");
        sb.append(".provider-info{flex:1;min-width:0}");
        sb.append(".provider-name{font-weight:600;font-size:.95rem}");
        sb.append(".provider-desc{color:#666;font-size:.85rem}");
        sb.append(".provider-status{font-size:.75rem;padding:.2rem .5rem;border-radius:999px;font-weight:500;flex-shrink:0}");
        sb.append(".provider-status--READY{background:#dcfce7;color:#16a34a}");
        sb.append(".provider-status--UNCONFIGURED{background:#fef3c7;color:#d97706}");
        sb.append(".provider-status--ERROR{background:#fee2e2;color:#dc2626}");
        sb.append(".candidate-list{display:flex;flex-direction:column;gap:.75rem}");
        sb.append(".candidate-card{display:flex;flex-direction:column;padding:1rem;border:1px solid #e5e7eb;border-radius:8px;transition:border-color .15s,box-shadow .15s}");
        sb.append(".candidate-card--available:hover{border-color:#2563eb;box-shadow:0 1px 3px rgba(37,99,235,.15)}");
        sb.append(".candidate-card--unavailable{opacity:.6}");
        sb.append(".candidate-info{display:flex;align-items:center;gap:1rem}");
        sb.append(".candidate-name{flex:1;font-weight:600;font-size:.95rem}");
        sb.append(".candidate-desc{color:#666;font-size:.85rem}");
        sb.append(".candidate-unmet{color:#d97706;font-size:.8rem;margin-top:.25rem}");
        sb.append(".candidate-badge{font-size:.75rem;padding:.2rem .5rem;border-radius:999px;font-weight:500;flex-shrink:0}");
        sb.append(".candidate-badge--available{background:#dcfce7;color:#16a34a}");
        sb.append(".candidate-badge--unavailable{background:#fef3c7;color:#d97706}");
        sb.append(".candidate-form{margin-top:.75rem;width:100%}");
        sb.append(".candidate-form label{display:block;font-weight:600;margin-bottom:.25rem;font-size:.85rem}");
        sb.append(".candidate-form input{width:100%;padding:.5rem;border:1px solid #ccc;border-radius:4px;font-size:.9rem;margin-bottom:.5rem}");
        sb.append(".candidate-form button{width:100%;padding:.5rem;background:#16a34a;color:#fff;border:none;border-radius:4px;font-size:.9rem;cursor:pointer}");
        sb.append(".candidate-form button:hover{background:#15803d}");
        sb.append(".candidate-providers{margin-top:.5rem;width:100%}");
        sb.append(".candidate-providers .provider-card{margin-top:.5rem}");
        sb.append(".breadcrumb{max-width:760px;margin:0 auto .75rem;font-size:.85rem}");
        sb.append(".breadcrumb a{color:#2563eb;text-decoration:none}");
        sb.append(".breadcrumb a:hover{text-decoration:underline}");
        sb.append("pages-status-step-list{");
        sb.append("--pages-success-9:#16a34a;--pages-success-6:#74c7a4;");
        sb.append("--pages-danger-9:#dc2626;--pages-danger-6:#fca5a5;");
        sb.append("--pages-neutral-7:#d1d5db;--pages-neutral-4:#e5e7eb;");
        sb.append("--pages-accent-9:#2563eb;--pages-accent-8:#1d4ed8;--pages-accent-6:#60a5fa;");
        sb.append("--pages-accent-3:rgba(37,99,235,.1);");
        sb.append("--pages-neutral-12:#374151;--pages-neutral-3:rgba(0,0,0,.05)}");
        sb.append("</style></head><body>");

        if (session.returnTo() != null && !session.returnTo().isBlank()) {
            sb.append("<nav class=\"breadcrumb\">");
            sb.append("<pages-status-step-list direction=\"horizontal\" id=\"parent-nav\" aria-label=\"Setup context\">");
            sb.append("</pages-status-step-list>");
            sb.append("</nav>");
        }

        sb.append("<div class=\"setup-layout\">");
        sb.append("<nav class=\"goal-sidebar\">");
        sb.append("<pages-status-step-list direction=\"vertical\" id=\"goal-list\" aria-label=\"Setup progress\">");
        sb.append("</pages-status-step-list>");
        sb.append("</nav>");

        sb.append("<div class=\"card\">");
        sb.append("<h1>Configure ").append(esc(connectorId)).append("</h1>");
        sb.append("<p class=\"desc\">").append(esc(description));
        if (session.returnTo() != null && !session.returnTo().isBlank()) {
            sb.append(" — required by ").append(esc(session.returnTo())).append(" setup");
        }
        sb.append("</p>");

        if (activeGoal == null || "ready".equals(activeGoal.type())) {
            sb.append("<p class=\"instructions\">All setup steps are complete. This connector is ready to use.</p>");
        } else if ("credentials".equals(activeGoal.type()) && activeGoal.fields() != null) {
            renderCredentialsForm(sb, token, activeGoal.fields());
        } else if ("capability".equals(activeGoal.type()) && activeGoal.candidates() != null) {
            renderResolutionCandidates(sb, token, activeGoal.candidates(), session.manifest());
        } else if ("capability".equals(activeGoal.type()) && activeGoal.providers() != null) {
            renderCapabilityProviders(sb, activeGoal.providers());
        } else if ("setup".equals(activeGoal.type())) {
            sb.append("<p class=\"instructions\">Setup is ready to run. Use <code>connectorSetup</code> to execute the setup playbook.</p>");
        }

        sb.append("</div></div>");

        sb.append("<script type=\"module\">");
        sb.append("const goals=").append(goalsToJson(setupStatus.goals())).append(";");
        sb.append("const sm={satisfied:'success',active:'accent',pending:'neutral',blocked:'danger'};");
        sb.append("const el=document.getElementById('goal-list');");
        sb.append("el.items=goals.map(g=>({id:g.id,label:g.label,variant:sm[g.status]||'neutral'}));");
        if (activeGoal != null) {
            sb.append("el.selectedId='").append(escJson(activeGoal.id())).append("';");
        }
        if (session.returnTo() != null && !session.returnTo().isBlank()) {
            sb.append("const pn=document.getElementById('parent-nav');");
            sb.append("pn.items=[");
            sb.append("{id:'parent',label:'").append(escJson(session.returnTo())).append(" setup',variant:'neutral'},");
            sb.append("{id:'current',label:'Configure ").append(escJson(connectorId)).append("',variant:'accent'}");
            sb.append("];");
            sb.append("pn.selectedId='current';");
            sb.append("pn.addEventListener('click',e=>{");
            sb.append("const item=e.composedPath().find(n=>n.getAttribute&&n.getAttribute('role')==='listitem');");
            sb.append("if(item){const id=item.dataset.itemId||item.querySelector('[data-item-id]')?.dataset.itemId;");
            sb.append("if(id==='parent')window.location='/api/connectors/lifecycle/credential-form?connector=").append(escJson(session.returnTo())).append("';}");
            sb.append("});");
        }
        sb.append("<");
        sb.append("/script>");

        sb.append("</body></html>");
        return sb.toString();
    }

    private void renderCredentialsForm(StringBuilder sb, String token, List<SetupStatusResult.FormField> fields) {
        var required = fields.stream().filter(SetupStatusResult.FormField::required).map(f -> esc(f.label())).toList();
        var optional = fields.stream().filter(f -> !f.required()).map(f -> esc(f.label())).toList();

        sb.append("<p class=\"instructions\">");
        if (!required.isEmpty() && !optional.isEmpty()) {
            sb.append("Only ");
            for (int i = 0; i < required.size(); i++) {
                if (i > 0) {sb.append(i == required.size() - 1 ? " and " : ", ");}
                sb.append("<strong>").append(required.get(i)).append("</strong>");
            }
            sb.append(required.size() == 1 ? " is" : " are").append(" required. ");
            sb.append(String.join(", ", optional));
            sb.append(optional.size() == 1 ? " is" : " are").append(" optional and can be added later.");
        } else if (!required.isEmpty()) {
            sb.append("Fill in the ").append(required.size() == 1 ? "field" : "fields")
              .append(" below to activate this connector.");
        } else {
            sb.append("All fields are optional. Fill in what you have available.");
        }
        sb.append(" Once saved, credentials are stored securely and never appear in conversations.");
        sb.append("</p>");

        sb.append("<form method=\"POST\" action=\"?token=").append(esc(token)).append("\">");
        for (var field : fields) {
            sb.append("<label>").append(esc(field.label()));
            if (!field.required()) {sb.append(" <span class=\"optional\">(optional)</span>");}
            sb.append("</label>");
            if (field.help() != null) {sb.append("<p class=\"help\">").append(esc(field.help())).append("</p>");}
            sb.append("<input type=\"").append(esc(field.type())).append("\" name=\"").append(esc(field.name())).append("\"");
            if (field.placeholder() != null) {
                sb.append(" placeholder=\"").append(esc(field.placeholder())).append("\"");
            }
            if (field.value() != null) {sb.append(" value=\"").append(esc(field.value())).append("\"");}
            if (field.required()) {sb.append(" required");}
            sb.append(">");
        }
        sb.append("<button type=\"submit\">Save credentials</button>");
        sb.append("</form>");
    }

    private void renderCapabilityProviders(StringBuilder sb, List<SetupStatusResult.ProviderOption> providers) {
        sb.append("<p class=\"instructions\">A provider is needed for this capability. Select one to configure:</p>");
        sb.append("<div class=\"provider-list\">");
        for (var provider : providers) {
            sb.append("<a class=\"provider-card\" href=\"").append(esc(provider.setupUrl())).append("\">");
            sb.append("<div class=\"provider-info\">");
            sb.append("<div class=\"provider-name\">").append(esc(provider.connectorId())).append("</div>");
            sb.append("<div class=\"provider-desc\">").append(esc(provider.label())).append("</div>");
            sb.append("</div>");
            sb.append("<span class=\"provider-status provider-status--").append(esc(provider.status())).append("\">");
            sb.append(esc(provider.status())).append("</span>");
            sb.append("</a>");
        }
        sb.append("</div>");
    }

    private void renderResolutionCandidates(StringBuilder sb, String token,
                                            List<SetupStatusResult.GoalCandidate> candidates,
                                            ConnectorManifest manifest) {
        sb.append("<p class=\"instructions\">Choose how to provide this capability:</p>");
        sb.append("<div class=\"candidate-list\">");
        for (var candidate : candidates) {
            String cardClass = candidate.available()
                               ? "candidate-card candidate-card--available" : "candidate-card candidate-card--unavailable";
            sb.append("<div class=\"").append(cardClass).append("\">");
            sb.append("<div class=\"candidate-info\">");
            sb.append("<div class=\"candidate-name\">").append(esc(candidate.description() != null ? candidate.description() : candidate.goalName())).append("</div>");
            if (candidate.available()) {
                sb.append("<span class=\"candidate-badge candidate-badge--available\">Available</span>");
            } else {
                sb.append("<span class=\"candidate-badge candidate-badge--unavailable\">Unavailable</span>");
            }
            sb.append("</div>");

            if (candidate.available() && ("manual".equals(candidate.achieveType()) || "prompt-field".equals(candidate.achieveType()))) {
                var fields = manifest.connector().auth() != null ? manifest.connector().auth().fields() : List.<ConnectorManifest.FieldDeclaration>of();
                var numberField = fields.stream()
                                        .filter(f -> "number".equals(f.name()))
                                        .findFirst();
                if (numberField.isPresent()) {
                    var f = numberField.get();
                    sb.append("<form method=\"POST\" action=\"?token=").append(esc(token)).append("\" class=\"candidate-form\">");
                    sb.append("<label>").append(esc(f.description())).append("</label>");
                    if (f.help() != null) {sb.append("<p class=\"help\">").append(esc(f.help())).append("</p>");}
                    sb.append("<input type=\"text\" name=\"").append(esc(f.name())).append("\"");
                    if (f.example() != null) {sb.append(" placeholder=\"").append(esc(f.example())).append("\"");}
                    sb.append(" required>");
                    sb.append("<button type=\"submit\">Use this number</button>");
                    sb.append("</form>");
                }
            }

            if (!candidate.available() && candidate.providers() != null && !candidate.providers().isEmpty()) {
                sb.append("<div class=\"candidate-providers\">");
                sb.append("<p class=\"candidate-unmet\">Requires a provider for ").append(esc(String.join(", ", candidate.unmetRequires()))).append(":</p>");
                for (var provider : candidate.providers()) {
                    sb.append("<a class=\"provider-card\" href=\"").append(esc(provider.setupUrl())).append("\">");
                    sb.append("<div class=\"provider-info\">");
                    sb.append("<div class=\"provider-name\">").append(esc(provider.connectorId())).append("</div>");
                    sb.append("<div class=\"provider-desc\">").append(esc(provider.label())).append("</div>");
                    sb.append("</div>");
                    sb.append("<span class=\"provider-status provider-status--").append(esc(provider.status())).append("\">");
                    sb.append(esc(provider.status())).append("</span>");
                    sb.append("</a>");
                }
                sb.append("</div>");
            } else if (!candidate.available() && (candidate.providers() == null || candidate.providers().isEmpty())) {
                sb.append("<div class=\"candidate-unmet\">Requires: ").append(esc(String.join(", ", candidate.unmetRequires()))).append("</div>");
            }

            sb.append("</div>");
        }
        sb.append("</div>");
    }


    private String goalsToJson(List<SetupStatusResult.GoalNode> goals) {
        var sb = new StringBuilder("[");
        for (int i = 0; i < goals.size(); i++) {
            if (i > 0) {sb.append(",");}
            var g = goals.get(i);
            sb.append("{\"id\":\"").append(escJson(g.id())).append("\"");
            sb.append(",\"label\":\"").append(escJson(g.label())).append("\"");
            sb.append(",\"status\":\"").append(escJson(g.status())).append("\"}");
        }
        sb.append("]");
        return sb.toString();
    }


    public boolean submitCredentials(String token, Map<String, String> values) {
        var session = sessions.get(token);
        if (session == null || session.consumed()) {return false;}

        sessions.put(token, new FormSession(session.connectorId(), session.manifest(), true));

        var decl           = session.manifest().connector();
        var credentialKey  = decl.credentialKey();
        var authType       = decl.auth() != null ? decl.auth().type() : "api-key";
        var credentialType = mapCredentialType(authType);
        var now            = Instant.now();

        var nameField    = decl.auth() != null ? decl.auth().nameField() : null;
        var nameValue    = nameField != null ? values.get(nameField) : null;
        var instanceName = nameValue != null && !nameValue.startsWith("via:") ? nameValue : null;

        for (var entry : values.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isBlank()) {continue;}
            credentialStore.store(new StaticCredentialRecord(
                    "system", "default", credentialKey + "." + entry.getKey(),
                    entry.getValue(), credentialType, now, now));
            if (credentialFacade != null) {
                if (instanceName != null) {
                    credentialFacade.store(credentialKey, entry.getKey(), entry.getValue(), instanceName);
                } else {
                    credentialFacade.store(credentialKey, entry.getKey(), entry.getValue());
                }
            }
        }

        credentialStoredCallback.accept(new CredentialStored(credentialKey, instanceName));
        return true;
    }

    public String successPage(String connectorId) {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
             + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
             + "<title>Configured</title>"
             + "<style>*{box-sizing:border-box;margin:0;padding:0}"
             + "body{font-family:system-ui,-apple-system,sans-serif;background:#f5f5f5;padding:2rem}"
             + ".card{max-width:480px;margin:0 auto;background:#fff;border-radius:8px;box-shadow:0 1px 3px rgba(0,0,0,.12);padding:2rem;text-align:center}"
             + "h1{font-size:1.25rem;color:#16a34a;margin-bottom:.5rem}"
             + "p{color:#666;font-size:.9rem}</style></head><body>"
             + "<div class=\"card\"><h1>Credentials saved</h1>"
             + "<p>" + esc(connectorId) + " is now configured. You can close this page.</p>"
             + "</div></body></html>";
    }


    String setupWizardShell(String connectorId) {
        var cid = escJson(connectorId);
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
               + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
               + "<title>Setup " + esc(connectorId) + "</title>"
               + "<script type=\"module\" src=\"/pages-bundle.js?v=" + System.currentTimeMillis() + "\"></script>"
               + "<style>body{font-family:system-ui,-apple-system,sans-serif;background:#f5f5f5;padding:2rem;margin:0}"
               + "pages-setup-wizard{display:block;max-width:680px;margin:0 auto}</style>"
               + "</head><body>"
               + "<pages-setup-wizard connector-id=\"" + esc(connectorId) + "\"></pages-setup-wizard>"
               + "<script>"
               + "var BASE='/api/connectors/lifecycle/credential-form';"
               + "var CID='" + cid + "';"
               + "var wiz=document.querySelector('pages-setup-wizard');"
               + "async function load(){try{var r=await fetch(BASE+'/setup-graph?connector='+encodeURIComponent(CID));"
               + "if(r.ok){wiz.graph=await r.json();wiz.loading=false;wiz.error='';}"
               + "else{wiz.error='Failed to load: '+r.status;wiz.loading=false;}"
               + "}catch(e){wiz.error=e.message;wiz.loading=false;}}"
               + "wiz.loading=true;load();"
               + "async function fetchGraph(id){var r=await fetch(BASE+'/setup-graph?connector='+encodeURIComponent(id));if(r.ok)return r.json();return null;}"
               + "async function reloadRoot(){var g=await fetchGraph(CID);if(g){wiz.graph=g;wiz.loading=false;wiz.error='';}}"
               + "document.addEventListener('pages-event',async function(e){"
               + "var d=e.detail;if(!d)return;"
               + "if(d.topic==='setup.graph-reload'){wiz.loading=true;reloadRoot();}"
               + "if(d.topic==='setup.connector-select'){"
               + "var p=d.payload;var dep=await fetchGraph(p.connectorId);"
               + "if(dep&&wiz.graph){var g=Object.assign({},wiz.graph);"
               + "g.dependencies=(g.dependencies||[]).concat([{connectorId:dep.connectorId,reason:'provider',status:dep.status,goals:dep.goals,activeGoal:dep.activeGoal,dependencies:dep.dependencies}]);"
               + "wiz.graph=g;}}"
               + "if(d.topic==='setup.credential-submit'){"
               + "var p=d.payload;try{await fetch(BASE+'/submit-credentials-for?connector='+encodeURIComponent(p.connectorId),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(p.values)});"
               + "reloadRoot();}catch(e){wiz.error=e.message;}}"
               + "if(d.topic==='setup.credential-clear'){"
               + "var p=d.payload;try{await fetch(BASE+'/clear-credentials?connector='+encodeURIComponent(p.connectorId),{method:'POST'});"
               + "reloadRoot();}catch(e){wiz.error=e.message;}}"
               + "function nf(){return wiz.graph&&wiz.graph.variables&&wiz.graph.variables.nameField||null;}"
               + "if(d.topic==='setup.manual-submit'){"
               + "var p=d.payload;var k=nf();var o={};if(k){o[k]=p.value;}else{o[p.goalName||'value']=p.value;}"
               + "try{await fetch(BASE+'/submit-credentials-for?connector='+encodeURIComponent(p.connectorId),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(o)});"
               + "reloadRoot();}catch(e){wiz.error=e.message;}}"
               + "if(d.topic==='setup.provider-ready'){"
               + "var p=d.payload;var k=nf();var o={provider:p.providerId};if(k){o[k]='via:'+p.providerId;}"
               + "try{await fetch(BASE+'/submit-credentials-for?connector='+encodeURIComponent(p.connectorId),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(o)});"
               + "reloadRoot();}catch(e){wiz.error=e.message;}}"
               + "if(d.topic==='setup.instance-remove'){"
               + "var p=d.payload;try{await fetch(BASE+'/remove-instance?connector='+encodeURIComponent(p.connectorId)+'&instance='+encodeURIComponent(p.instanceName),{method:'POST'});"
               + "reloadRoot();}catch(e){wiz.error=e.message;}}"
               + "});"
               + "</script>"
               + "</body></html>";
    }

    private static String errorPage(String message) {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
             + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
             + "<title>Error</title>"
             + "<style>*{box-sizing:border-box;margin:0;padding:0}"
             + "body{font-family:system-ui,-apple-system,sans-serif;background:#f5f5f5;padding:2rem}"
             + ".card{max-width:480px;margin:0 auto;background:#fff;border-radius:8px;box-shadow:0 1px 3px rgba(0,0,0,.12);padding:2rem;text-align:center}"
             + "h1{font-size:1.25rem;color:#dc2626;margin-bottom:.5rem}"
             + "p{color:#666;font-size:.9rem}</style></head><body>"
             + "<div class=\"card\"><h1>Error</h1>"
             + "<p>" + esc(message) + "</p></div></body></html>";
    }

    private static CredentialType mapCredentialType(String authType) {
        return switch (authType) {
            case "bot-token" -> CredentialType.BOT_TOKEN;
            case "personal-access-token" -> CredentialType.PERSONAL_ACCESS_TOKEN;
            default -> CredentialType.API_KEY;
        };
    }

    static String esc(String s) {
        if (s == null) {return "";}
        var amp  = new String(new char[]{'&', 'a', 'm', 'p', ';'});
        var lt   = new String(new char[]{'&', 'l', 't', ';'});
        var gt   = new String(new char[]{'&', 'g', 't', ';'});
        var quot = new String(new char[]{'&', 'q', 'u', 'o', 't', ';'});
        var apos = new String(new char[]{'&', '#', '3', '9', ';'});
        return s.replace("&", amp).replace("<", lt).replace(">", gt)
                .replace("\"", quot).replace("'", apos);
    }

    static String escJson(String s) {
        if (s == null) {return "";}
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("<", "\\u003c")
                .replace("'", "\\'");
    }

}
