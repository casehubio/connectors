'use strict';

var API = '/api/fixture/connectors';
var PROVIDER_API = '/api/connectors/providers';
var CRED_FORM_API = '/api/connectors/lifecycle/credential-form';
var connectors = [];
var providers = [];
var expandedFamily = null;
var selectedId = null;
var viewMode = 'integrations';

function iconImg(url) {
    if (!url) return '';
    return '<img class="provider-icon" src="' + esc(url) + '" alt="">';
}

function esc(s) {
    var d = document.createElement('div');
    d.textContent = s;
    return d.innerHTML;
}

function getToken() {
    try { return sessionStorage.getItem('pages-dev-auth-token'); }
    catch (e) { return null; }
}

async function fetchJson(url, opts) {
    var headers = Object.assign({}, (opts && opts.headers) || {});
    var token = getToken();
    if (token) { headers['Authorization'] = 'Bearer ' + token; }
    var mergedOpts = Object.assign({}, opts || {}, { headers: headers });
    var res = await fetch(url, mergedOpts);
    if (res.status === 401) {
        document.dispatchEvent(new CustomEvent('pages-auth-expired'));
        throw new Error('Authentication required');
    }
    if (!res.ok && res.status !== 204) throw new Error(res.status + ' ' + res.statusText);
    if (res.status === 204) return null;
    return res.json();
}

function formatStatus(s) {
    if (s === 'READY') return '✅ Ready';
    if (s === 'UNCONFIGURED') return '⬜ Setup';
    if (s === 'ERROR') return '❌ Error';
    if (s === 'SETTING_UP') return '⏳ Setting up';
    if (s === 'DEGRADED') return '⚠️ Degraded';
    return s;
}

function credentialState(connectorStatus) {
    if (connectorStatus === 'READY') return { label: 'Active', css: 'active' };
    if (connectorStatus === 'UNCONFIGURED') return { label: 'Not connected', css: 'disconnected' };
    if (connectorStatus === 'ERROR') return { label: 'Error', css: 'error' };
    if (connectorStatus === 'SETTING_UP') return { label: 'Connecting', css: 'pending' };
    if (connectorStatus === 'DEGRADED') return { label: 'Degraded', css: 'degraded' };
    return { label: connectorStatus, css: 'pending' };
}

async function loadAll() {
    try {
        var results = await Promise.all([
            fetchJson(PROVIDER_API + '/discover'),
            fetchJson(API)
        ]);
        providers = results[0].providers;
        connectors = results[1];
        if (viewMode === 'integrations') { renderCredentialList(); }
        else { renderProviders(); }
    } catch (e) {
        console.warn('Failed to load dashboard:', e.message);
    }
}

function groupConnectorsByFamily() {
    var familyMap = {};
    providers.forEach(function(p) { familyMap[p.providerId] = { provider: p, connectors: [] }; });
    var standalone = [];
    connectors.forEach(function(c) {
        var matched = false;
        providers.forEach(function(p) {
            if (p.connectors && p.connectors.some(function(mc) { return mc.connectorId === c.id; })) {
                familyMap[p.providerId].connectors.push(c);
                matched = true;
            }
        });
        if (!matched) { standalone.push(c); }
    });
    return { families: familyMap, standalone: standalone };
}

function renderProviders() {
    var container = document.getElementById('families');
    var html = '';

    providers.forEach(function(p) {
        var isExpanded = expandedFamily === p.providerId;
        html += '<div class="family-card' + (isExpanded ? ' expanded' : '') + '">'
            + '<div class="family-header" onclick="toggleFamily(\'' + esc(p.providerId) + '\')">'
            + '<div class="family-title">'
            + iconImg(p.iconUrl)
            + '<h3>' + esc(p.description) + '</h3>'
            + '<span class="family-id">' + esc(p.providerId) + '</span>'
            + '</div>'
            + '<div class="family-meta">'
            + '<span class="config-badge ' + (p.status !== 'UNCONFIGURED' ? 'configured' : 'not-configured') + '">'
            + (p.status !== 'UNCONFIGURED' ? 'Configured' : 'Not configured') + '</span>'
            + '<span class="expand-arrow">' + (isExpanded ? '▼' : '▶') + '</span>'
            + '</div>'
            + '</div>';

        if (isExpanded) {
            html += '<div class="family-body">'
                + '<div class="family-config" id="family-config-' + esc(p.providerId) + '"></div>'
                + '</div>';
        }
        html += '</div>';
    });

    container.innerHTML = html;

    if (expandedFamily) {
        var provider = providers.find(function(p) { return p.providerId === expandedFamily; });
        if (provider) { mountProviderAdmin(expandedFamily, provider); }
    }
}

async function mountProviderAdmin(providerId, provider) {
    var container = document.getElementById('family-config-' + providerId);
    if (!container) return;

    var creds = null;
    try { creds = await fetchJson(PROVIDER_API + '/credentials?providerId=' + encodeURIComponent(providerId)); }
    catch (e) { /* ignore */ }

    var admin = document.createElement('pages-provider-admin');
    admin.providers = [{
        providerId: provider.providerId,
        displayName: provider.description,
        type: 'oauth',
        configured: provider.status !== 'UNCONFIGURED',
        setupInfo: {
            consoleUrl: provider.consoleUrl || null,
            consoleLabel: provider.consoleLabel || null,
            instructions: provider.instructions || null,
            redirectUri: null
        },
        credentials: creds ? Object.keys(creds).reduce(function(acc, key) { acc[key.replace(/-([a-z])/g, function(_, c) { return c.toUpperCase(); })] = creds[key]; return acc; }, {}) : null,
        fields: provider.fields
    }];
    container.appendChild(admin);

    loadProviderResources(providerId, container);
}

async function loadProviderResources(providerId, container) {
    var resourceTypes = [];
    try { resourceTypes = await fetchJson(PROVIDER_API + '/providerResourceTypes?providerId=' + encodeURIComponent(providerId)); }
    catch (e) { return; }
    if (!resourceTypes || resourceTypes.length === 0) return;

    var section = document.createElement('div');
    section.className = 'resource-section';
    section.innerHTML = '<h4 class="resource-section-title">Resources</h4>';

    for (var i = 0; i < resourceTypes.length; i++) {
        var rt = resourceTypes[i];
        var resources = [];
        try { resources = await fetchJson(PROVIDER_API + '/providerResources?providerId=' + encodeURIComponent(providerId) + '&resourceType=' + encodeURIComponent(rt.resourceType)); }
        catch (e) { continue; }

        var hasProvision = rt.operations && rt.operations.indexOf('provision') >= 0;
        var hasRelease = rt.operations && rt.operations.indexOf('release') >= 0;

        var html = '<div class="resource-type-group">'
            + '<div class="resource-type-header">'
            + '<span class="resource-type-name">' + esc(rt.resourceType) + '</span>'
            + '<span class="resource-type-count">' + rt.count + '</span>'
            + (hasProvision ? '<button class="btn-sm btn-primary-outline resource-add-btn" disabled title="Provisioning coming soon">+ Add</button>' : '')
            + '</div>';

        if (resources.length === 0) {
            html += '<p class="data-placeholder">No resources</p>';
        } else {
            html += '<table class="data-table resource-table">'
                + '<thead><tr><th>ID</th><th>Name</th><th>Status</th><th>Details</th>'
                + (hasRelease ? '<th></th>' : '')
                + '</tr></thead><tbody>';
            for (var j = 0; j < resources.length; j++) {
                var r = resources[j];
                var attrs = (r.attributes || []).map(function(a) { return esc(a.key) + ': ' + esc(a.value); }).join(', ');
                html += '<tr>'
                    + '<td class="resource-id">' + esc(r.id) + '</td>'
                    + '<td>' + esc(r.displayName || '\u2014') + '</td>'
                    + '<td><span class="resource-status resource-status-' + esc(r.status || 'unknown') + '">' + esc(r.status || '\u2014') + '</span></td>'
                    + '<td class="resource-attrs">' + (attrs || '\u2014') + '</td>'
                    + (hasRelease ? '<td><button class="btn-sm btn-danger-outline" disabled title="Release coming soon">Remove</button></td>' : '')
                    + '</tr>';
            }
            html += '</tbody></table>';
        }
        html += '</div>';
        section.innerHTML += html;
    }

    container.appendChild(section);
}

function toggleFamily(providerId) {
    expandedFamily = expandedFamily === providerId ? null : providerId;
    renderProviders();
}

async function selectConnector(id) {
    selectedId = id;
    var detail = document.getElementById('detail');
    detail.classList.remove('hidden');
    detail.innerHTML = '<p>Loading...</p>';

    try {
        var results = await Promise.all([
            fetchJson(API + '/' + id + '/setup-status'),
            fetchJson(API + '/' + id + '/data').catch(function() { return null; })
        ]);
        renderDetail(id, results[0], results[1]);
    } catch (e) {
        detail.innerHTML = '<p>Error loading details: ' + esc(e.message) + '</p>';
    }
}

function renderDetail(id, status, data) {
    var connector = connectors.find(function(c) { return c.id === id; });
    var detail = document.getElementById('detail');

    detail.innerHTML = '<h2>'
        + '<span class="back" onclick="closeDetail()">← Back</span>'
        + esc(id)
        + '<span class="status status-' + esc(connector ? connector.status : 'UNCONFIGURED') + '">'
        + formatStatus(connector ? connector.status : 'UNCONFIGURED') + '</span>'
        + '</h2>'
        + '<div class="detail-grid">'
        + '<div class="provider-section"><h3>Credentials</h3><div id="provider-container"></div></div>'
        + '<div class="step-list"><h3>Setup Steps</h3><div id="steps-container"></div></div>'
        + '<div class="data-panel"><h3>Data</h3>' + renderData(data) + '</div>'
        + '</div>';

    mountCredentialUI(id, connector, status);
    mountStepList(status);
}

async function mountCredentialUI(id, connector, status) {
    var container = document.getElementById('provider-container');
    if (!container) return;

    var family = providers.find(function(p) {
        return p.connectors && p.connectors.some(function(mc) { return mc.connectorId === id; });
    });

    var isOAuth = connector && connector.authType === 'oauth2';

    var credEntries = [];

    if (family) {
        var familyInfo = document.createElement('div');
        familyInfo.className = 'family-info-banner';
        familyInfo.innerHTML = '<span class="family-info-label">Family:</span> '
            + esc(family.description)
            + ' <span class="config-badge ' + (family.status !== 'UNCONFIGURED' ? 'configured' : 'not-configured') + '">'
            + (family.status !== 'UNCONFIGURED' ? 'Configured' : 'Not configured') + '</span>';
        container.appendChild(familyInfo);
        if (family.status === 'UNCONFIGURED') {
            container.innerHTML += '<p class="data-placeholder">Configure ' + esc(family.description) + ' credentials in the family card first</p>';
            return;
        }
    } else {
        try { credEntries = await fetchJson(API + '/' + encodeURIComponent(id) + '/credentials'); }
        catch (e) { /* no credentials yet */ }
    }

    if (family) {
        var row = document.createElement('pages-provider-status-row');
        row.providerRow = {
            providerId: id,
            displayName: connector ? connector.description : id,
            config: {
                providerId: id,
                displayName: connector ? connector.description : id,
                type: 'oauth',
                configured: connector && connector.status === 'READY',
                setupInfo: null,
                credentials: null
            },
            credentials: []
        };
        container.appendChild(row);
    } else if (isOAuth || credEntries.length > 0) {
        var row = document.createElement('pages-provider-status-row');
        row.providerRow = {
            providerId: id,
            displayName: connector ? connector.description : id,
            config: {
                providerId: id,
                displayName: connector ? connector.description : id,
                type: isOAuth ? 'oauth' : 'api-key',
                configured: connector && connector.status === 'READY',
                setupInfo: null,
                credentials: null
            },
            credentials: credEntries
        };
        container.appendChild(row);
    } else if (status && status.activeGoal && status.activeGoal.type === 'credentials') {
        var fieldList = status.activeGoal.fields || [];
        if (fieldList.length > 0 && connector && connector.status !== 'READY') {
            renderApiKeyForm(container, id, fieldList);
        } else {
            container.innerHTML = '<p class="data-placeholder">No credentials required</p>';
        }
    } else {
        container.innerHTML = '<p class="data-placeholder">No credential info available</p>';
    }
}

function renderApiKeyForm(container, id, fields) {
    container.innerHTML = fields.map(function(f) {
        var inputType = f.type === 'password' ? 'password' : 'text';
        return '<div class="field-row">'
            + '<label>' + esc(f.label || f.name) + (f.required ? ' *' : '') + '</label>'
            + '<input type="' + inputType + '" id="cred-' + esc(f.name) + '" placeholder="' + esc(f.help || '') + '"'
            + (f.value ? ' value="' + esc(f.value) + '"' : '')
            + (f.readOnly ? ' readonly' : '') + '>'
            + (f.source ? '<span class="source">' + esc(f.source) + '</span>' : '')
            + '</div>';
    }).join('')
        + '<button class="btn btn-primary" onclick="submitApiKey(\'' + esc(id) + '\')">Save</button>';
}

async function submitApiKey(id) {
    var connector = connectors.find(function(c) { return c.id === id; });
    if (!connector) return;
    var status = null;
    try { status = await fetchJson(API + '/' + id + '/setup-status'); }
    catch (e) { return; }
    var fields = status && status.activeGoal && status.activeGoal.fields ? status.activeGoal.fields : [];
    var credFields = {};
    for (var i = 0; i < fields.length; i++) {
        var f = fields[i];
        var input = document.getElementById('cred-' + f.name);
        if (input && input.value.trim() && !f.readOnly) {
            credFields[f.name] = input.value.trim();
        }
    }
    if (Object.keys(credFields).length === 0) return;
    await fetchJson(CRED_FORM_API + '/submit-credentials-for?connector=' + encodeURIComponent(id), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(credFields)
    });
    await loadAll();
    await selectConnector(id);
}

function mountStepList(status) {
    var container = document.getElementById('steps-container');
    if (!status.goals || status.goals.length === 0) {
        container.innerHTML = '<p class="data-placeholder">No setup steps defined</p>';
        return;
    }

    var stepList = document.createElement('pages-status-step-list');
    stepList.direction = 'vertical';
    stepList.selectionMode = 'none';
    stepList.items = status.goals.map(function(g) {
        var variant = g.status === 'achieved' ? 'success'
                    : g.status === 'active' ? 'info'
                    : 'neutral';
        return { id: g.id, label: g.label || g.id, variant: variant };
    });
    container.appendChild(stepList);
}

function renderData(data) {
    if (!data) return '<p class="data-placeholder">No data available</p>';
    if (data.error) return '<p class="data-placeholder">Error: ' + esc(data.error) + '</p>';
    if (data.type === 'placeholder') return '<p class="data-placeholder">' + esc(data.message) + '</p>';
    if (data.type === 'unsupported') return '<p class="data-placeholder">' + esc(data.message) + '</p>';

    if (data.type === 'numbers' && data.items) {
        if (data.items.length === 0) return '<p class="data-placeholder">No numbers found</p>';
        return '<table class="data-table">'
            + '<thead><tr><th>Number</th><th>Capabilities</th></tr></thead>'
            + '<tbody>' + data.items.map(function(n) {
                return '<tr>'
                    + '<td>' + esc(n.number || n.phoneNumber || '—') + '</td>'
                    + '<td>' + esc((n.capabilities || []).join(', ') || '—') + '</td>'
                    + '</tr>';
            }).join('') + '</tbody></table>';
    }

    return '<pre>' + esc(JSON.stringify(data, null, 2)) + '</pre>';
}

function closeDetail() {
    document.getElementById('detail').classList.add('hidden');
    document.querySelectorAll('.connector-row.selected').forEach(function(r) { r.classList.remove('selected'); });
    selectedId = null;
}

function switchView(mode) {
    viewMode = mode;
    document.getElementById('integrations-view').style.display = mode === 'integrations' ? '' : 'none';
    document.getElementById('infrastructure-view').style.display = mode === 'infrastructure' ? '' : 'none';
    document.querySelectorAll('#view-tabs .tab').forEach(function(btn) {
        btn.classList.toggle('active', btn.dataset.view === mode);
    });
    if (mode === 'integrations') { renderCredentialList(); }
    else { renderProviders(); }
}

function buildProviderRows() {
    var grouped = groupConnectorsByFamily();
    var rows = [];

    Object.keys(grouped.families).forEach(function(providerId) {
        var group = grouped.families[providerId];
        var p = group.provider;
        if (p.status === 'UNCONFIGURED') return;
        var children = group.connectors
            .filter(function(c) { return c.platform != null; })
            .map(function(c) {
                var st = c.status === 'READY' ? 'active' : c.status === 'UNCONFIGURED' ? 'disconnected' : c.status === 'ERROR' ? 'error' : 'pending';
                return { config: null, providerId: c.id, displayName: c.description || c.id, platform: c.platform, credentials: [], status: st };
            });
        if (children.length === 0) return;
        rows.push({
            config: { providerId: providerId, displayName: p.description, type: 'oauth', configured: true },
            providerId: providerId, displayName: p.description, iconUrl: p.iconUrl,
            credentials: [{ kind: 'oauth', providerId: providerId, connection: { provider: providerId, status: 'CONNECTED', grantedScopes: [], missingScopes: [], connectedAt: null, name: p.description, isDefault: true, email: null } }],
            children: children, status: 'active'
        });
    });

    grouped.standalone.forEach(function(c) {
        if (c.status === 'UNCONFIGURED') return;
        if (c.platform == null) return;
        rows.push({
            config: { providerId: c.id, displayName: c.description || c.id, type: 'api-key' },
            providerId: c.id, displayName: c.description || c.id, iconUrl: c.iconUrl,
            credentials: [], status: c.status === 'READY' ? 'active' : 'disconnected'
        });
    });

    return rows;
}

function buildAvailableConnectors() {
    var grouped = groupConnectorsByFamily();
    var available = [];
    Object.keys(grouped.families).forEach(function(providerId) {
        var group = grouped.families[providerId];
        var p = group.provider;
        if (p.status !== 'UNCONFIGURED') return;
        var children = group.connectors.map(function(c) {
            return { id: c.id, label: c.description || c.id, platform: c.platform };
        });
        available.push({ id: providerId, label: p.description, iconUrl: p.iconUrl, authType: 'oauth', children: children });
    });
    grouped.standalone.forEach(function(c) {
        if (c.status !== 'UNCONFIGURED') return;
        available.push({ id: c.id, label: c.description || c.id, iconUrl: c.iconUrl, authType: c.authType || 'api-key' });
    });
    return available;
}

function renderCredentialList() {
    var container = document.getElementById('cred-list');
    var mgmt = container.querySelector('pages-credential-management');
    if (!mgmt) {
        mgmt = document.createElement('pages-credential-management');
        container.innerHTML = '';
        container.appendChild(mgmt);
    }
    mgmt.providerRows = buildProviderRows();
    mgmt.availableConnectors = buildAvailableConnectors();
}


var wizardConnectorId = null;

async function showInlineWizard(connectorId) {
    wizardConnectorId = connectorId;
    var panel = document.getElementById('wizard-panel');
    panel.innerHTML = '';
    var closeBtn = document.createElement('button');
    closeBtn.textContent = '←';
    closeBtn.title = 'Back to credentials';
    closeBtn.style.cssText = 'display:flex;align-items:center;justify-content:center;width:25px;height:25px;background:none;border:1px solid var(--pages-neutral-5,#e5e7eb);border-radius:50%;cursor:pointer;font-size:13px;color:var(--pages-neutral-9,#6b7280);margin:0 0 12px 0;transition:all 0.15s';
    closeBtn.onmouseenter = function() { this.style.background = 'var(--pages-neutral-3,#f3f4f6)'; this.style.borderColor = 'var(--pages-neutral-7,#d1d5db)'; };
    closeBtn.onmouseleave = function() { this.style.background = 'none'; this.style.borderColor = 'var(--pages-neutral-5,#e5e7eb)'; };
    closeBtn.onclick = function() { hideInlineWizard(); loadAll(); };
    panel.appendChild(closeBtn);
    var wiz = document.createElement('pages-setup-wizard');
    wiz.connectorId = connectorId;
    wiz.loading = true;
    panel.appendChild(wiz);
    panel.style.display = '';
    document.getElementById('cred-list').style.flex = '0 0 220px';
    var mgmt = document.querySelector('pages-credential-management');
    if (mgmt && mgmt.shadowRoot) {
        var style = document.createElement('style');
        style.id = 'wizard-hide-actions';
        style.textContent = '.cred-actions, .toolbar-left .select-all, .bulk-actions { display: none !important; } .cred-name { font-size: 0.8rem; }';
        mgmt.shadowRoot.appendChild(style);
    }
    try {
        var graph = await fetchJson(CRED_FORM_API + '/setup-graph?connector=' + encodeURIComponent(connectorId));
        if (graph) { wiz.graph = graph; wiz.loading = false; renderEditableFields(panel, connectorId, graph); }
        else { wiz.error = 'Failed to load graph'; wiz.loading = false; }
    } catch (e) { wiz.error = e.message; wiz.loading = false; }
}

function renderEditableFields(panel, connectorId, graph) {
    var existing = panel.querySelector('.editable-fields-panel');
    if (existing) existing.remove();
    var editableFields = graph.variables && graph.variables.editableFields;
    if (!editableFields) return;
    var viaFields = editableFields.filter(function(f) { return f.source && f.source.startsWith('via:'); });
    if (viaFields.length === 0) return;

    var section = document.createElement('div');
    section.className = 'editable-fields-panel';
    section.style.cssText = 'margin-top:16px;padding:12px 16px;background:var(--pages-neutral-2,#f9fafb);border:1px solid var(--pages-neutral-4,#e5e7eb);border-radius:8px';
    section.innerHTML = '<div style="font-size:0.75rem;font-weight:600;color:var(--pages-neutral-9,#6b7280);text-transform:uppercase;letter-spacing:0.05em;margin-bottom:8px">Configuration</div>';

    viaFields.forEach(function(f) {
        var providerId = f.source.substring(4);
        var row = document.createElement('div');
        row.style.cssText = 'display:flex;align-items:center;justify-content:space-between;padding:6px 0;border-bottom:1px solid var(--pages-neutral-3,#f3f4f6)';
        row.innerHTML = '<div style="flex:1"><div style="font-size:0.8rem;font-weight:500">' + esc(f.label || f.name) + '</div>'
            + '<div style="font-size:0.75rem;color:var(--pages-neutral-8,#9ca3af)">' + esc(f.value || '—') + ' <span style="opacity:0.6">via ' + esc(providerId) + '</span></div></div>';
        var changeBtn = document.createElement('button');
        changeBtn.textContent = 'Change';
        changeBtn.className = 'btn-sm btn-primary-outline';
        changeBtn.style.cssText = 'margin-left:8px;cursor:pointer;font-size:0.75rem;padding:2px 10px';
        changeBtn.onclick = async function() {
            try { await fetchJson(CRED_FORM_API + '/delete-credential?connector=' + encodeURIComponent(connectorId) + '&field=' + encodeURIComponent(f.name), { method: 'POST' }); } catch (e) { /* ignore */ }
            reloadInlineWizard();
            await loadAll();
        };
        row.appendChild(changeBtn);
        section.appendChild(row);
    });

    panel.appendChild(section);
}

function hideInlineWizard() {
    wizardConnectorId = null;
    var panel = document.getElementById('wizard-panel');
    panel.style.display = 'none';
    panel.innerHTML = '';
    document.getElementById('cred-list').style.flex = '1';
    var mgmt = document.querySelector('pages-credential-management');
    if (mgmt && mgmt.shadowRoot) {
        var s = mgmt.shadowRoot.getElementById('wizard-hide-actions');
        if (s) s.remove();
    }
}

function getInlineWizard() {
    return document.getElementById('wizard-panel').querySelector('pages-setup-wizard');
}

async function reloadInlineWizard() {
    if (!wizardConnectorId) return;
    var wiz = getInlineWizard();
    if (!wiz) return;
    try {
        var graph = await fetchJson(CRED_FORM_API + '/setup-graph?connector=' + encodeURIComponent(wizardConnectorId));
        if (graph) { wiz.graph = graph; wiz.loading = false; wiz.error = ''; renderEditableFields(document.getElementById('wizard-panel'), wizardConnectorId, graph); }
    } catch (e) { wiz.error = e.message; wiz.loading = false; }
}

document.addEventListener('pages-event', async function(e) {
    var detail = e.detail;
    if (!detail) return;

    if (detail.topic === 'connection.configure') {
        var payload = detail.payload;
        var providerId = payload.provider;
        if (!providerId) return;
        var fields = payload.fields || {};
        if (!payload.fields) {
            if (payload.clientId) { fields['client-id'] = payload.clientId; }
            if (payload.clientSecret) { fields['client-secret'] = payload.clientSecret; }
        }
        await fetchJson(PROVIDER_API + '/configure?providerId=' + encodeURIComponent(providerId), {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(fields)
        });
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'connection.connect') {
        var connectorId = detail.payload.providerId || selectedId;
        if (!connectorId) return;
        showInlineWizard(connectorId);
    }

    if (detail.topic === 'connection.disconnect') {
        var connectorId = detail.payload.providerId || selectedId;
        if (!connectorId) return;
        await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(connectorId), { method: 'POST' });
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.delete') {
        var payload = detail.payload;
        var connectorId = payload.providerId || selectedId;
        if (!connectorId) return;
        if (payload.credentialId) {
            await fetchJson(CRED_FORM_API + '/delete-credential?connector=' + encodeURIComponent(connectorId) + '&field=' + encodeURIComponent(payload.credentialId), { method: 'POST' });
        } else {
            await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(connectorId), { method: 'POST' });
        }
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.revoke') {
        var payload = detail.payload;
        var connectorId = payload.providerId || selectedId;
        if (!connectorId) return;
        if (payload.credentialId) {
            await fetchJson(CRED_FORM_API + '/delete-credential?connector=' + encodeURIComponent(connectorId) + '&field=' + encodeURIComponent(payload.credentialId), { method: 'POST' });
        }
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.rotate') {
        var payload = detail.payload;
        var connectorId = payload.providerId || selectedId;
        if (!connectorId) return;
        if (payload.credentialId) {
            await fetchJson(CRED_FORM_API + '/delete-credential?connector=' + encodeURIComponent(connectorId) + '&field=' + encodeURIComponent(payload.credentialId), { method: 'POST' });
        }
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'oauth.complete') {
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'oauth.error') {
        console.warn('OAuth error:', detail.payload);
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.disable') {
        var payload = detail.payload;
        var connectorId = payload.providerId;
        if (!connectorId) return;
        await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(connectorId), { method: 'POST' });
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.enable') {
        var payload = detail.payload;
        var connectorId = payload.providerId;
        if (!connectorId) return;
        showInlineWizard(connectorId);
    }

    if (detail.topic === 'connector.select') {
        var connectorId = detail.payload.connectorId;
        if (!connectorId) return;
        showInlineWizard(connectorId);
    }

    if (detail.topic === 'setup.graph-reload') {
        reloadInlineWizard();
    }

    if (detail.topic === 'setup.credential-submit') {
        var p = detail.payload;
        try { await fetchJson(CRED_FORM_API + '/submit-credentials-for?connector=' + encodeURIComponent(p.connectorId), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(p.values) }); } catch (e) { /* ignore */ }
        reloadInlineWizard();
        await loadAll();
    }

    if (detail.topic === 'setup.credential-clear') {
        var p = detail.payload;
        try { await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(p.connectorId), { method: 'POST' }); } catch (e) { /* ignore */ }
        reloadInlineWizard();
        await loadAll();
    }

    if (detail.topic === 'setup.manual-submit') {
        var p = detail.payload;
        var wiz = getInlineWizard();
        var nf = wiz && wiz.graph && wiz.graph.variables && wiz.graph.variables.nameField || null;
        var o = {};
        if (nf) { o[nf] = p.value; } else { o[p.goalName || 'value'] = p.value; }
        try { await fetchJson(CRED_FORM_API + '/submit-credentials-for?connector=' + encodeURIComponent(p.connectorId), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(o) }); } catch (e) { /* ignore */ }
        reloadInlineWizard();
        await loadAll();
    }

    if (detail.topic === 'setup.provider-ready') {
        var p = detail.payload;
        var wiz = getInlineWizard();
        var nf = wiz && wiz.graph && wiz.graph.variables && wiz.graph.variables.nameField || null;
        var o = { provider: p.providerId };
        if (nf) { o[nf] = 'via:' + p.providerId; }
        try { await fetchJson(CRED_FORM_API + '/submit-credentials-for?connector=' + encodeURIComponent(p.connectorId), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(o) }); } catch (e) { /* ignore */ }
        reloadInlineWizard();
        await loadAll();
    }

    if (detail.topic === 'setup.instance-remove') {
        var p = detail.payload;
        try { await fetchJson(CRED_FORM_API + '/remove-instance?connector=' + encodeURIComponent(p.connectorId) + '&instance=' + encodeURIComponent(p.instanceName), { method: 'POST' }); } catch (e) { /* ignore */ }
        reloadInlineWizard();
        await loadAll();
    }

    if (detail.topic === 'setup.connector-select') {
        var p = detail.payload;
        var wiz = getInlineWizard();
        if (wiz && wiz.graph) {
            try {
                var dep = await fetchJson(CRED_FORM_API + '/setup-graph?connector=' + encodeURIComponent(p.connectorId));
                if (dep) {
                    var g = Object.assign({}, wiz.graph);
                    g.dependencies = (g.dependencies || []).concat([{ connectorId: dep.connectorId, reason: 'provider', status: dep.status, goals: dep.goals, activeGoal: dep.activeGoal, dependencies: dep.dependencies }]);
                    wiz.graph = g;
                }
            } catch (e) { /* ignore */ }
        }
    }

    if (detail.topic === 'credential.paste-request') {
        var payload = detail.payload;
        var connectorId = selectedId || (payload.providerId || null);
        if (!connectorId || !payload.secret) return;
        var fieldName = payload.name || payload.credentialType || 'api-key';
        var credFields = {};
        credFields[fieldName] = payload.secret;
        await fetchJson(CRED_FORM_API + '/submit-credentials-for?connector=' + encodeURIComponent(connectorId), {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(credFields)
        });
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }
});

function isConfigFormOpen() {
    var admins = document.querySelectorAll('pages-provider-admin');
    for (var i = 0; i < admins.length; i++) {
        var shadow = admins[i].shadowRoot;
        if (shadow && shadow.querySelector('.config-form')) return true;
    }
    return false;
}

setInterval(async function() {
    if (getToken() && !isConfigFormOpen()) { await loadAll(); }
}, 5000);

document.addEventListener('pages-auth-success', function() { loadAll(); });
if (getToken()) { loadAll(); }
