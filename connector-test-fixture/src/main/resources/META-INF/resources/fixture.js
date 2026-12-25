'use strict';

var API = '/api/fixture/connectors';
var PROVIDER_API = '/api/connectors/providers';
var CRED_FORM_API = '/api/connectors/lifecycle/credential-form';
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

async function loadProviders() {
    try {
        var result = await fetchJson(PROVIDER_API + '/discover');
        var container = document.getElementById('providers');
        var admin = container.querySelector('pages-provider-admin');
        if (!admin) {
            admin = document.createElement('pages-provider-admin');
            container.appendChild(admin);
        }
        admin.providers = result.providers.map(function(p) {
            return {
                providerId: p.familyId,
                displayName: p.description,
                type: 'oauth',
                configured: p.status !== 'UNCONFIGURED',
                setupInfo: {
                    consoleUrl: p.consoleUrl || null,
                    consoleLabel: p.consoleLabel || null,
                    instructions: p.instructions || null,
                    redirectUri: null
                },
                credentials: null,
                fields: p.fields
            };
        });
    } catch (e) {
        console.warn('Failed to load providers:', e.message);
    }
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
        + '<div class="step-list"><h3>Setup Steps</h3><div id="steps-container"></div></div>'
        + '<div class="data-panel"><h3>Data</h3>' + renderData(data) + '</div>'
        + '</div>';

    mountStepList(status);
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
        await loadProviders();
        await loadConnectors();
        if (selectedId) { await selectConnector(selectedId); }
    }

    if (detail.topic === 'credential.paste-request') {
        var payload = detail.payload;
        if (payload.secret && selectedId) {
            var fieldName = payload.name || 'api-key';
            var credFields = {};
            credFields[fieldName] = payload.secret;
            await fetchJson(CRED_FORM_API + '/submit-credentials-for?connector=' + encodeURIComponent(selectedId), {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(credFields)
            });
            await loadProviders();
            await loadConnectors();
            if (selectedId) { await selectConnector(selectedId); }
        }
    }
});

setInterval(async function() {
    if (selectedId && getToken()) { await loadConnectors(); }
}, 5000);

document.addEventListener('pages-auth-success', function() {
    loadProviders();
    loadConnectors();
});
if (getToken()) {
    loadProviders();
    loadConnectors();
}
