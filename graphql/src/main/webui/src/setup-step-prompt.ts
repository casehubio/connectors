import { LitElement, html, css } from 'lit';
import { customElement, property, state } from 'lit/decorators.js';

@customElement('setup-step-prompt')
export class SetupStepPrompt extends LitElement {
  @property() name = '';
  @property() label = '';
  @property() placeholder = '';
  @property({ type: Boolean }) required = false;
  @state() private _submitting = false;

  static override styles = css`
    :host { display: block; }
    label { display: block; font-weight: 500; margin-bottom: 4px; font-size: 14px; }
    input {
      width: 100%; box-sizing: border-box; padding: 8px 12px;
      border: 1px solid var(--setup-border, #ccc); border-radius: 6px; font-size: 14px;
    }
    input:focus { outline: none; border-color: var(--setup-accent, #2563eb); box-shadow: 0 0 0 2px rgba(37,99,235,0.15); }
    .required::after { content: ' *'; color: var(--setup-danger, #dc2626); }
    button {
      margin-top: 12px; padding: 10px 20px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 14px; cursor: pointer;
    }
    button:disabled { opacity: 0.5; cursor: not-allowed; }
  `;

  private _handleSubmit(e: Event) {
    e.preventDefault();
    const input = (e.target as HTMLFormElement).querySelector('input') as HTMLInputElement;
    if (!input?.value.trim()) return;
    this._submitting = true;
    this.dispatchEvent(new CustomEvent('step-complete', {
      bubbles: true, composed: true,
      detail: { stepId: this.name, values: { [this.name]: input.value.trim() } },
    }));
  }

  override render() {
    return html`
      <form @submit=${this._handleSubmit}>
        <label class="${this.required ? 'required' : ''}">${this.label || this.name}</label>
        <input name=${this.name} type="text" placeholder=${this.placeholder} ?required=${this.required} />
        <button type="submit" ?disabled=${this._submitting}>${this._submitting ? 'Saving...' : 'Continue'}</button>
      </form>
    `;
  }
}
