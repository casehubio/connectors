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
      { goalName: 'signal-phone-from-provider', description: 'Select from a configured SMS provider', available: true, unmetRequires: [], achieveType: 'select-number',
        providers: [
          { connectorId: 'numbrrs', label: 'Numbrrs — UK SIM numbers', status: 'READY', setupUrl: '/setup?connector=numbrrs' },
          { connectorId: 'twilio', label: 'Twilio — SMS messaging', status: 'UNCONFIGURED', setupUrl: '/setup?connector=twilio' },
        ] },
    ], steps: null },
  dependencies: [],
};

describe('SetupDependencyWizard', () => {
  afterEach(() => { vi.restoreAllMocks(); });

  async function createWizard(initialGraph: SetupGraph) {
    globalThis.fetch = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(initialGraph) });
    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    const el = new SetupDependencyWizard();
    el.connectorId = 'signal';
    await (el as any)._loadGraph();
    return el;
  }

  function mockFetchSequence(...responses: Array<{ graph?: SetupGraph; ok?: boolean }>) {
    const queue = [...responses];
    globalThis.fetch = vi.fn().mockImplementation(() => {
      const next = queue.shift() ?? responses[responses.length - 1];
      return Promise.resolve({ ok: next.ok ?? true, json: () => Promise.resolve(next.graph) });
    });
  }

  it('exports the class', async () => {
    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    expect(SetupDependencyWizard).toBeDefined();
  });

  // --- State: initial load ---

  it('loads graph and sets activeConnectorId to root', async () => {
    const el = await createWizard(SIGNAL_GRAPH_UNSATISFIED);
    expect((el as any)._graph?.connectorId).toBe('signal');
    expect((el as any)._activeConnectorId).toBe('signal');
    expect((el as any)._ancestorStack).toHaveLength(0);
    expect((el as any)._selectedGoalId).toBeNull();
  });

  it('unsatisfied graph has activeGoal with candidates', async () => {
    const el = await createWizard(SIGNAL_GRAPH_UNSATISFIED);
    expect((el as any)._graph?.activeGoal?.type).toBe('capability');
    expect((el as any)._graph?.activeGoal?.candidates).toHaveLength(2);
    expect((el as any)._graph?.activeGoal?.candidates[0].achieveType).toBe('prompt-field');
    expect((el as any)._graph?.activeGoal?.candidates[1].achieveType).toBe('select-number');
  });

  // --- State: manual candidate toggle ---

  it('clicking manual candidate toggles _expandedManual', async () => {
    const { SetupCandidateList } = await import('./setup-candidate-list.js');
    const list = new SetupCandidateList();
    list.candidates = SIGNAL_GRAPH_UNSATISFIED.activeGoal!.candidates!;

    // First click: expand
    (list as any)._toggleManual('signal-phone-manual');
    expect((list as any)._expandedManual).toBe('signal-phone-manual');

    // Second click: collapse
    (list as any)._toggleManual('signal-phone-manual');
    expect((list as any)._expandedManual).toBeNull();

    // Third click: expand again
    (list as any)._toggleManual('signal-phone-manual');
    expect((list as any)._expandedManual).toBe('signal-phone-manual');
  });

  // --- State: select-number candidate with READY provider ---

  it('select-number candidate with READY provider expands form when clicked', async () => {
    const { SetupCandidateList } = await import('./setup-candidate-list.js');
    const list = new SetupCandidateList();
    list.candidates = SIGNAL_GRAPH_UNSATISFIED.activeGoal!.candidates!;

    // Toggle state works
    (list as any)._toggleManual('signal-phone-from-provider');
    expect((list as any)._expandedManual).toBe('signal-phone-from-provider');

    // Verify the click handler fires for select-number candidates
    const candidate = list.candidates.find(c => c.goalName === 'signal-phone-from-provider')!;
    expect(candidate.achieveType).toBe('select-number');
    expect(candidate.available).toBe(true);

    // The template condition for showing the form must include select-number
    // Read the source to verify: the @click should fire for ANY available candidate
    // and the form should render for ANY expanded candidate
    const src = await import('./setup-candidate-list.js');
    const proto = src.SetupCandidateList.prototype;
    // Verify the render method doesn't gate the click on prompt-field only
    const renderSrc = proto.render.toString();
    // The click handler should work for available candidates regardless of achieveType
    expect(renderSrc).not.toContain("prompt-field");  // form render should not be gated on prompt-field
  });

  it('select-number candidate submits number via manual-submit event', async () => {
    const el = await createWizard(SIGNAL_GRAPH_UNSATISFIED);

    mockFetchSequence(
      { ok: true, graph: SIGNAL_GRAPH_SATISFIED },
      { graph: SIGNAL_GRAPH_SATISFIED },
    );

    // User selected the from-provider candidate and entered a number
    await (el as any)._handleManualSubmit({ detail: { goalName: 'signal-phone-from-provider', value: '+447700900001' } });
    await new Promise(r => setTimeout(r, 50));

    expect((el as any)._graph?.goals[0].status).toBe('satisfied');
    expect((el as any)._graph?.activeGoal?.id).toBe('credentials:signal');
  });

  // --- State: READY provider selection advances goal ---

  it('clicking READY provider pill on select-number candidate fires provider-ready event and advances', async () => {
    const el = await createWizard(SIGNAL_GRAPH_UNSATISFIED);

    // Mock: POST stores provider selection, GET re-fetches satisfied graph
    mockFetchSequence(
      { ok: true, graph: SIGNAL_GRAPH_SATISFIED },
      { graph: SIGNAL_GRAPH_SATISFIED },
    );

    // User clicks the READY Numbrrs pill on the select-number candidate
    await (el as any)._handleProviderReady('signal-phone-from-provider', 'numbrrs');
    await new Promise(r => setTimeout(r, 50));

    // After selection: graph re-fetched, advanced to credentials
    expect((el as any)._graph?.goals[0].status).toBe('satisfied');
    expect((el as any)._graph?.activeGoal?.id).toBe('credentials:signal');
  });

  // --- State: manual submit → advance ---

  it('manual submit stores credential, re-fetches root graph, advances to credentials', async () => {
    const el = await createWizard(SIGNAL_GRAPH_UNSATISFIED);

    // Mock: POST stores credential, GET re-fetches satisfied graph
    mockFetchSequence(
      { ok: true, graph: SIGNAL_GRAPH_SATISFIED },  // POST submit-credentials-for
      { graph: SIGNAL_GRAPH_SATISFIED },              // GET re-fetch root
    );

    await (el as any)._handleManualSubmit({ detail: { goalName: 'signal-phone-manual', value: '+447700900002' } });
    await new Promise(r => setTimeout(r, 50));

    // After submit: graph re-fetched, advanced to credentials
    expect((el as any)._graph?.goals[0].status).toBe('satisfied');
    expect((el as any)._graph?.activeGoal?.id).toBe('credentials:signal');
    expect((el as any)._activeConnectorId).toBe('signal');
    expect((el as any)._selectedGoalId).toBeNull();
    expect((el as any)._ancestorStack).toHaveLength(0);
  });

  // --- State: backward navigation ---

  it('clicking satisfied goal shows summary, clicking active goal returns to form', async () => {
    const el = await createWizard(SIGNAL_GRAPH_SATISFIED);

    // Click satisfied signal-number
    (el as any)._handleGoalClick('capability:signal-number');
    expect((el as any)._selectedGoalId).toBe('capability:signal-number');

    // Click active credentials — returns to default view
    (el as any)._handleGoalClick('credentials:signal');
    expect((el as any)._selectedGoalId).toBe('credentials:signal');
    // Since this IS the activeGoal, buildContentForGoal returns the activeGoal content
  });

  // --- State: Change → back to candidates ---

  it('Change deletes credential, re-fetches graph, returns to candidates', async () => {
    const el = await createWizard(SIGNAL_GRAPH_SATISFIED);

    // Select the satisfied goal
    (el as any)._handleGoalClick('capability:signal-number');

    // Mock: POST deletes, GET returns unsatisfied
    mockFetchSequence(
      { ok: true },                                   // POST delete-credential
      { graph: SIGNAL_GRAPH_UNSATISFIED },            // GET re-fetch root
    );

    await (el as any)._handleChangeGoal('capability:signal-number');
    await new Promise(r => setTimeout(r, 50));

    // After change: selection cleared, graph unsatisfied, candidates visible
    expect((el as any)._selectedGoalId).toBeNull();
    expect((el as any)._graph?.goals[0].status).toBe('blocked');
    expect((el as any)._graph?.activeGoal?.candidates).toHaveLength(2);
  });

  // --- CRITICAL: manual toggle works AFTER Change ---

  it('manual candidate is clickable again after Change cycle', async () => {
    const el = await createWizard(SIGNAL_GRAPH_SATISFIED);

    // Change: delete credential, re-fetch unsatisfied
    mockFetchSequence(
      { ok: true },
      { graph: SIGNAL_GRAPH_UNSATISFIED },
    );
    await (el as any)._handleChangeGoal('capability:signal-number');
    await new Promise(r => setTimeout(r, 50));

    // Now in unsatisfied state — the candidate list should be rendered
    expect((el as any)._graph?.activeGoal?.type).toBe('capability');
    expect((el as any)._graph?.activeGoal?.candidates?.[0].achieveType).toBe('prompt-field');

    // Simulate clicking the manual candidate
    const { SetupCandidateList } = await import('./setup-candidate-list.js');
    const list = new SetupCandidateList();
    list.candidates = (el as any)._graph!.activeGoal!.candidates!;

    (list as any)._toggleManual('signal-phone-manual');
    expect((list as any)._expandedManual).toBe('signal-phone-manual');

    // Submit again
    mockFetchSequence(
      { ok: true, graph: SIGNAL_GRAPH_SATISFIED },
      { graph: SIGNAL_GRAPH_SATISFIED },
    );
    await (el as any)._handleManualSubmit({ detail: { goalName: 'signal-phone-manual', value: '+447700900003' } });
    await new Promise(r => setTimeout(r, 50));

    // Back to satisfied, advanced to credentials
    expect((el as any)._graph?.goals[0].status).toBe('satisfied');
    expect((el as any)._graph?.activeGoal?.id).toBe('credentials:signal');
  });

  // --- State: accordion drill-in ---

  it('drill into dependency pushes to ancestor stack', async () => {
    const graphWithDeps: SetupGraph = {
      ...SIGNAL_GRAPH_UNSATISFIED,
      dependencies: [{
        connectorId: 'twilio', reason: 'sms', status: 'SETUP_REQUIRED',
        goals: [{ id: 'credentials:twilio', label: 'Enter credentials', status: 'active' }],
        activeGoal: { id: 'credentials:twilio', type: 'credentials', fields: [
          { name: 'account-sid', label: 'SID', type: 'password', required: true, help: null, placeholder: null, value: null },
        ], providers: null, candidates: null, steps: null },
        dependencies: [],
      }],
    };
    const el = await createWizard(graphWithDeps);

    (el as any)._drillInto('twilio');

    expect((el as any)._activeConnectorId).toBe('twilio');
    expect((el as any)._ancestorStack).toHaveLength(1);
    expect((el as any)._ancestorStack[0].connectorId).toBe('signal');
  });

  it('expandTo pops ancestor stack back', async () => {
    const graphWithDeps: SetupGraph = {
      ...SIGNAL_GRAPH_UNSATISFIED,
      dependencies: [{
        connectorId: 'twilio', reason: 'sms', status: 'SETUP_REQUIRED',
        goals: [{ id: 'credentials:twilio', label: 'Enter credentials', status: 'active' }],
        activeGoal: null, dependencies: [],
      }],
    };
    const el = await createWizard(graphWithDeps);

    (el as any)._drillInto('twilio');
    expect((el as any)._activeConnectorId).toBe('twilio');

    (el as any)._expandTo('signal');
    expect((el as any)._activeConnectorId).toBe('signal');
    expect((el as any)._ancestorStack).toHaveLength(0);
  });

  // --- State: credential submit on dependency re-fetches ROOT ---

  it('credential submit re-fetches root graph, not dependency graph', async () => {
    const graphWithDeps: SetupGraph = {
      ...SIGNAL_GRAPH_UNSATISFIED,
      dependencies: [{
        connectorId: 'twilio', reason: 'sms', status: 'SETUP_REQUIRED',
        goals: [{ id: 'credentials:twilio', label: 'Creds', status: 'active' }],
        activeGoal: { id: 'credentials:twilio', type: 'credentials', fields: [], providers: null, candidates: null, steps: null },
        dependencies: [],
      }],
    };
    const el = await createWizard(graphWithDeps);

    (el as any)._drillInto('twilio');
    expect((el as any)._activeConnectorId).toBe('twilio');

    // Submit credentials for twilio → re-fetches signal (root)
    mockFetchSequence(
      { ok: true, graph: SIGNAL_GRAPH_SATISFIED },  // POST
      { graph: SIGNAL_GRAPH_SATISFIED },              // GET root
    );

    await (el as any)._handleCredentialSubmit({ detail: { values: { 'account-sid': 'AC123' } } });
    await new Promise(r => setTimeout(r, 50));

    // After submit: back at root, ancestor stack cleared
    expect((el as any)._activeConnectorId).toBe('signal');
    expect((el as any)._ancestorStack).toHaveLength(0);
    expect((el as any)._graph?.connectorId).toBe('signal');
  });
});
