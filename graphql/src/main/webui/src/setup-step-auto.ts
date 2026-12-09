import { LitElement, html, css } from 'lit';
import { customElement, property } from 'lit/decorators.js';

@customElement('setup-step-auto')
export class SetupStepAuto extends LitElement {
  @property() stepType = '';
  @property() capability = '';
  @property() operation = '';

  static override styles = css`
    :host { display: block; padding: 12px; }
    .auto { display: flex; align-items: center; gap: 8px; font-size: 14px; color: var(--setup-muted, #666); }
    .spinner { width: 16px; height: 16px; border: 2px solid var(--setup-border, #e5e7eb); border-top-color: var(--setup-accent, #2563eb); border-radius: 50%; animation: spin 0.6s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `;

  override render() {
    if (this.stepType === 'capability-check') {
      return html`<div class="auto"><div class="spinner"></div> Checking ${this.capability}${this.operation ? '/' + this.operation : ''}...</div>`;
    }
    return html`<div class="auto"><div class="spinner"></div> Executing...</div>`;
  }
}
