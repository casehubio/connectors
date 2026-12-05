import { describe, it, expect, vi, afterEach } from 'vitest';
import { fetchSetupGraph, submitCredentials, submitCredentialsFor } from './setup-graph.js';

describe('fetchSetupGraph', () => {
  afterEach(() => { vi.restoreAllMocks(); });

  it('fetches and returns setup graph', async () => {
    const mockGraph = { connectorId: 'signal', status: 'SETUP_REQUIRED', goals: [], activeGoal: null, dependencies: [] };
    globalThis.fetch = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(mockGraph) });

    const result = await fetchSetupGraph('signal');
    expect(result.connectorId).toBe('signal');
    expect(fetch).toHaveBeenCalledWith('/api/connectors/lifecycle/credential-form/setup-graph?connector=signal');
  });

  it('throws on non-ok response', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({ ok: false, status: 404 });
    await expect(fetchSetupGraph('unknown')).rejects.toThrow('Setup graph fetch failed: 404');
  });
});

describe('submitCredentials', () => {
  afterEach(() => { vi.restoreAllMocks(); });

  it('posts credentials and returns updated graph', async () => {
    const updatedGraph = { connectorId: 'numbrrs', status: 'READY', goals: [], activeGoal: null, dependencies: [] };
    globalThis.fetch = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(updatedGraph) });

    const result = await submitCredentials('tok123', { 'api-key': 'test' });
    expect(result.status).toBe('READY');
    expect(fetch).toHaveBeenCalledWith(
      '/api/connectors/lifecycle/credential-form/submit-credentials?token=tok123',
      expect.objectContaining({ method: 'POST', body: '{"api-key":"test"}' })
    );
  });
});

describe('submitCredentialsFor', () => {
  afterEach(() => { vi.restoreAllMocks(); });

  it('posts credentials by connectorId and returns updated graph', async () => {
    const updatedGraph = { connectorId: 'numbrrs', status: 'READY', goals: [], activeGoal: null, dependencies: [] };
    globalThis.fetch = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(updatedGraph) });

    const result = await submitCredentialsFor('numbrrs', { 'api-key': 'test' });
    expect(result.status).toBe('READY');
    expect(fetch).toHaveBeenCalledWith(
      '/api/connectors/lifecycle/credential-form/submit-credentials-for?connector=numbrrs',
      expect.objectContaining({ method: 'POST', body: '{"api-key":"test"}' })
    );
  });
});
