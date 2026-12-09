import { describe, it, expect, vi, afterEach } from 'vitest';
import type { SetupGraph, GoalNode } from './types.js';

const SIGNAL_GRAPH_SATISFIED: SetupGraph = {
  connectorId: 'signal', status: 'SETUP_REQUIRED',
  goals: [
    { id: 'capability:signal-number', label: 'signal-number', status: 'satisfied', description: 'Enter a phone number manually' },
    { id: 'credentials:signal', label: 'Enter credentials', status: 'active' },
    { id: 'ready:signal', label: 'signal ready', status: 'pending' },
  ],
  activeGoal: { id: 'credentials:signal', type: 'credentials', fields: [
    { name: 'number', label: 'Phone', type: 'text', required: true, help: null, placeholder: null, value: '+447700900001', source: null, readOnly: false },
  ], providers: null, candidates: null, steps: null, connectivity: null },
  dependencies: [],
  edges: [
    { from: 'capability:signal-number', to: 'credentials:signal', type: 'lifecycle', label: null },
    { from: 'credentials:signal', to: 'ready:signal', type: 'lifecycle', label: null },
  ],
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
    ], steps: null, connectivity: null },
  dependencies: [],
  edges: [
    { from: 'capability:signal-number', to: 'credentials:signal', type: 'lifecycle', label: null },
    { from: 'credentials:signal', to: 'ready:signal', type: 'lifecycle', label: null },
  ],
};

const SIGNAL_CONNECTIVITY_OK: SetupGraph = {
  connectorId: 'signal', status: 'SETUP_REQUIRED',
  goals: [
    { id: 'credentials:signal', label: 'Credentials configured', status: 'satisfied' },
    { id: 'connectivity:signal', label: 'Check connectivity', status: 'active' },
    { id: 'ready:signal', label: 'signal ready', status: 'pending' },
  ],
  activeGoal: {
    id: 'connectivity:signal', type: 'connectivity',
    fields: null, providers: null, candidates: null, steps: null,
    connectivity: { endpoint: 'http://localhost:7583/api/v1/rpc', status: 'connected', message: 'Connected to http://localhost:7583/api/v1/rpc', retryable: false },
  },
  dependencies: [],
  edges: [
    { from: 'credentials:signal', to: 'connectivity:signal', type: 'lifecycle', label: null },
    { from: 'connectivity:signal', to: 'ready:signal', type: 'lifecycle', label: null },
  ],
};

const SIGNAL_CONNECTIVITY_FAIL: SetupGraph = {
  connectorId: 'signal', status: 'SETUP_REQUIRED',
  goals: [
    { id: 'credentials:signal', label: 'Credentials configured', status: 'satisfied' },
    { id: 'connectivity:signal', label: 'Check connectivity', status: 'active' },
    { id: 'ready:signal', label: 'signal ready', status: 'pending' },
  ],
  activeGoal: {
    id: 'connectivity:signal', type: 'connectivity',
    fields: null, providers: null, candidates: null, steps: null,
    connectivity: { endpoint: 'http://localhost:7583/api/v1/rpc', status: 'unreachable', message: 'Service not reachable at http://localhost:7583/api/v1/rpc', retryable: true },
  },
  dependencies: [],
  edges: [
    { from: 'credentials:signal', to: 'connectivity:signal', type: 'lifecycle', label: null },
    { from: 'connectivity:signal', to: 'ready:signal', type: 'lifecycle', label: null },
  ],
};

describe('SetupDependencyWizard', () => {
  afterEach(() => { vi.restoreAllMocks(); document.body.innerHTML = ''; });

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

  // --- Rendering: DOM structure ---

  async function renderWizard(initialGraph: SetupGraph) {
    globalThis.fetch = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(initialGraph) });
    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    const el = new SetupDependencyWizard();
    el.connectorId = 'signal';
    document.body.appendChild(el);
    await new Promise(r => setTimeout(r, 50));
    await el.updateComplete;
    return el;
  }

  it('renders active panel with connector name in header', async () => {
    const el = await renderWizard(SIGNAL_GRAPH_UNSATISFIED);
    const header = el.shadowRoot!.querySelector('.active-header');
    expect(header).not.toBeNull();
    expect(header!.textContent).toBe('signal');
  });

  it('renders goal sidebar with status dots', async () => {
    const el = await renderWizard(SIGNAL_GRAPH_UNSATISFIED);
    const dots = el.shadowRoot!.querySelectorAll('.dot');
    expect(dots).toHaveLength(3);
    expect(dots[0].classList.contains('dot--blocked')).toBe(true);
    expect(dots[1].classList.contains('dot--pending')).toBe(true);
    expect(dots[2].classList.contains('dot--pending')).toBe(true);
  });

  it('drill-in renders collapsed row for ancestor', async () => {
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
    const el = await renderWizard(graphWithDeps);

    expect(el.shadowRoot!.querySelectorAll('.collapsed-row')).toHaveLength(0);

    (el as any)._drillInto('twilio');
    await el.updateComplete;

    const collapsedRows = el.shadowRoot!.querySelectorAll('.collapsed-row');
    expect(collapsedRows).toHaveLength(1);
    expect(collapsedRows[0].querySelector('.connector-name')!.textContent).toBe('signal');

    const header = el.shadowRoot!.querySelector('.active-header');
    expect(header!.textContent).toBe('twilio');
  });

  it('clicking collapsed row pops back to ancestor', async () => {
    const graphWithDeps: SetupGraph = {
      ...SIGNAL_GRAPH_UNSATISFIED,
      dependencies: [{
        connectorId: 'twilio', reason: 'sms', status: 'SETUP_REQUIRED',
        goals: [{ id: 'credentials:twilio', label: 'Enter credentials', status: 'active' }],
        activeGoal: null, dependencies: [],
      }],
    };
    const el = await renderWizard(graphWithDeps);

    (el as any)._drillInto('twilio');
    await el.updateComplete;
    expect(el.shadowRoot!.querySelectorAll('.collapsed-row')).toHaveLength(1);

    const collapsedRow = el.shadowRoot!.querySelector('.collapsed-row') as HTMLElement;
    collapsedRow.click();
    await el.updateComplete;

    expect(el.shadowRoot!.querySelectorAll('.collapsed-row')).toHaveLength(0);
    expect(el.shadowRoot!.querySelector('.active-header')!.textContent).toBe('signal');
  });

  it('renders candidate list when activeGoal is capability with candidates', async () => {
    const el = await renderWizard(SIGNAL_GRAPH_UNSATISFIED);
    const candidateList = el.shadowRoot!.querySelector('setup-candidate-list');
    expect(candidateList).not.toBeNull();
  });

  it('renders credential form when activeGoal is credentials', async () => {
    const el = await renderWizard(SIGNAL_GRAPH_SATISFIED);
    const credentialForm = el.shadowRoot!.querySelector('setup-credential-form');
    expect(credentialForm).not.toBeNull();
  });

  it('renders connectivity success with check icon', async () => {
    const el = await renderWizard(SIGNAL_CONNECTIVITY_OK);

    const icon = el.shadowRoot!.querySelector('.connectivity--ok');
    expect(icon).not.toBeNull();
    expect(icon!.textContent!.trim()).toBe('✓');

    const msg = el.shadowRoot!.querySelector('.connectivity-message');
    expect(msg!.textContent).toContain('Connected');
  });

  it('renders connectivity failure with retry button', async () => {
    const el = await renderWizard(SIGNAL_CONNECTIVITY_FAIL);

    const icon = el.shadowRoot!.querySelector('.connectivity--error');
    expect(icon).not.toBeNull();

    const retryBtn = el.shadowRoot!.querySelector('.connectivity-check .change-btn');
    expect(retryBtn).not.toBeNull();
    expect(retryBtn!.textContent!.trim()).toBe('Retry');
  });

  // --- Cascade: adjacency map and classification ---

  it('builds adjacency map from edges on load', async () => {
    const el = await createWizard(SIGNAL_GRAPH_SATISFIED);
    const map = (el as any)._adjacencyMap as Map<string, { to: string; type: string }[]>;
    expect(map.size).toBeGreaterThan(0);
    expect(map.get('credentials:signal')).toEqual([{ to: 'ready:signal', type: 'lifecycle' }]);
  });

  it('classifyCascade walks edges via BFS', async () => {
    const el = await createWizard(SIGNAL_GRAPH_SATISFIED);
    const { affected, cascading } = (el as any)._classifyCascade('capability:signal-number');
    expect(affected).toHaveLength(2);
    expect(affected[0].goalId).toBe('credentials:signal');
    expect(affected[1].goalId).toBe('ready:signal');
    expect(cascading).toBe(false);
  });

  it('credential submit applies transient cascade states before POST', async () => {
    const el = await createWizard(SIGNAL_GRAPH_SATISFIED);

    const settledGraph = structuredClone(SIGNAL_GRAPH_SATISFIED);
    mockFetchSequence(
      { ok: true, graph: settledGraph },
    );

    const submitPromise = (el as any)._handleCredentialSubmit({ detail: { values: { number: '+447700900001' } } });

    // Transient states should be applied immediately (via cloned goals)
    const readyGoal = (el as any)._graph?.goals.find((g: GoalNode) => g.id === 'ready:signal');
    expect(readyGoal?.status).toBe('re-validating');

    await submitPromise;

    // After reconciliation, states settle to server values
    expect((el as any)._graph?.goals.find((g: GoalNode) => g.id === 'ready:signal')?.status).toBe('pending');
  });

  it('renders step-renderer for setup type active goal', async () => {
    const graph: SetupGraph = {
      connectorId: 'signal', status: 'SETUP_REQUIRED',
      goals: [
        { id: 'signal-cli-installed', label: 'Install signal-cli', status: 'blocked' },
        { id: 'credentials:signal', label: 'Credentials', status: 'pending' },
        { id: 'ready:signal', label: 'Ready', status: 'pending' },
      ],
      activeGoal: {
        id: 'signal-cli-installed', type: 'setup',
        fields: null, providers: null, candidates: null, connectivity: null,
        steps: [
          { id: 'process', label: 'process', status: 'active', uiParams: {} },
          { id: 'manual', label: 'manual', status: 'pending', uiParams: { reason: 'Install signal-cli' } },
        ],
      },
      dependencies: [],
      edges: [{ from: 'signal-cli-installed', to: 'credentials:signal', type: 'lifecycle', label: null }],
    };
    const el = await renderWizard(graph);
    const renderer = el.shadowRoot!.querySelector('setup-step-renderer');
    expect(renderer).toBeTruthy();
  });
});
