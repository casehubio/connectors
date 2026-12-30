import type { SetupGraph } from './types.js';

const BASE_PATH = '/api/connectors/lifecycle/credential-form';

export async function fetchSetupGraph(connectorId: string): Promise<SetupGraph> {
  const resp = await fetch(`${BASE_PATH}/setup-graph?connector=${encodeURIComponent(connectorId)}`);
  if (!resp.ok) throw new Error(`Setup graph fetch failed: ${resp.status}`);
  return resp.json();
}

export async function submitCredentials(token: string, values: Record<string, string>): Promise<SetupGraph> {
  const resp = await fetch(`${BASE_PATH}/submit-credentials?token=${encodeURIComponent(token)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(values),
  });
  if (!resp.ok) throw new Error(`Credential submission failed: ${resp.status}`);
  return resp.json();
}

export async function deleteCredential(connectorId: string, field: string): Promise<SetupGraph> {
  const resp = await fetch(`${BASE_PATH}/delete-credential?connector=${encodeURIComponent(connectorId)}&field=${encodeURIComponent(field)}`, {
    method: 'POST',
  });
  if (!resp.ok) throw new Error(`Credential delete failed: ${resp.status}`);
  return resp.json();
}

export async function clearCredentials(connectorId: string): Promise<SetupGraph> {
  const resp = await fetch(`${BASE_PATH}/clear-credentials?connector=${encodeURIComponent(connectorId)}`, {
    method: 'POST',
  });
  if (!resp.ok) throw new Error(`Clear credentials failed: ${resp.status}`);
  return resp.json();
}

export async function removeInstance(connectorId: string, instanceName: string): Promise<SetupGraph> {
  const resp = await fetch(`${BASE_PATH}/remove-instance?connector=${encodeURIComponent(connectorId)}&instance=${encodeURIComponent(instanceName)}`, {
    method: 'POST',
  });
  if (!resp.ok) throw new Error(`Remove instance failed: ${resp.status}`);
  return resp.json();
}

export async function submitCredentialsFor(connectorId: string, values: Record<string, string>): Promise<SetupGraph> {
  const resp = await fetch(`${BASE_PATH}/submit-credentials-for?connector=${encodeURIComponent(connectorId)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(values),
  });
  if (!resp.ok) throw new Error(`Credential submission failed: ${resp.status}`);
  return resp.json();
}
