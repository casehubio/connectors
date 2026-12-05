import { LitElement, html, css } from 'lit';
import { customElement, property } from 'lit/decorators.js';

@customElement('setup-status')
export class SetupStatus extends LitElement {
  @property() type: 'setup' | 'ready' = 'setup';
  @property() message = '';

  static override styles = css`
    :host { display: block; padding: 16px; border-radius: 8px; }
    :host([type="ready"]) { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    :host([type="setup"]) { background: var(--setup-info-bg, #eff6ff); color: var(--setup-accent, #2563eb); }
    .icon { font-size: 20px; margin-right: 8px; }
    .content { display: flex; align-items: center; font-size: 14px; }
  `;

  override render() {
    const icon = this.type === 'ready' ? '✓' : '⚙';
    return html`<div class="content"><span class="icon">${icon}</span> ${this.message}</div>`;
  }
}
