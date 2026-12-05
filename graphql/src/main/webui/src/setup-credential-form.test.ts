import { describe, it, expect, afterEach } from 'vitest';
import type { SetupCredentialForm } from './setup-credential-form.js';
import type { FormField } from './types.js';

const TEST_FIELDS: FormField[] = [
  { name: 'api-key', label: 'API Key', type: 'password', required: true, help: 'Your API key from the dashboard', placeholder: 'sk-...', value: null },
  { name: 'region', label: 'Region', type: 'text', required: false, help: null, placeholder: 'us-east-1', value: 'eu-west-1' },
];

async function renderCredentialForm(fields: FormField[]): Promise<SetupCredentialForm> {
  const { SetupCredentialForm: Cls } = await import('./setup-credential-form.js');
  const el = new Cls();
  el.fields = fields;
  document.body.appendChild(el);
  await el.updateComplete;
  return el;
}

describe('SetupCredentialForm', () => {
  afterEach(() => { document.body.innerHTML = ''; });

  it('exports the class', async () => {
    const { SetupCredentialForm } = await import('./setup-credential-form.js');
    expect(SetupCredentialForm).toBeDefined();
    expect(SetupCredentialForm.name).toBe('SetupCredentialForm');
  });

  it('renders an input for each field', async () => {
    const el = await renderCredentialForm(TEST_FIELDS);
    const inputs = el.shadowRoot!.querySelectorAll('input');
    expect(inputs).toHaveLength(2);
    expect(inputs[0].name).toBe('api-key');
    expect(inputs[0].type).toBe('password');
    expect(inputs[0].required).toBe(true);
    expect(inputs[0].placeholder).toBe('sk-...');
    expect(inputs[1].name).toBe('region');
    expect(inputs[1].type).toBe('text');
    expect(inputs[1].required).toBe(false);
    expect(inputs[1].value).toBe('eu-west-1');
  });

  it('renders help text when field has help', async () => {
    const el = await renderCredentialForm(TEST_FIELDS);
    const helpDivs = el.shadowRoot!.querySelectorAll('.help');
    expect(helpDivs).toHaveLength(1);
    expect(helpDivs[0].textContent).toBe('Your API key from the dashboard');
  });

  it('marks required field labels', async () => {
    const el = await renderCredentialForm(TEST_FIELDS);
    const labels = el.shadowRoot!.querySelectorAll('label');
    expect(labels[0].classList.contains('required')).toBe(true);
    expect(labels[1].classList.contains('required')).toBe(false);
  });

  it('submit dispatches credential-submit with values from inputs', async () => {
    const el = await renderCredentialForm(TEST_FIELDS);
    const eventPromise = new Promise<CustomEvent>(resolve => {
      el.addEventListener('credential-submit', (e) => resolve(e as CustomEvent));
    });

    const inputs = el.shadowRoot!.querySelectorAll('input');
    inputs[0].value = 'my-secret-key';
    inputs[0].dispatchEvent(new Event('input', { bubbles: true }));

    const form = el.shadowRoot!.querySelector('form')!;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

    const event = await eventPromise;
    expect(event.detail.values).toHaveProperty('api-key', 'my-secret-key');
    expect(event.detail.values).toHaveProperty('region', 'eu-west-1');
    expect(event.bubbles).toBe(true);
    expect(event.composed).toBe(true);
  });

  it('resetSubmitting re-enables the submit button', async () => {
    const el = await renderCredentialForm(TEST_FIELDS);

    const form = el.shadowRoot!.querySelector('form')!;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    await el.updateComplete;

    const button = el.shadowRoot!.querySelector('button')!;
    expect(button.disabled).toBe(true);
    expect(button.textContent!.trim()).toBe('Saving...');

    el.resetSubmitting();
    await el.updateComplete;

    expect(button.disabled).toBe(false);
    expect(button.textContent!.trim()).toBe('Save credentials');
  });
});

describe('SetupCandidateList', () => {
  it('exports the class', async () => {
    const { SetupCandidateList } = await import('./setup-candidate-list.js');
    expect(SetupCandidateList).toBeDefined();
    expect(SetupCandidateList.name).toBe('SetupCandidateList');
  });
});

describe('SetupStatus', () => {
  it('exports the class', async () => {
    const { SetupStatus } = await import('./setup-status.js');
    expect(SetupStatus).toBeDefined();
    expect(SetupStatus.name).toBe('SetupStatus');
  });
});
