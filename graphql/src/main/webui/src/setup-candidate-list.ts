import { LitElement, html, css, nothing } from 'lit';
import { customElement, property } from 'lit/decorators.js';
import type { GoalCandidate } from './types.js';

@customElement('setup-candidate-list')
export class SetupCandidateList extends LitElement {
  @property({ attribute: false }) candidates: GoalCandidate[] = [];

  static override styles = css`
    :host { display: block; }
    .candidate { border: 1px solid var(--setup-border, #e5e7eb); border-radius: 8px; padding: 16px; margin-bottom: 12px; }
    .candidate--available { border-left: 3px solid var(--setup-success, #16a34a); }
    .candidate--unavailable { border-left: 3px solid var(--setup-muted, #9ca3af); opacity: 0.7; }
    .candidate-name { font-weight: 600; font-size: 14px; margin-bottom: 4px; }
    .candidate-desc { font-size: 13px; color: var(--setup-muted, #666); margin-bottom: 8px; }
    .unmet { font-size: 12px; color: var(--setup-danger, #dc2626); margin-bottom: 8px; }
    .unmet-label { font-weight: 500; }
    .provider-pill {
      display: inline-block; padding: 4px 10px; border-radius: 12px; font-size: 12px;
      background: var(--setup-bg-subtle, #f3f4f6); margin-right: 6px; margin-top: 4px; cursor: pointer;
      border: 1px solid var(--setup-border, #e5e7eb);
    }
    .provider-pill:hover { background: var(--setup-accent, #2563eb); color: #fff; border-color: var(--setup-accent, #2563eb); }
  `;

  private _selectProvider(goalName: string, connectorId: string) {
    this.dispatchEvent(new CustomEvent('candidate-select', {
      bubbles: true, composed: true,
      detail: { goalName, connectorId },
    }));
  }

  override render() {
    return html`${this.candidates.map(c => html`
      <div class="candidate ${c.available ? 'candidate--available' : 'candidate--unavailable'}">
        <div class="candidate-name">${c.description ?? c.goalName}</div>
        ${!c.available && c.unmetRequires.length > 0 ? html`
          <div class="unmet">
            <span class="unmet-label">Requires:</span> ${c.unmetRequires.join(', ')}
          </div>
        ` : nothing}
        ${c.providers.length > 0 ? html`
          <div>
            ${c.providers.map(p => html`
              <span class="provider-pill" @click=${() => this._selectProvider(c.goalName, p.connectorId)}>
                ${p.label ?? p.connectorId} (${p.status})
              </span>
            `)}
          </div>
        ` : nothing}
      </div>
    `)}`;
  }
}
