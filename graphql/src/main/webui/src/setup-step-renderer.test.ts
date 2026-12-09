import { describe, it, expect, afterEach } from 'vitest';
import type { WizardStep } from './types.js';

async function renderStep(step: WizardStep) {
  const { SetupStepRenderer } = await import('./setup-step-renderer.js');
  const el = new SetupStepRenderer();
  el.step = step;
  document.body.appendChild(el);
  await el.updateComplete;
  return el;
}

describe('SetupStepRenderer', () => {
  afterEach(() => { document.body.innerHTML = ''; });

  it('renders prompt component for prompt-field step', async () => {
    const el = await renderStep({ id: 'prompt-field', label: 'Enter number', status: 'active',
      uiParams: { name: 'number', label: 'Phone number', placeholder: '+44...' } });
    const prompt = el.shadowRoot!.querySelector('setup-step-prompt');
    expect(prompt).toBeTruthy();
  });

  it('renders wait component for wait-for-sms step', async () => {
    const el = await renderStep({ id: 'wait-for-sms', label: 'Wait for code', status: 'active',
      uiParams: { timeout: '120s', pattern: '\\d{3}-\\d{3}' } });
    const wait = el.shadowRoot!.querySelector('setup-step-wait');
    expect(wait).toBeTruthy();
  });

  it('renders picker component for select-number step', async () => {
    const el = await renderStep({ id: 'select-number', label: 'Pick number', status: 'active',
      uiParams: { label: 'Available numbers' } });
    const picker = el.shadowRoot!.querySelector('setup-step-picker');
    expect(picker).toBeTruthy();
  });

  it('passes options to picker component for select-number step', async () => {
    const el = await renderStep({ id: 'select-number', label: 'Pick number', status: 'active',
      uiParams: { label: 'Choose a number', options: ['+447700900001', '+447700900002'] } });
    const picker = el.shadowRoot!.querySelector('setup-step-picker') as any;
    expect(picker).toBeTruthy();
    expect(picker.options).toEqual(['+447700900001', '+447700900002']);
  });

  it('renders intervention component for request-intervention step', async () => {
    const el = await renderStep({ id: 'request-intervention', label: 'Manual step', status: 'active',
      uiParams: { reason: 'CAPTCHA required' } });
    const intervention = el.shadowRoot!.querySelector('setup-step-intervention');
    expect(intervention).toBeTruthy();
  });

  it('renders auto component for json-rpc step', async () => {
    const el = await renderStep({ id: 'json-rpc', label: 'Register', status: 'active', uiParams: {} });
    const auto = el.shadowRoot!.querySelector('setup-step-auto');
    expect(auto).toBeTruthy();
  });

  it('renders auto component for capability-check step', async () => {
    const el = await renderStep({ id: 'capability-check', label: 'Check SMS', status: 'active',
      uiParams: { capability: 'sms', operation: 'receive' } });
    const auto = el.shadowRoot!.querySelector('setup-step-auto');
    expect(auto).toBeTruthy();
  });

  it('renders nothing for pending step', async () => {
    const el = await renderStep({ id: 'prompt-field', label: 'Enter number', status: 'pending', uiParams: {} });
    const content = el.shadowRoot!.querySelector('setup-step-prompt');
    expect(content).toBeFalsy();
  });
});
