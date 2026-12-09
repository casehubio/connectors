import { LitElement, html, css } from 'lit';
import { customElement, property, state } from 'lit/decorators.js';

@customElement('setup-step-wait')
export class SetupStepWait extends LitElement {
  @property() timeout = '120s';
  @property() pattern = '';
  @state() private _remaining = 0;
  private _timer: ReturnType<typeof setInterval> | null = null;

  static override styles = css`
    :host { display: block; text-align: center; padding: 24px; }
    .spinner { width: 32px; height: 32px; border: 3px solid var(--setup-border, #e5e7eb); border-top-color: var(--setup-accent, #2563eb); border-radius: 50%; animation: spin 0.8s linear infinite; margin: 0 auto 16px; }
    @keyframes spin { to { transform: rotate(360deg); } }
    .countdown { font-size: 24px; font-weight: 600; color: var(--setup-text, #374151); }
    .label { font-size: 14px; color: var(--setup-muted, #666); margin-top: 8px; }
  `;

  override connectedCallback() {
    super.connectedCallback();
    const match = this.timeout.match(/^(\d+)/);
    this._remaining = match ? parseInt(match[1]) : 120;
    this._timer = setInterval(() => {
      this._remaining--;
      if (this._remaining <= 0 && this._timer) {
        clearInterval(this._timer); this._timer = null;
        this.dispatchEvent(new CustomEvent('step-complete', {
          bubbles: true, composed: true,
          detail: { stepId: 'wait-for-sms', values: { expired: true } },
        }));
      }
    }, 1000);
  }

  override disconnectedCallback() {
    super.disconnectedCallback();
    if (this._timer) { clearInterval(this._timer); this._timer = null; }
  }

  override render() {
    const mins = Math.floor(this._remaining / 60);
    const secs = this._remaining % 60;
    return html`
      <div class="spinner"></div>
      <div class="countdown">${mins}:${secs.toString().padStart(2, '0')}</div>
      <div class="label">Waiting for verification code...</div>
    `;
  }
}
