import { describe, it, expect, afterEach } from 'vitest';
import type { SetupStatus } from './setup-status.js';

async function renderStatus(type: 'ready' | 'setup', message: string): Promise<SetupStatus> {
  const { SetupStatus: Cls } = await import('./setup-status.js');
  const el = new Cls();
  el.type = type;
  el.message = message;
  document.body.appendChild(el);
  await el.updateComplete;
  return el;
}

describe('SetupStatus', () => {
  afterEach(() => { document.body.innerHTML = ''; });

  it('ready type renders checkmark icon and message', async () => {
    const el = await renderStatus('ready', 'Connector is ready');
    const icon = el.shadowRoot!.querySelector('.icon')!;
    const content = el.shadowRoot!.querySelector('.content')!;
    expect(icon.textContent).toBe('✓');
    expect(content.textContent).toContain('Connector is ready');
  });

  it('setup type renders gear icon and message', async () => {
    const el = await renderStatus('setup', 'Run the setup playbook');
    const icon = el.shadowRoot!.querySelector('.icon')!;
    const content = el.shadowRoot!.querySelector('.content')!;
    expect(icon.textContent).toBe('⚙');
    expect(content.textContent).toContain('Run the setup playbook');
  });
});
