import { LitElement, html, css, nothing } from 'lit';
import { customElement, property } from 'lit/decorators.js';
import type { WizardStep } from './types.js';
import './setup-step-prompt.js';
import './setup-step-wait.js';
import './setup-step-picker.js';
import './setup-step-intervention.js';
import './setup-step-auto.js';

@customElement('setup-step-renderer')
export class SetupStepRenderer extends LitElement {
  @property({ attribute: false }) step: WizardStep | null = null;

  static override styles = css`
    :host { display: block; }
  `;

  override render() {
    if (!this.step || this.step.status === 'pending' || this.step.status === 'completed') return nothing;
    const p = this.step.uiParams ?? {};
    switch (this.step.id) {
      case 'prompt-field':
      case 'credential-input':
        return html`<setup-step-prompt
          name=${(p.name as string) ?? ''} label=${(p.label as string) ?? ''}
          placeholder=${(p.placeholder as string) ?? ''} ?required=${!!p.required}>
        </setup-step-prompt>`;
      case 'wait-for-sms':
        return html`<setup-step-wait
          timeout=${(p.timeout as string) ?? '120s'} pattern=${(p.pattern as string) ?? ''}>
        </setup-step-wait>`;
      case 'select-number':
        return html`<setup-step-picker label=${(p.label as string) ?? ''} .options=${(p.options as string[]) ?? []}></setup-step-picker>`;
      case 'request-intervention':
        return html`<setup-step-intervention reason=${(p.reason as string) ?? ''}></setup-step-intervention>`;
      case 'json-rpc':
      case 'capability-check':
        return html`<setup-step-auto stepType=${this.step.id}
          capability=${(p.capability as string) ?? ''} operation=${(p.operation as string) ?? ''}>
        </setup-step-auto>`;
      default:
        return html`<setup-step-auto stepType=${this.step.id}></setup-step-auto>`;
    }
  }
}
