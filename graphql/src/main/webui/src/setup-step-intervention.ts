import { LitElement, html, css } from 'lit';
import { customElement, property } from 'lit/decorators.js';

@customElement('setup-step-intervention')
export class SetupStepIntervention extends LitElement {
  @property() reason = '';

  static override styles = css`
    :host { display: block; padding: 16px; background: var(--setup-warning-bg, #fffbeb); border-radius: 8px; border: 1px solid var(--setup-warning, #d97706); }
    .icon { font-size: 20px; margin-bottom: 8px; }
    .reason { font-size: 14px; color: var(--setup-text, #374151); margin-bottom: 12px; }
    button { padding: 8px 16px; background: var(--setup-accent, #2563eb); color: #fff; border: none; border-radius: 6px; font-size: 13px; cursor: pointer; }
  `;

  private _retry() {
    this.dispatchEvent(new CustomEvent('step-retry', { bubbles: true, composed: true }));
  }

  override render() {
    return html`
      <div class="icon">&#9888;</div>
      <div class="reason">${this.reason || 'Manual intervention required'}</div>
      <button @click=${this._retry}>Retry</button>
    `;
  }
}
