import { describe, it, expect, vi } from 'vitest';
import './setup-instance-list.js';
import type { SetupInstanceList } from './setup-instance-list.js';

function createElement(instances: { name: string; status: string }[], label = 'Phone number'): SetupInstanceList {
  const el = document.createElement('setup-instance-list') as SetupInstanceList;
  el.instances = instances;
  el.nameFieldLabel = label;
  document.body.appendChild(el);
  return el;
}

describe('SetupInstanceList', () => {
  it('renders instance rows', async () => {
    const el = createElement([
      { name: '+447700900001', status: 'READY' },
      { name: '+447700900002', status: 'UNCONFIGURED' },
    ]);
    await el.updateComplete;

    const rows = el.shadowRoot!.querySelectorAll('.instance-row');
    expect(rows.length).toBe(2);

    const names = Array.from(rows).map(r => r.querySelector('.instance-name')!.textContent);
    expect(names).toEqual(['+447700900001', '+447700900002']);

    el.remove();
  });

  it('shows status badges', async () => {
    const el = createElement([{ name: 'test', status: 'READY' }]);
    await el.updateComplete;

    const badge = el.shadowRoot!.querySelector('.status-badge')!;
    expect(badge.textContent).toBe('READY');
    expect(badge.classList.contains('status-badge--READY')).toBe(true);

    el.remove();
  });

  it('shows empty message when no instances', async () => {
    const el = createElement([]);
    await el.updateComplete;

    const empty = el.shadowRoot!.querySelector('.empty')!;
    expect(empty.textContent).toContain('No instances');
    expect(el.shadowRoot!.querySelectorAll('.instance-row').length).toBe(0);

    el.remove();
  });

  it('dispatches instance-add on add button click', async () => {
    const el = createElement([{ name: 'test', status: 'READY' }]);
    await el.updateComplete;

    const handler = vi.fn();
    el.addEventListener('instance-add', handler);

    const addBtn = el.shadowRoot!.querySelector('.add-btn') as HTMLButtonElement;
    addBtn.click();

    expect(handler).toHaveBeenCalledOnce();

    el.remove();
  });

  it('dispatches instance-remove with instance name', async () => {
    const el = createElement([{ name: '+447700900001', status: 'READY' }]);
    await el.updateComplete;

    const handler = vi.fn();
    el.addEventListener('instance-remove', handler);

    const removeBtn = el.shadowRoot!.querySelector('.remove-btn') as HTMLButtonElement;
    removeBtn.click();

    expect(handler).toHaveBeenCalledOnce();
    expect(handler.mock.calls[0][0].detail.instanceName).toBe('+447700900001');

    el.remove();
  });

  it('uses nameFieldLabel in header', async () => {
    const el = createElement([], 'Signal phone number');
    await el.updateComplete;

    const title = el.shadowRoot!.querySelector('.title')!;
    expect(title.textContent).toContain('Signal phone number');

    el.remove();
  });
});
