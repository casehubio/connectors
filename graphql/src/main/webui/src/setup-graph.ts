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

export async function submitCredentialsFor(connectorId: string, values: Record<string, string>): Promise<SetupGraph> {
  const resp = await fetch(`${BASE_PATH}/submit-credentials-for?connector=${encodeURIComponent(connectorId)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(values),
  });
  if (!resp.ok) throw new Error(`Credential submission failed: ${resp.status}`);
  return resp.json();
}
