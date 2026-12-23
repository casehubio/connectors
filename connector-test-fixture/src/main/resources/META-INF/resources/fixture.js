'use strict';

const API = '/api/fixture/connectors';

let connectors = [];
let selectedId = null;

async function fetchJson(url, opts) {
    const res = await fetch(url, opts);
    if (!res.ok && res.status !== 204) throw new Error(res.status + ' ' + res.statusText);
    if (res.status === 204) return null;
    return res.json();
}

async function loadConnectors() {
    connectors = await fetchJson(API);
    renderDashboard();
}

function renderDashboard() {
    const dash = document.getElementById('dashboard');
    dash.innerHTML = connectors.map(function(c) {
        return '<div class="card" data-id="' + esc(c.id) + '" onclick="selectConnector(\'' + esc(c.id) + '\')">'
            + '<div class="platform">' + esc(c.platform) + '</div>'
            + '<h3>' + esc(c.id) + '</h3>'
            + '<p class="description">' + esc(c.description || '') + '</p>'
            + '<span class="status status-' + esc(c.status) + '">' + formatStatus(c.status) + '</span>'
            + '</div>';
    }).join('');
}

function esc(s) {
    var d = document.createElement('div');
    d.textContent = s;
    return d.innerHTML;
}

function formatStatus(s) {
    if (s === 'READY') return '✅ Ready';
    if (s === 'UNCONFIGURED') return '⬜ Setup';
    if (s === 'ERROR') return '❌ Error';
    if (s === 'SETTING_UP') return '⏳ Setting up';
    if (s === 'DEGRADED') return '⚠️ Degraded';
    return s;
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
        + '<div class="credential-form"><h3>Credentials</h3>' + renderCredentialForm(id, status, connector) + '</div>'
        + '<div class="step-list"><h3>Setup Steps</h3>' + renderSteps(status) + '</div>'
        + '<div class="data-panel"><h3>Data</h3>' + renderData(data) + '</div>'
        + '</div>';
}

function renderCredentialForm(id, status, connector) {
    if (status.activeGoal && status.activeGoal.type === 'credentials' && status.activeGoal.fields) {
        return status.activeGoal.fields.map(function(f) {
            var inputType = (f.type === 'password' || (f.name && (f.name.indexOf('key') >= 0 || f.name.indexOf('secret') >= 0))) ? 'password' : 'text';
            return '<div class="field-row">'
                + '<label>' + esc(f.label || f.name) + (f.required ? ' *' : '') + '</label>'
                + '<input type="' + inputType + '" id="cred-' + esc(f.name) + '"'
                + ' placeholder="' + esc(f.placeholder || f.example || '') + '"'
                + ' value="' + esc(f.value || '') + '"'
                + (f.readOnly ? ' disabled' : '') + '>'
                + (f.help ? '<div class="help">' + esc(f.help) + '</div>' : '')
                + (f.source && f.source !== 'NONE' ? '<div class="source">Source: ' + esc(f.source) + '</div>' : '')
                + '</div>';
        }).join('')
            + '<button class="btn btn-primary" onclick="submitCredentials(\'' + esc(id) + '\')">Save</button>';
    }

    if (!connector || !connector.requiredFields || connector.requiredFields.length === 0) {
        return '<p class="data-placeholder">No credentials required</p>';
    }

    var allFields = (connector.requiredFields || []).concat(connector.optionalFields || []);
    return allFields.map(function(f) {
        var inputType = (f.indexOf('key') >= 0 || f.indexOf('secret') >= 0 || f.indexOf('token') >= 0) ? 'password' : 'text';
        return '<div class="field-row">'
            + '<label>' + esc(f) + '</label>'
            + '<input type="' + inputType + '" id="cred-' + esc(f) + '" placeholder="Enter ' + esc(f) + '">'
            + '</div>';
    }).join('')
        + '<button class="btn btn-primary" onclick="submitCredentials(\'' + esc(id) + '\')">Save</button>';
}

async function submitCredentials(id) {
    var connector = connectors.find(function(c) { return c.id === id; });
    var allFields = (connector.requiredFields || []).concat(connector.optionalFields || []);

    for (var i = 0; i < allFields.length; i++) {
        var f = allFields[i];
        var input = document.getElementById('cred-' + f);
        if (input && input.value.trim()) {
            await fetchJson(API + '/' + id + '/credentials/' + f, {
                method: 'PUT',
                headers: { 'Content-Type': 'text/plain' },
                body: input.value.trim()
            });
        }
    }

    await loadConnectors();
    await selectConnector(id);
}

function renderSteps(status) {
    if (!status.goals || status.goals.length === 0) {
        return '<p class="data-placeholder">No setup steps defined</p>';
    }
    return status.goals.map(function(g) {
        var dotClass = g.status === 'achieved' ? 'achieved'
                     : g.status === 'active' ? 'active'
                     : 'pending';
        return '<div class="step-item">'
            + '<span class="step-dot ' + dotClass + '"></span>'
            + '<span>' + esc(g.label || g.id) + '</span>'
            + '</div>';
    }).join('');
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

setInterval(async function() {
    if (selectedId) {
        await loadConnectors();
    }
}, 5000);

loadConnectors();
