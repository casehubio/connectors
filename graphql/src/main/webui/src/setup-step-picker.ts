import { LitElement, html, css } from 'lit';
import { customElement, property } from 'lit/decorators.js';

@customElement('setup-step-picker')
export class SetupStepPicker extends LitElement {
  @property() label = '';
  @property({ attribute: false }) options: string[] = [];

  static override styles = css`
    :host { display: block; }
    .label { font-weight: 500; font-size: 14px; margin-bottom: 8px; }
    .option { padding: 12px 16px; border: 1px solid var(--setup-border, #e5e7eb); border-radius: 8px; margin-bottom: 8px; cursor: pointer; font-size: 14px; }
    .option:hover { background: var(--setup-bg-hover, #f9fafb); border-color: var(--setup-accent, #2563eb); }
  `;

  private _select(value: string) {
    this.dispatchEvent(new CustomEvent('step-complete', {
      bubbles: true, composed: true,
      detail: { stepId: 'select-number', values: { number: value } },
    }));
  }

  override render() {
    return html`
      <div class="label">${this.label || 'Select an option'}</div>
      ${this.options.map(opt => html`<div class="option" @click=${() => this._select(opt)}>${opt}</div>`)}
    `;
  }
}
