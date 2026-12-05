import { describe, it, expect, vi, afterEach } from 'vitest';
import type { SetupGraph } from './types.js';

const SIGNAL_GRAPH_SATISFIED: SetupGraph = {
  connectorId: 'signal', status: 'SETUP_REQUIRED',
  goals: [
    { id: 'capability:signal-number', label: 'signal-number', status: 'satisfied', description: 'Enter a phone number manually' },
    { id: 'credentials:signal', label: 'Enter credentials', status: 'active' },
    { id: 'ready:signal', label: 'signal ready', status: 'pending' },
  ],
  activeGoal: { id: 'credentials:signal', type: 'credentials', fields: [
    { name: 'number', label: 'Phone', type: 'text', required: true, help: null, placeholder: null, value: '+447700900001' },
  ], providers: null, candidates: null, steps: null },
  dependencies: [],
};

const SIGNAL_GRAPH_UNSATISFIED: SetupGraph = {
  connectorId: 'signal', status: 'SETUP_REQUIRED',
  goals: [
    { id: 'capability:signal-number', label: 'signal-number', status: 'blocked', description: 'Choose a resolution path' },
    { id: 'credentials:signal', label: 'Enter credentials', status: 'pending' },
    { id: 'ready:signal', label: 'signal ready', status: 'pending' },
  ],
  activeGoal: { id: 'capability:signal-number', type: 'capability', fields: null, providers: null,
    candidates: [
      { goalName: 'signal-phone-manual', description: 'Enter a phone number manually', available: true, unmetRequires: [], achieveType: 'prompt-field', providers: [] },
    ], steps: null },
  dependencies: [],
};

describe('SetupDependencyWizard', () => {
  afterEach(() => { vi.restoreAllMocks(); });

  it('exports the class', async () => {
    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    expect(SetupDependencyWizard).toBeDefined();
    expect(SetupDependencyWizard.name).toBe('SetupDependencyWizard');
  });

  it('has connector-id as an observed attribute', async () => {
    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    expect(SetupDependencyWizard.observedAttributes).toContain('connector-id');
  });

  it('Change on satisfied goal clears credential and re-fetches graph showing candidates', async () => {
    // Mock fetch: load satisfied → delete credential → load unsatisfied
    let callCount = 0;
    globalThis.fetch = vi.fn().mockImplementation((url: string, opts?: any) => {
      callCount++;
      if (opts?.method === 'DELETE') {
        return Promise.resolve({ ok: true });
      }
      if (opts?.method === 'POST') {
        return Promise.resolve({ ok: true, json: () => Promise.resolve(SIGNAL_GRAPH_UNSATISFIED) });
      }
      // GET requests: first returns satisfied, subsequent return unsatisfied
      const graph = callCount <= 1 ? SIGNAL_GRAPH_SATISFIED : SIGNAL_GRAPH_UNSATISFIED;
      return Promise.resolve({ ok: true, json: () => Promise.resolve(graph) });
    });

    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    const el = new SetupDependencyWizard();
    el.connectorId = 'signal';

    // Load graph
    await (el as any)._loadGraph();

    // Verify: signal-number is satisfied
    expect((el as any)._graph?.goals[0].status).toBe('satisfied');

    // Select the satisfied goal, then click Change
    (el as any)._handleGoalClick('capability:signal-number');
    expect((el as any)._selectedGoalId).toBe('capability:signal-number');

    await (el as any)._handleChangeGoal('capability:signal-number');
    await new Promise(r => setTimeout(r, 50));

    // After change: selection cleared, graph shows candidates again
    expect((el as any)._selectedGoalId).toBeNull();
    expect((el as any)._graph?.goals[0].status).toBe('blocked');
    expect((el as any)._graph?.activeGoal?.id).toBe('capability:signal-number');
    expect((el as any)._graph?.activeGoal?.candidates).toHaveLength(1);
  });
});
