'use strict';

var API = '/api/fixture/connectors';
var connectors = [];
var selectedId = null;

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

async function loadConnectors() {
    connectors = await fetchJson(API);
    renderDashboard();
}

function formatStatus(s) {
    if (s === 'READY') return '✅ Ready';
    if (s === 'UNCONFIGURED') return '⬜ Setup';
    if (s === 'ERROR') return '❌ Error';
    if (s === 'SETTING_UP') return '⏳ Setting up';
    if (s === 'DEGRADED') return '⚠️ Degraded';
    return s;
}

function renderDashboard() {
    var dash = document.getElementById('dashboard');
    dash.innerHTML = connectors.map(function(c) {
        return '<div class="card" data-id="' + esc(c.id) + '" onclick="selectConnector(\'' + esc(c.id) + '\')">'
            + '<div class="platform">' + esc(c.platform) + '</div>'
            + '<h3>' + esc(c.id) + '</h3>'
            + '<p class="description">' + esc(c.description || '') + '</p>'
            + '<span class="status status-' + esc(c.status) + '">' + formatStatus(c.status) + '</span>'
            + '</div>';
    }).join('');
}

async function selectConnector(id) {
    selectedId = id;
    var detail = document.getElementById('detail');
    detail.classList.remove('hidden');
    detail.innerHTML = '<p>Loading...</p>';

    try {
        var results = await Promise.all([
            fetchJson(API + '/' + id + '/setup-status'),
            fetchJson(API + '/' + id + '/provider').catch(function() { return null; }),
            fetchJson(API + '/' + id + '/data').catch(function() { return null; })
        ]);
        renderDetail(id, results[0], results[1], results[2]);
    } catch (e) {
        detail.innerHTML = '<p>Error loading details: ' + esc(e.message) + '</p>';
    }
}

function renderDetail(id, status, provider, data) {
    var connector = connectors.find(function(c) { return c.id === id; });
    var detail = document.getElementById('detail');

    detail.innerHTML = '<h2>'
        + '<span class="back" onclick="closeDetail()">← Back</span>'
        + esc(id)
        + '<span class="status status-' + esc(connector ? connector.status : 'UNCONFIGURED') + '">'
        + formatStatus(connector ? connector.status : 'UNCONFIGURED') + '</span>'
        + '</h2>'
        + '<div class="detail-grid">'
        + '<div class="provider-section"><h3>Provider</h3><div id="provider-container"></div></div>'
        + '<div class="step-list"><h3>Setup Steps</h3><div id="steps-container"></div></div>'
        + '<div class="data-panel"><h3>Data</h3>' + renderData(data) + '</div>'
        + '</div>';

    mountProviderRow(id, provider, status);
    mountStepList(status);
}

function mountProviderRow(id, provider, status) {
    var container = document.getElementById('provider-container');
    if (!provider) {
        container.innerHTML = '<p class="data-placeholder">No provider info</p>';
        return;
    }

    if (provider.type === 'oauth') {
        var row = document.createElement('pages-provider-status-row');
        row.providerRow = {
            providerId: provider.providerId,
            displayName: provider.displayName,
            config: {
                providerId: provider.providerId,
                displayName: provider.displayName,
                type: 'oauth',
                configured: provider.configured,
                setupInfo: provider.setupInfo || null,
                credentials: provider.credentials || null,
            },
            credentials: []
        };
        container.appendChild(row);
    } else {
        if (provider.fields && provider.fields.length > 0 && !provider.configured) {
            renderApiKeyForm(container, id, provider);
        } else if (provider.configured) {
            container.innerHTML = '<p class="data-placeholder" style="color:#166534">✅ Credentials configured</p>';
        } else {
            container.innerHTML = '<p class="data-placeholder">No credentials required</p>';
        }
    }
}

function renderApiKeyForm(container, id, provider) {
    container.innerHTML = provider.fields.map(function(f) {
        var inputType = (f.name.indexOf('key') >= 0 || f.name.indexOf('secret') >= 0 || f.name.indexOf('token') >= 0) ? 'password' : 'text';
        return '<div class="field-row">'
            + '<label>' + esc(f.description || f.name) + (f.required ? ' *' : '') + '</label>'
            + '<input type="' + inputType + '" id="cred-' + esc(f.name) + '" placeholder="' + esc(f.help || '') + '">'
            + (f.help ? '<div class="help">' + esc(f.help) + '</div>' : '')
            + '</div>';
    }).join('')
        + '<button class="btn btn-primary" onclick="submitApiKey(\'' + esc(id) + '\')">Save</button>';
}

async function submitApiKey(id) {
    var provider = await fetchJson(API + '/' + id + '/provider').catch(function() { return null; });
    if (!provider || !provider.fields) return;

    for (var i = 0; i < provider.fields.length; i++) {
        var f = provider.fields[i];
        var input = document.getElementById('cred-' + f.name);
        if (input && input.value.trim()) {
            await fetchJson(API + '/' + id + '/credentials/' + f.name, {
                method: 'PUT', headers: { 'Content-Type': 'text/plain' }, body: input.value.trim()
            });
        }
    }
    await loadConnectors();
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
    selectedId = null;
}

document.addEventListener('pages-event', async function(e) {
    var detail = e.detail;
    if (!detail || !selectedId) return;

    if (detail.topic === 'connection.configure') {
        var payload = detail.payload;
        var credKey = payload.provider || selectedId;
        if (payload.clientId) {
            await fetchJson(API + '/' + credKey + '/credentials/client-id', {
                method: 'PUT', headers: { 'Content-Type': 'text/plain' }, body: payload.clientId
            });
        }
        if (payload.clientSecret) {
            await fetchJson(API + '/' + credKey + '/credentials/client-secret', {
                method: 'PUT', headers: { 'Content-Type': 'text/plain' }, body: payload.clientSecret
            });
        }
        await loadConnectors();
        await selectConnector(selectedId);
    }

    if (detail.topic === 'credential.paste-request') {
        var payload = detail.payload;
        if (payload.secret) {
            var fieldName = payload.name || 'api-key';
            await fetchJson(API + '/' + selectedId + '/credentials/' + fieldName, {
                method: 'PUT', headers: { 'Content-Type': 'text/plain' }, body: payload.secret
            });
            await loadConnectors();
            await selectConnector(selectedId);
        }
    }
});

setInterval(async function() {
    if (selectedId && getToken()) { await loadConnectors(); }
}, 5000);

document.addEventListener('pages-auth-success', function() { loadConnectors(); });
if (getToken()) { loadConnectors(); }
