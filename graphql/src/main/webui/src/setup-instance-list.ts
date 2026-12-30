import { LitElement, html, css, nothing } from 'lit';
import { customElement, property } from 'lit/decorators.js';
import type { InstanceSummary } from './types.js';

@customElement('setup-instance-list')
export class SetupInstanceList extends LitElement {
  @property({ attribute: false }) instances: InstanceSummary[] = [];
  @property() nameFieldLabel = 'Instance';
  @property({ type: Boolean }) showAddForm = false;

  static override styles = css`
    :host { display: block; }
    .header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
    .title { font-size: 14px; font-weight: 600; color: var(--setup-text, #374151); }
    .add-btn {
      padding: 4px 12px; background: var(--setup-accent, #2563eb); color: #fff;
      border: none; border-radius: 6px; font-size: 12px; cursor: pointer; font-family: inherit;
    }
    .add-btn:hover { opacity: 0.9; }
    .instance-row {
      display: flex; align-items: center; gap: 10px; padding: 10px 12px;
      border: 1px solid var(--setup-border, #e5e7eb); border-radius: 6px; margin-bottom: 6px;
    }
    .instance-name { flex: 1; font-size: 14px; font-weight: 500; }
    .status-badge {
      font-size: 11px; padding: 2px 8px; border-radius: 10px; font-weight: 500;
    }
    .status-badge--READY { background: var(--setup-success-bg, #f0fdf4); color: var(--setup-success, #16a34a); }
    .status-badge--UNCONFIGURED { background: var(--setup-warning-bg, #fffbeb); color: var(--setup-warning, #d97706); }
    .status-badge--ERROR { background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); }
    .remove-btn {
      padding: 2px 8px; background: none; border: 1px solid var(--setup-border, #d1d5db);
      border-radius: 4px; font-size: 11px; cursor: pointer; color: var(--setup-muted, #666); font-family: inherit;
    }
    .remove-btn:hover { background: var(--setup-danger-bg, #fef2f2); color: var(--setup-danger, #dc2626); border-color: var(--setup-danger, #dc2626); }
    .empty { font-size: 13px; color: var(--setup-muted, #666); padding: 12px 0; }
  `;

  private _handleAdd() {
    this.dispatchEvent(new CustomEvent('instance-add', { bubbles: true, composed: true }));
  }

  private _handleRemove(name: string) {
    this.dispatchEvent(new CustomEvent('instance-remove', {
      bubbles: true, composed: true,
      detail: { instanceName: name },
    }));
  }

  override render() {
    return html`
      <div class="header">
        <span class="title">${this.nameFieldLabel}s</span>
        <button class="add-btn" @click=${this._handleAdd}>+ Add another</button>
      </div>
      ${this.instances.length === 0
        ? html`<div class="empty">No instances configured yet.</div>`
        : this.instances.map(inst => html`
          <div class="instance-row">
            <span class="instance-name">${inst.name}</span>
            <span class="status-badge status-badge--${inst.status}">${inst.status}</span>
            <button class="remove-btn" @click=${() => this._handleRemove(inst.name)}>Remove</button>
          </div>
        `)}
    `;
  }
}
