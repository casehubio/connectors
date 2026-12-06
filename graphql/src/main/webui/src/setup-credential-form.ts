import { LitElement, html, css } from 'lit';
import { customElement, property, state } from 'lit/decorators.js';
import type { FormField } from './types.js';

@customElement('setup-credential-form')
export class SetupCredentialForm extends LitElement {
  @property({ attribute: false }) fields: FormField[] = [];
  @state() private _submitting = false;

  resetSubmitting() { this._submitting = false; }

  static override styles = css`
    :host { display: block; }
    .form-group { margin-bottom: 16px; }
    label { display: block; font-weight: 500; margin-bottom: 4px; font-size: 14px; }
    .help { font-size: 12px; color: var(--setup-muted, #666); margin-bottom: 4px; }
    input {
      width: 100%; box-sizing: border-box; padding: 8px 12px;
      border: 1px solid var(--setup-border, #ccc); border-radius: 6px;
      font-size: 14px; font-family: inherit;
    }
    input:focus { outline: none; border-color: var(--setup-accent, #2563eb); box-shadow: 0 0 0 2px rgba(37,99,235,0.15); }
    input:disabled {
      background: var(--setup-bg-subtle, #f9fafb); color: var(--setup-muted, #666);
      cursor: not-allowed;
    }
    .required::after { content: ' *'; color: var(--setup-danger, #dc2626); }
    .source-badge {
      display: inline-block; margin-left: 8px; padding: 1px 8px;
      background: var(--setup-info-bg, #eff6ff); color: var(--setup-info, #2563eb);
      border-radius: 10px; font-size: 11px; font-weight: 500;
    }
    button {
      padding: 10px 20px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 14px; cursor: pointer; font-family: inherit;
    }
    button:hover { opacity: 0.9; }
    button:disabled { opacity: 0.5; cursor: not-allowed; }
  `;

  private _handleSubmit(e: Event) {
    e.preventDefault();
    const form = e.target as HTMLFormElement;
    const data = new FormData(form);
    const values: Record<string, string> = {};
    for (const [key, val] of data.entries()) {
      if (typeof val === 'string' && val.trim()) values[key] = val.trim();
    }
    this._submitting = true;
    this.dispatchEvent(new CustomEvent('credential-submit', {
      bubbles: true, composed: true,
      detail: { values },
    }));
  }

  private _sourceLabel(source: string): string {
    switch (source) {
      case 'config': return 'from config';
      case 'environment': return 'from environment';
      default: return '';
    }
  }

  override render() {
    const hasEditable = this.fields.some(f => !f.readOnly);
    return html`
      <form @submit=${this._handleSubmit}>
        ${this.fields.map(f => html`
          <div class="form-group">
            <label class="${f.required && !f.readOnly ? 'required' : ''}">
              ${f.label}
              ${f.readOnly && f.source ? html`<span class="source-badge">${this._sourceLabel(f.source)}</span>` : ''}
            </label>
            ${f.help ? html`<div class="help">${f.help}</div>` : ''}
            <input
              name=${f.name}
              type=${f.type === 'password' ? 'password' : 'text'}
              ?required=${f.required && !f.readOnly}
              ?disabled=${f.readOnly}
              placeholder=${f.placeholder ?? ''}
              .value=${f.value ?? ''}
            />
          </div>
        `)}
        <button type="submit" ?disabled=${this._submitting}>
          ${this._submitting ? 'Saving...' : hasEditable ? 'Save credentials' : 'Continue'}
        </button>
      </form>
    `;
  }
}
