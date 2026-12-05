import { LitElement, html, css, nothing } from 'lit';
import { customElement, property, state } from 'lit/decorators.js';
import type { GoalCandidate } from './types.js';

@customElement('setup-candidate-list')
export class SetupCandidateList extends LitElement {
  @property({ attribute: false }) candidates: GoalCandidate[] = [];
  @state() private _expandedManual: string | null = null;

  static override styles = css`
    :host { display: block; }
    .candidate { border: 1px solid var(--setup-border, #e5e7eb); border-radius: 8px; padding: 16px; margin-bottom: 12px; cursor: default; }
    .candidate--available { border-left: 3px solid var(--setup-success, #16a34a); cursor: pointer; }
    .candidate--available:hover { background: var(--setup-bg-hover, #f9fafb); }
    .candidate--unavailable { border-left: 3px solid var(--setup-muted, #9ca3af); opacity: 0.7; }
    .candidate-name { font-weight: 600; font-size: 14px; margin-bottom: 4px; }
    .candidate-desc { font-size: 13px; color: var(--setup-muted, #666); margin-bottom: 8px; }
    .unmet { font-size: 12px; color: var(--setup-danger, #dc2626); margin-bottom: 8px; }
    .unmet-label { font-weight: 500; }
    .manual-form { margin-top: 8px; display: flex; gap: 8px; align-items: center; }
    .manual-form input {
      flex: 1; padding: 8px 12px; border: 1px solid var(--setup-border, #ccc);
      border-radius: 6px; font-size: 14px; font-family: inherit;
    }
    .manual-form input:focus { outline: none; border-color: var(--setup-accent, #2563eb); }
    .manual-form button {
      padding: 8px 16px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 13px; cursor: pointer; white-space: nowrap;
    }
    .provider-pill {
      display: inline-block; padding: 4px 10px; border-radius: 12px; font-size: 12px;
      background: var(--setup-bg-subtle, #f3f4f6); margin-right: 6px; margin-top: 4px; cursor: pointer;
      border: 1px solid var(--setup-border, #e5e7eb);
    }
    .provider-pill:hover { background: var(--setup-accent, #2563eb); color: #fff; border-color: var(--setup-accent, #2563eb); }
    .provider-pill--ready {
      background: var(--setup-success-bg, #f0fdf4); border-color: var(--setup-success, #16a34a);
      color: var(--setup-success, #16a34a); cursor: default;
    }
    .provider-pill--actionable { cursor: pointer; }
    .provider-pill--ready:hover { background: var(--setup-success, #16a34a); color: #fff; border-color: var(--setup-success, #16a34a); }
  `;

  private _selectReadyProvider(goalName: string, connectorId: string) {
    this.dispatchEvent(new CustomEvent('provider-ready', {
      bubbles: true, composed: true,
      detail: { goalName, connectorId },
    }));
  }

  private _selectProvider(goalName: string, connectorId: string) {
    this.dispatchEvent(new CustomEvent('candidate-select', {
      bubbles: true, composed: true,
      detail: { goalName, connectorId },
    }));
  }

  private _toggleManual(goalName: string) {
    this._expandedManual = this._expandedManual === goalName ? null : goalName;
  }

  private _submitManual(e: Event, goalName: string) {
    e.preventDefault();
    const form = e.target as HTMLFormElement;
    const input = form.querySelector('input') as HTMLInputElement;
    if (input?.value.trim()) {
      this.dispatchEvent(new CustomEvent('manual-submit', {
        bubbles: true, composed: true,
        detail: { goalName, value: input.value.trim() },
      }));
    }
  }

  override render() {
    return html`${this.candidates.map(c => html`
      <div class="candidate ${c.available ? 'candidate--available' : 'candidate--unavailable'}"
           @click=${c.available ? () => this._toggleManual(c.goalName) : nothing}>
        <div class="candidate-name">${c.description ?? c.goalName}</div>
        ${!c.available && c.unmetRequires.length > 0 ? html`
          <div class="unmet">
            <span class="unmet-label">Requires:</span> ${c.unmetRequires.join(', ')}
          </div>
        ` : nothing}
        ${c.available && this._expandedManual === c.goalName ? html`
          <form class="manual-form" @click=${(e: Event) => e.stopPropagation()} @submit=${(e: Event) => this._submitManual(e, c.goalName)}>
            <input type="text" placeholder="e.g. +447700900001" required />
            <button type="submit">Use this number</button>
          </form>
        ` : nothing}
        ${c.providers.length > 0 ? html`
          <div>
            ${c.providers.map(p => html`
              <span class="provider-pill ${p.status === 'READY' ? 'provider-pill--ready provider-pill--actionable' : ''}"
                    @click=${(e: Event) => { e.stopPropagation(); p.status === 'READY' ? this._selectReadyProvider(c.goalName, p.connectorId) : this._selectProvider(c.goalName, p.connectorId); }}>
                ${p.status === 'READY' ? '✓ ' : ''}${p.label ?? p.connectorId}${p.status === 'READY' ? ' — Use' : ''}
              </span>
            `)}
          </div>
        ` : nothing}
      </div>
    `)}`;
  }
}
