import { LitElement, html, css, nothing } from 'lit';
import { customElement, property, state } from 'lit/decorators.js';
import type { SetupGraph, DependencyNode, GoalNode, ActiveGoalContent } from './types.js';
import { fetchSetupGraph, submitCredentialsFor, deleteCredential } from './setup-graph.js';
import './setup-credential-form.js';
import type { SetupCredentialForm } from './setup-credential-form.js';
import './setup-candidate-list.js';
import './setup-status.js';

interface AncestorEntry {
  connectorId: string;
  status: string;
  goals: GoalNode[];
  dependencies: DependencyNode[];
}

@customElement('setup-dependency-wizard')
export class SetupDependencyWizard extends LitElement {
  @property({ attribute: 'connector-id' }) connectorId = '';
  @state() private _graph: SetupGraph | null = null;
  @state() private _activeConnectorId = '';
  @state() private _ancestorStack: AncestorEntry[] = [];
  @state() private _selectedGoalId: string | null = null;
  @state() private _loading = true;
  @state() private _error = '';

  static override styles = css`
    :host { display: block; font-family: system-ui, -apple-system, sans-serif; }

    .loading { text-align: center; padding: 32px; color: var(--setup-muted, #666); }
    .error { padding: 16px; background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); border-radius: 8px; }

    .collapsed-row {
      display: flex; align-items: center; gap: 8px; padding: 12px 16px;
      background: var(--setup-bg-subtle, #f9fafb); border: 1px solid var(--setup-border, #e5e7eb);
      border-radius: 8px; margin-bottom: 8px; cursor: pointer; font-size: 14px;
      transition: background 0.15s;
    }
    .collapsed-row:hover { background: var(--setup-bg-hover, #f3f4f6); }
    .collapse-icon { color: var(--setup-muted, #9ca3af); font-size: 12px; }
    .connector-name { font-weight: 600; }
    .connector-summary { color: var(--setup-muted, #666); }
    .dep-badges { margin-left: 12px; display: flex; gap: 4px; }
    .dep-badge {
      display: inline-block; padding: 2px 8px; border-radius: 10px; font-size: 11px; font-weight: 500;
    }
    .dep-badge--setup { background: var(--setup-warning-bg, #fffbeb); color: var(--setup-warning, #d97706); }
    .dep-badge--ready { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }

    .active-panel { border: 1px solid var(--setup-border, #e5e7eb); border-radius: 8px; padding: 20px; }
    .active-header { font-size: 18px; font-weight: 600; margin-bottom: 16px; }

    .goal-sidebar { display: flex; gap: 24px; }
    .sidebar { width: 200px; flex-shrink: 0; }
    .sidebar-step {
      display: flex; align-items: center; gap: 8px; padding: 6px 0; font-size: 13px;
    }
    .sidebar-step--clickable { cursor: pointer; }
    .sidebar-step--clickable:hover .step-label { color: var(--setup-accent, #2563eb); }
    .sidebar-step--selected { background: var(--setup-bg-hover, #f3f4f6); border-radius: 4px; padding: 6px 8px; margin: 0 -8px; }
    .dot { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; }
    .dot--satisfied { background: var(--setup-success, #16a34a); }
    .dot--active { background: var(--setup-accent, #2563eb); }
    .dot--blocked { background: var(--setup-danger, #dc2626); }
    .dot--pending { background: var(--setup-muted, #d1d5db); }
    .dot--error { background: var(--setup-danger, #dc2626); }
    .step-label { color: var(--setup-text, #374151); }
    .step-label--muted { color: var(--setup-muted, #9ca3af); }
    .content { flex: 1; min-width: 0; }

    .connectivity-check { display: flex; align-items: center; gap: 12px; padding: 16px; border-radius: 8px; }
    .connectivity-icon { font-size: 20px; font-weight: 700; width: 32px; height: 32px; display: flex; align-items: center; justify-content: center; border-radius: 50%; }
    .connectivity--ok { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    .connectivity--error { background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); }
    .connectivity-message { flex: 1; font-size: 14px; }

    .satisfied-summary { padding: 16px; border-radius: 8px; background: var(--setup-success-bg, #f0fdf4); }
    .satisfied-summary .summary-label { font-size: 13px; color: var(--setup-muted, #666); margin-bottom: 4px; }
    .satisfied-summary .summary-value { font-size: 16px; font-weight: 500; color: var(--setup-success, #16a34a); margin-bottom: 12px; }
    .change-btn {
      padding: 6px 14px; background: none; border: 1px solid var(--setup-border, #d1d5db);
      border-radius: 6px; font-size: 13px; cursor: pointer; color: var(--setup-text, #374151); font-family: inherit;
    }
    .change-btn:hover { background: var(--setup-bg-hover, #f3f4f6); }
  `;

  override connectedCallback(): void {
    super.connectedCallback();
    this._loadGraph();
  }

  private async _loadGraph() {
    try {
      this._loading = true;
      this._error = '';
      this._graph = await fetchSetupGraph(this.connectorId);
      this._activeConnectorId = this.connectorId;
      this._ancestorStack = [];
    } catch (e) {
      this._error = e instanceof Error ? e.message : 'Failed to load setup status';
    } finally {
      this._loading = false;
    }
  }

  private _findNode(connectorId: string): { goals: GoalNode[]; activeGoal: ActiveGoalContent | null; status: string; dependencies: DependencyNode[] } | null {
    if (!this._graph) return null;
    if (connectorId === this._graph.connectorId) return this._graph;
    return this._findInDeps(this._graph.dependencies, connectorId);
  }

  private _findInDeps(deps: DependencyNode[], connectorId: string): DependencyNode | null {
    for (const dep of deps) {
      if (dep.connectorId === connectorId) return dep;
      const found = this._findInDeps(dep.dependencies, connectorId);
      if (found) return found;
    }
    return null;
  }

  private _expandTo(connectorId: string) {
    const idx = this._ancestorStack.findIndex(a => a.connectorId === connectorId);
    if (idx >= 0) {
      this._ancestorStack = this._ancestorStack.slice(0, idx);
      this._activeConnectorId = connectorId;
    }
  }

  private async _drillInto(connectorId: string) {
    const current = this._findNode(this._activeConnectorId);
    if (!current) return;

    this._ancestorStack = [...this._ancestorStack, {
      connectorId: this._activeConnectorId,
      status: current.status,
      goals: current.goals,
      dependencies: current.dependencies,
    }];

    if (!this._findNode(connectorId)) {
      const providerGraph = await fetchSetupGraph(connectorId);
      if (this._graph) {
        this._graph = { ...this._graph, dependencies: [...this._graph.dependencies, {
          connectorId: providerGraph.connectorId,
          reason: 'provider',
          status: providerGraph.status,
          goals: providerGraph.goals,
          activeGoal: providerGraph.activeGoal,
          dependencies: providerGraph.dependencies,
        }]};
      }
    }

    this._activeConnectorId = connectorId;
  }

  private async _handleCredentialSubmit(e: CustomEvent) {
    const { values } = e.detail;
    try {
      await submitCredentialsFor(this._activeConnectorId, values);
      this._graph = await fetchSetupGraph(this.connectorId);
      this._activeConnectorId = this.connectorId;
      this._ancestorStack = [];
      this._selectedGoalId = null;
    } catch {
      const form = this.renderRoot.querySelector('setup-credential-form') as SetupCredentialForm | null;
      if (form) form.resetSubmitting();
    }
  }

  private async _handleManualSubmit(e: CustomEvent) {
    const { goalName, value } = e.detail;
    try {
      await submitCredentialsFor(this._activeConnectorId, { number: value });
      this._graph = await fetchSetupGraph(this.connectorId);
      this._activeConnectorId = this.connectorId;
      this._ancestorStack = [];
      this._selectedGoalId = null;
    } catch {
      // keep current state
    }
  }

  private async _handleProviderReady(_goalName: string, connectorId: string) {
    try {
      await submitCredentialsFor(this._activeConnectorId, { number: `via:${connectorId}`, provider: connectorId });
      this._graph = await fetchSetupGraph(this.connectorId);
      this._activeConnectorId = this.connectorId;
      this._ancestorStack = [];
      this._selectedGoalId = null;
    } catch {
      // keep current state
    }
  }

  private _handleProviderReadyEvent(e: CustomEvent) {
    const { goalName, connectorId } = e.detail;
    this._handleProviderReady(goalName, connectorId);
  }

  private _handleCandidateSelect(e: CustomEvent) {
    const { connectorId } = e.detail;
    this._drillInto(connectorId);
  }

  private _statusSummary(status: string): string {
    switch (status) {
      case 'READY': return 'configured';
      case 'SETUP_REQUIRED': return 'needs setup';
      case 'ERROR': return 'error';
      default: return status;
    }
  }

  private _renderCollapsedRow(entry: AncestorEntry) {
    return html`
      <div class="collapsed-row" @click=${() => this._expandTo(entry.connectorId)}>
        <span class="collapse-icon">▸</span>
        <span class="connector-name">${entry.connectorId}</span>
        <span class="connector-summary">— ${this._statusSummary(entry.status)}</span>
        <span class="dep-badges">
          ${entry.dependencies.map(d => html`
            <span class="dep-badge ${d.status === 'READY' ? 'dep-badge--ready' : 'dep-badge--setup'}">
              ${d.connectorId}
            </span>
          `)}
        </span>
      </div>
    `;
  }

  private _handleGoalClick(goalId: string) {
    this._selectedGoalId = goalId;
  }

  private _renderGoalSidebar(goals: GoalNode[]) {
    const clickable = (g: GoalNode) => g.status === 'satisfied' || g.status === 'active';
    const selectedId = this._selectedGoalId;
    return html`
      <nav class="sidebar" aria-label="Goal steps">
        ${goals.map(g => html`
          <div class="sidebar-step ${clickable(g) ? 'sidebar-step--clickable' : ''} ${selectedId === g.id ? 'sidebar-step--selected' : ''}"
               @click=${clickable(g) ? () => this._handleGoalClick(g.id) : nothing}>
            <span class="dot dot--${g.status}"></span>
            <span class="step-label ${g.status === 'pending' || g.status === 'blocked' ? 'step-label--muted' : ''}">${g.label}</span>
          </div>
        `)}
      </nav>
    `;
  }

  private _renderActiveContent(activeGoal: ActiveGoalContent | null) {
    if (!activeGoal) return html`<setup-status type="ready" message="All goals satisfied"></setup-status>`;

    switch (activeGoal.type) {
      case 'credentials':
        return html`<setup-credential-form
          .fields=${activeGoal.fields ?? []}
          @credential-submit=${this._handleCredentialSubmit}
        ></setup-credential-form>`;
      case 'capability':
        if (activeGoal.candidates && activeGoal.candidates.length > 0) {
          return html`<setup-candidate-list
            .candidates=${activeGoal.candidates}
            @candidate-select=${this._handleCandidateSelect}
            @manual-submit=${this._handleManualSubmit}
            @provider-ready=${this._handleProviderReadyEvent}
          ></setup-candidate-list>`;
        }
        return html`<div>Waiting for a provider to be configured...</div>`;
      case 'connectivity': {
        const conn = activeGoal.connectivity;
        if (!conn) return nothing;
        const isOk = conn.status === 'connected';
        return html`
          <div class="connectivity-check">
            <div class="connectivity-icon ${isOk ? 'connectivity--ok' : 'connectivity--error'}">
              ${isOk ? '✓' : '✗'}
            </div>
            <div class="connectivity-message">${conn.message}</div>
            ${conn.retryable ? html`
              <button class="change-btn" @click=${() => this._loadGraph()}>Retry</button>
            ` : ''}
          </div>
        `;
      }
      case 'setup':
        return html`<setup-status type="setup" message="Run the setup playbook to complete configuration"></setup-status>`;
      case 'ready':
        return html`<setup-status type="ready" message="Connector is ready"></setup-status>`;
      default:
        return nothing;
    }
  }

  private _renderSatisfiedSummary(goal: GoalNode) {
    return html`
      <div class="satisfied-summary">
        <div class="summary-label">${goal.label}</div>
        <div class="summary-value">✓ ${goal.description || 'Configured'}</div>
        <button class="change-btn" @click=${() => this._handleChangeGoal(goal.id)}>Change</button>
      </div>
    `;
  }

  private async _handleChangeGoal(goalId: string) {
    const active = this._findNode(this._activeConnectorId);
    if (!active) return;
    const goal = active.goals.find(g => g.id === goalId);
    if (!goal) return;
    if (goalId.startsWith('capability:')) {
      for (const probe of (active as any)._satisfiedWhenProbes ?? []) {
        if (probe.field) await deleteCredential(this._activeConnectorId, probe.field);
      }
      const capKey = goalId.substring('capability:'.length);
      await deleteCredential(this._activeConnectorId, capKey.includes('number') ? 'number' : capKey);
    }
    this._graph = await fetchSetupGraph(this.connectorId);
    this._selectedGoalId = null;
  }

  private _buildContentForGoal(goalId: string, node: { goals: GoalNode[]; activeGoal: ActiveGoalContent | null }): ActiveGoalContent | null {
    const goal = node.goals.find(g => g.id === goalId);
    if (!goal) return null;
    if (goalId === node.activeGoal?.id) return node.activeGoal;
    if (goal.status === 'satisfied') {
      if (goalId.startsWith('credentials:')) {
        return node.activeGoal?.type === 'credentials' ? node.activeGoal
            : { id: goalId, type: 'credentials', fields: [], providers: null, candidates: null, steps: null };
      }
    }
    return null;
  }

  override render() {
    if (this._loading) return html`<div class="loading">Loading setup status...</div>`;
    if (this._error) return html`<div class="error">${this._error}</div>`;
    if (!this._graph) return nothing;

    const active = this._findNode(this._activeConnectorId);
    if (!active) return html`<div class="error">Connector not found in graph</div>`;

    const isOverride = !!(this._selectedGoalId && this._selectedGoalId !== active.activeGoal?.id);
    const displayGoal = isOverride
        ? this._buildContentForGoal(this._selectedGoalId!, active)
        : active.activeGoal;
    const selectedGoalNode = isOverride && !displayGoal
        ? active.goals.find(g => g.id === this._selectedGoalId)
        : null;

    return html`
      ${this._ancestorStack.map(a => this._renderCollapsedRow(a))}
      <div class="active-panel">
        <div class="active-header">${this._activeConnectorId}</div>
        <div class="goal-sidebar">
          ${this._renderGoalSidebar(active.goals)}
          <div class="content">
            ${selectedGoalNode
                ? this._renderSatisfiedSummary(selectedGoalNode)
                : this._renderActiveContent(displayGoal)}
          </div>
        </div>
      </div>
    `;
  }
}
