'use strict';

var API = '/api/fixture/connectors';
var PROVIDER_API = '/api/connectors/providers';
var CRED_FORM_API = '/api/connectors/lifecycle/credential-form';
var connectors = [];
var providers = [];
var expandedFamily = null;
var selectedId = null;
var viewMode = 'credentials';
var addingCredType = null;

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
        if (viewMode === 'credentials') { renderCredentialList(); }
        else { renderFamilies(); }
    } catch (e) {
        console.warn('Failed to load dashboard:', e.message);
    }
}

function groupConnectorsByFamily() {
    var familyMap = {};
    providers.forEach(function(p) { familyMap[p.familyId] = { provider: p, connectors: [] }; });
    var standalone = [];
    connectors.forEach(function(c) {
        var matched = false;
        providers.forEach(function(p) {
            if (p.connectors && p.connectors.some(function(mc) { return mc.connectorId === c.id; })) {
                familyMap[p.familyId].connectors.push(c);
                matched = true;
            }
        });
        if (!matched) { standalone.push(c); }
    });
    return { families: familyMap, standalone: standalone };
}

function renderFamilies() {
    var grouped = groupConnectorsByFamily();
    var container = document.getElementById('families');
    var html = '';

    Object.keys(grouped.families).forEach(function(familyId) {
        var group = grouped.families[familyId];
        var p = group.provider;
        var memberConnectors = group.connectors;
        var readyCount = memberConnectors.filter(function(c) { return c.status === 'READY'; }).length;
        var totalCount = memberConnectors.length;
        var isExpanded = expandedFamily === familyId;

        html += '<div class="family-card' + (isExpanded ? ' expanded' : '') + '">'
            + '<div class="family-header" onclick="toggleFamily(\'' + esc(familyId) + '\')">'
            + '<div class="family-title">'
            + '<h3>' + esc(p.description) + '</h3>'
            + '<span class="family-id">' + esc(familyId) + '</span>'
            + '</div>'
            + '<div class="family-meta">'
            + '<span class="config-badge ' + (p.status !== 'UNCONFIGURED' ? 'configured' : 'not-configured') + '">'
            + (p.status !== 'UNCONFIGURED' ? 'Configured' : 'Not configured') + '</span>'
            + (totalCount > 0 ? '<span class="connector-count">' + readyCount + '/' + totalCount + ' ready</span>' : '')
            + '<span class="expand-arrow">' + (isExpanded ? '▼' : '▶') + '</span>'
            + '</div>'
            + '</div>';

        if (isExpanded) {
            html += '<div class="family-body">'
                + '<div class="family-config" id="family-config-' + esc(familyId) + '"></div>'
                + '<div class="family-connectors">';
            if (memberConnectors.length > 0) {
                html += '<h4>Connectors</h4>';
                memberConnectors.forEach(function(c) {
                    var sel = selectedId === c.id ? ' selected' : '';
                    html += '<div class="connector-row' + sel + '" onclick="selectConnector(\'' + esc(c.id) + '\')">'
                        + '<span class="connector-name">' + esc(c.id) + '</span>'
                        + '<span class="connector-platform">' + esc(c.platform) + '</span>'
                        + '<span class="status status-' + esc(c.status) + '">' + formatStatus(c.status) + '</span>'
                        + '</div>';
                });
            }
            html += '</div></div>';
        }
        html += '</div>';
    });

    if (grouped.standalone.length > 0) {
        grouped.standalone.forEach(function(c) {
            var isExpanded = expandedFamily === c.id;
            html += '<div class="family-card' + (isExpanded ? ' expanded' : '') + '">'
                + '<div class="family-header" onclick="toggleFamily(\'' + esc(c.id) + '\')">'
                + '<div class="family-title">'
                + '<h3>' + esc(c.description || c.id) + '</h3>'
                + '<span class="family-id">' + esc(c.id) + '</span>'
                + '</div>'
                + '<div class="family-meta">'
                + '<span class="config-badge ' + (c.status === 'READY' ? 'configured' : 'not-configured') + '">'
                + (c.status === 'READY' ? 'Configured' : 'Not configured') + '</span>'
                + '<span class="status status-' + esc(c.status) + '">' + formatStatus(c.status) + '</span>'
                + '<span class="expand-arrow">' + (isExpanded ? '▼' : '▶') + '</span>'
                + '</div>'
                + '</div>';
            if (isExpanded) {
                var sel = selectedId === c.id ? ' selected' : '';
                html += '<div class="family-body">'
                    + '<div class="connector-row' + sel + '" onclick="selectConnector(\'' + esc(c.id) + '\')">'
                    + '<span class="connector-name">' + esc(c.id) + '</span>'
                    + '<span class="connector-platform">' + esc(c.platform) + '</span>'
                    + '<span class="status status-' + esc(c.status) + '">' + formatStatus(c.status) + '</span>'
                    + '</div>'
                    + '</div>';
            }
            html += '</div>';
        });
    }

    container.innerHTML = html;

    if (expandedFamily && grouped.families[expandedFamily]) {
        mountProviderAdmin(expandedFamily, grouped.families[expandedFamily].provider);
    }
}

async function mountProviderAdmin(familyId, provider) {
    var container = document.getElementById('family-config-' + familyId);
    if (!container) return;

    var creds = null;
    try { creds = await fetchJson(PROVIDER_API + '/credentials?familyId=' + encodeURIComponent(familyId)); }
    catch (e) { /* ignore */ }

    var admin = document.createElement('pages-provider-admin');
    admin.providers = [{
        providerId: provider.familyId,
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
}

function toggleFamily(familyId) {
    expandedFamily = expandedFamily === familyId ? null : familyId;
    renderFamilies();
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
    addingCredType = null;
    document.getElementById('credentials-view').style.display = mode === 'credentials' ? '' : 'none';
    document.getElementById('admin-view').style.display = mode === 'admin' ? '' : 'none';
    document.querySelectorAll('#view-tabs .tab').forEach(function(btn) {
        btn.classList.toggle('active', btn.dataset.view === mode);
    });
    if (mode === 'credentials') { renderCredentialList(); }
    else { renderFamilies(); }
}

function renderCredentialList() {
    var toolbar = document.getElementById('cred-toolbar');
    toolbar.innerHTML = '<div class="cred-toolbar-left">'
        + '<label class="select-all-label"><input type="checkbox" id="select-all" onchange="toggleSelectAll(this.checked)"> All</label>'
        + '<span class="add-cred-anchor" id="add-oauth-anchor"><button class="btn btn-primary btn-sm" onclick="addCredential(\'oauth\')">+ OAuth</button></span>'
        + '<span class="add-cred-anchor" id="add-token-anchor"><button class="btn btn-primary btn-sm" onclick="addCredential(\'token\')">+ Token</button></span>'
        + '</div>'
        + '<div class="bulk-actions" id="bulk-actions" style="display:none">'
        + '<span class="bulk-count" id="bulk-count"></span>'
        + '<button class="btn-sm btn-outline" onclick="bulkAction(\'disable\')">Disable</button>'
        + '<button class="btn-sm btn-outline" onclick="bulkAction(\'revoke\')">Revoke</button>'
        + '<button class="btn-sm btn-danger-outline" onclick="bulkAction(\'delete\')">Delete</button>'
        + '</div>';

    var container = document.getElementById('cred-list');
    var grouped = groupConnectorsByFamily();
    var html = '';

    Object.keys(grouped.families).forEach(function(familyId) {
        var group = grouped.families[familyId];
        var p = group.provider;
        if (p.status === 'UNCONFIGURED') return;
        var familyState = credentialState('READY');
        html += '<div class="cred-family-group">'
            + '<div class="cred-row" data-id="' + esc(familyId) + '" data-kind="family">'
            + '<input type="checkbox" class="cred-select" onchange="updateBulkActions()">'
            + '<div class="cred-row-main">'
            + iconImg(p.iconUrl)
            + '<span class="cred-name">' + esc(p.description) + '</span>'
            + '<span class="cred-type-badge oauth">OAuth</span>'
            + '<span class="cred-state ' + familyState.css + '">' + esc(familyState.label) + '</span>'
            + '</div>'
            + '<div class="cred-actions">'
            + '<button class="btn-sm btn-outline" onclick="disableProviderCredential(\'' + esc(familyId) + '\')">Disable</button>'
            + '<button class="btn-sm btn-outline" onclick="revokeProviderCredential(\'' + esc(familyId) + '\')">Revoke</button>'
            + '<button class="btn-sm btn-danger-outline" onclick="deleteProviderCredential(\'' + esc(familyId) + '\')">Delete</button>'
            + '</div></div>';
        group.connectors.forEach(function(c) {
            var cs = credentialState(c.status);
            var isReady = c.status === 'READY';
            html += '<div class="cred-child-row" data-id="' + esc(c.id) + '" data-kind="connector">'
                + '<input type="checkbox" class="cred-select" onchange="updateBulkActions()">'
                + '<div class="cred-row-main">'
                + '<span class="cred-child-name">' + esc(c.id) + '</span>'
                + '<span class="connector-platform">' + esc(c.platform) + '</span>'
                + '<span class="cred-state ' + cs.css + '">' + esc(cs.label) + '</span>'
                + '</div>'
                + '<div class="cred-actions">';
            if (isReady) {
                html += '<button class="btn-sm btn-outline" onclick="disableConnector(\'' + esc(c.id) + '\')">Disable</button>';
            } else {
                html += '<button class="btn-sm btn-outline" onclick="enableConnector(\'' + esc(c.id) + '\')">Enable</button>';
            }
            html += '</div></div>';
        });
        html += '</div>';
    });

    grouped.standalone.forEach(function(c) {
        if (c.status === 'UNCONFIGURED') return;
        var cs = credentialState(c.status);
        html += '<div class="cred-row" data-id="' + esc(c.id) + '" data-kind="standalone">'
            + '<input type="checkbox" class="cred-select" onchange="updateBulkActions()">'
            + '<div class="cred-row-main">'
            + iconImg(c.iconUrl)
            + '<span class="cred-name">' + esc(c.description || c.id) + '</span>'
            + '<span class="cred-type-badge token">Token</span>'
            + '<span class="cred-state ' + cs.css + '">' + esc(cs.label) + '</span>'
            + '</div>'
            + '<div class="cred-actions">'
            + '<button class="btn-sm btn-outline" onclick="disableConnector(\'' + esc(c.id) + '\')">Disable</button>'
            + '<button class="btn-sm btn-outline" onclick="revokeStandaloneCredential(\'' + esc(c.id) + '\')">Revoke</button>'
            + '<button class="btn-sm btn-danger-outline" onclick="deleteStandaloneCredential(\'' + esc(c.id) + '\')">Delete</button>'
            + '</div>'
            + '</div>';
    });

    var hasCredRows = html.indexOf('cred-row') !== -1;
    if (!hasCredRows && !addingCredType) {
        html += '<p class="data-placeholder">No credentials configured</p>';
    }

    container.innerHTML = html;
}

function addCredential(type) {
    var existing = document.getElementById('provider-dropdown');
    if (existing) { existing.remove(); addingCredType = null; return; }
    addingCredType = type;
    var anchor = document.getElementById(type === 'oauth' ? 'add-oauth-anchor' : 'add-token-anchor');
    var grouped = groupConnectorsByFamily();
    var items = [];
    if (type === 'oauth') {
        Object.keys(grouped.families).forEach(function(familyId) {
            var p = grouped.families[familyId].provider;
            if (p.status === 'UNCONFIGURED') return;
            var firstConnector = grouped.families[familyId].connectors[0];
            if (!firstConnector) return;
            items.push({ id: firstConnector.id, label: p.description, familyId: familyId, iconUrl: p.iconUrl, action: 'oauth' });
        });
    } else {
        grouped.standalone.forEach(function(c) {
            items.push({ id: c.id, label: c.description || c.id, familyId: c.id, iconUrl: c.iconUrl, action: 'token' });
        });
    }
    var dropdown = document.createElement('div');
    dropdown.id = 'provider-dropdown';
    dropdown.className = 'provider-dropdown';
    var filterHtml = '<input type="text" class="provider-filter" placeholder="Filter..." oninput="filterProviderList(this.value)">';
    var listHtml = '<div class="provider-dropdown-list">';
    if (items.length === 0) {
        listHtml += '<div class="provider-dropdown-empty">' + (type === 'oauth' ? 'No OAuth providers configured' : 'No token connectors available') + '</div>';
    } else {
        items.forEach(function(item) {
            var onclick = item.action === 'oauth'
                ? 'startOAuthFlow(\'' + esc(item.id) + '\')'
                : 'startTokenFlow(\'' + esc(item.id) + '\')';
            listHtml += '<button class="provider-dropdown-item" data-label="' + esc(item.label.toLowerCase()) + '" onclick="' + onclick + '">' + iconImg(item.iconUrl) + esc(item.label) + '</button>';
        });
    }
    listHtml += '</div>';
    dropdown.innerHTML = filterHtml + listHtml;
    anchor.appendChild(dropdown);
    dropdown.querySelector('.provider-filter').focus();
    document.addEventListener('click', closeDropdownOutside, true);
}

function filterProviderList(query) {
    var q = query.toLowerCase();
    document.querySelectorAll('.provider-dropdown-item').forEach(function(btn) {
        btn.style.display = btn.dataset.label.indexOf(q) !== -1 ? '' : 'none';
    });
}

function closeDropdownOutside(e) {
    var dropdown = document.getElementById('provider-dropdown');
    if (!dropdown) return;
    if (!dropdown.contains(e.target) && !e.target.closest('.add-cred-anchor button')) {
        dropdown.remove();
        addingCredType = null;
        document.removeEventListener('click', closeDropdownOutside, true);
    }
}

function closeProviderDropdown() {
    var dropdown = document.getElementById('provider-dropdown');
    if (dropdown) { dropdown.remove(); }
    addingCredType = null;
    document.removeEventListener('click', closeDropdownOutside, true);
}

async function startOAuthFlow(connectorId) {
    closeProviderDropdown();
    try {
        var result = await fetchJson('/api/connectors/lifecycle/credential-input?connectorId=' + encodeURIComponent(connectorId), { method: 'POST' });
        if (result && result.formUrl) { window.open(result.formUrl, '_blank'); }
    } catch (err) {
        console.warn('credential-input failed:', err.message);
    }
    renderCredentialList();
}

async function startTokenFlow(connectorId) {
    closeProviderDropdown();
    var container = document.getElementById('cred-list');
    try {
        var status = await fetchJson(API + '/' + connectorId + '/setup-status');
        var fields = status && status.activeGoal && status.activeGoal.fields ? status.activeGoal.fields : [];
        if (fields.length > 0) {
            selectedId = connectorId;
            var formHtml = '<div class="token-form"><h4>' + esc(connectorId) + '</h4>';
            formHtml += fields.map(function(f) {
                var inputType = f.type === 'password' ? 'password' : 'text';
                return '<div class="field-row">'
                    + '<label>' + esc(f.label || f.name) + (f.required ? ' *' : '') + '</label>'
                    + '<input type="' + inputType + '" id="cred-' + esc(f.name) + '" placeholder="' + esc(f.help || '') + '">'
                    + '</div>';
            }).join('');
            formHtml += '<div class="token-form-actions">'
                + '<button class="btn btn-primary btn-sm" onclick="submitApiKey(\'' + esc(connectorId) + '\')">Save</button>'
                + '<button class="btn-sm btn-outline" onclick="renderCredentialList()">Cancel</button>'
                + '</div></div>';
            container.innerHTML = formHtml;
        }
    } catch (e) {
        renderCredentialList();
    }
}

async function disableProviderCredential(familyId) {
    var grouped = groupConnectorsByFamily();
    var group = grouped.families[familyId];
    if (!group) return;
    for (var i = 0; i < group.connectors.length; i++) {
        try { await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(group.connectors[i].id), { method: 'POST' }); }
        catch (e) { /* ignore */ }
    }
    await loadAll();
}

async function revokeProviderCredential(familyId) {
    var grouped = groupConnectorsByFamily();
    var group = grouped.families[familyId];
    if (!group) return;
    for (var i = 0; i < group.connectors.length; i++) {
        try { await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(group.connectors[i].id), { method: 'POST' }); }
        catch (e) { /* ignore */ }
    }
    await loadAll();
}

async function deleteProviderCredential(familyId) {
    var grouped = groupConnectorsByFamily();
    var group = grouped.families[familyId];
    if (!group) return;
    for (var i = 0; i < group.connectors.length; i++) {
        try { await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(group.connectors[i].id), { method: 'POST' }); }
        catch (e) { /* ignore */ }
    }
    await fetchJson(PROVIDER_API + '/configure?familyId=' + encodeURIComponent(familyId), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({})
    }).catch(function() {});
    await loadAll();
}

async function disableConnector(connectorId) {
    await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(connectorId), { method: 'POST' });
    await loadAll();
}

async function enableConnector(connectorId) {
    try {
        var result = await fetchJson('/api/connectors/lifecycle/credential-input?connectorId=' + encodeURIComponent(connectorId), { method: 'POST' });
        if (result && result.formUrl) { window.open(result.formUrl, '_blank'); }
    } catch (err) {
        console.warn('credential-input failed:', err.message);
    }
    await loadAll();
}

async function revokeStandaloneCredential(connectorId) {
    await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(connectorId), { method: 'POST' });
    await loadAll();
}

async function deleteStandaloneCredential(connectorId) {
    await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(connectorId), { method: 'POST' });
    await loadAll();
}

function toggleSelectAll(checked) {
    document.querySelectorAll('.cred-select').forEach(function(cb) { cb.checked = checked; });
    updateBulkActions();
}

function updateBulkActions() {
    var checked = document.querySelectorAll('.cred-select:checked');
    var bulkBar = document.getElementById('bulk-actions');
    var countEl = document.getElementById('bulk-count');
    if (checked.length > 0) {
        bulkBar.style.display = '';
        countEl.textContent = checked.length + ' selected';
    } else {
        bulkBar.style.display = 'none';
    }
    var selectAll = document.getElementById('select-all');
    var allBoxes = document.querySelectorAll('.cred-select');
    if (selectAll) { selectAll.checked = allBoxes.length > 0 && checked.length === allBoxes.length; }
}

function getSelectedItems() {
    var items = [];
    document.querySelectorAll('.cred-select:checked').forEach(function(cb) {
        var row = cb.closest('[data-id]');
        if (row) { items.push({ id: row.dataset.id, kind: row.dataset.kind }); }
    });
    return items;
}

async function bulkAction(action) {
    var items = getSelectedItems();
    if (items.length === 0) return;
    for (var i = 0; i < items.length; i++) {
        var item = items[i];
        try {
            if (item.kind === 'family') {
                if (action === 'delete') { await deleteProviderCredential(item.id); }
                else if (action === 'disable') { await disableProviderCredential(item.id); }
                else if (action === 'revoke') { await revokeProviderCredential(item.id); }
            } else {
                if (action === 'delete') { await deleteStandaloneCredential(item.id); }
                else if (action === 'disable') { await disableConnector(item.id); }
                else if (action === 'revoke') { await revokeStandaloneCredential(item.id); }
            }
        } catch (e) { /* continue with next */ }
    }
    await loadAll();
}

document.addEventListener('pages-event', async function(e) {
    var detail = e.detail;
    if (!detail) return;

    if (detail.topic === 'connection.configure') {
        var payload = detail.payload;
        var familyId = payload.provider;
        if (!familyId) return;
        var fields = payload.fields || {};
        if (!payload.fields) {
            if (payload.clientId) { fields['client-id'] = payload.clientId; }
            if (payload.clientSecret) { fields['client-secret'] = payload.clientSecret; }
        }
        await fetchJson(PROVIDER_API + '/configure?familyId=' + encodeURIComponent(familyId), {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(fields)
        });
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'connection.connect') {
        var connectorId = selectedId;
        if (!connectorId) return;
        try {
            var result = await fetchJson('/api/connectors/lifecycle/credential-input?connectorId=' + encodeURIComponent(connectorId), { method: 'POST' });
            if (result && result.formUrl) {
                window.open(result.formUrl, '_blank');
            }
        } catch (err) {
            console.warn('credential-input failed:', err.message);
        }
    }

    if (detail.topic === 'connection.disconnect') {
        var connectorId = selectedId;
        if (!connectorId) return;
        await fetchJson(CRED_FORM_API + '/clear-credentials?connector=' + encodeURIComponent(connectorId), { method: 'POST' });
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.delete') {
        var payload = detail.payload;
        var connectorId = selectedId;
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
        var connectorId = selectedId;
        if (!connectorId) return;
        if (payload.credentialId) {
            await fetchJson(CRED_FORM_API + '/delete-credential?connector=' + encodeURIComponent(connectorId) + '&field=' + encodeURIComponent(payload.credentialId), { method: 'POST' });
        }
        await loadAll();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.rotate') {
        var payload = detail.payload;
        var connectorId = selectedId;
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
