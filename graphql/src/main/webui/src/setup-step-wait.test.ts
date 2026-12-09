import { describe, it, expect, afterEach, vi } from 'vitest';

async function createWait(timeout = '3s') {
  const { SetupStepWait } = await import('./setup-step-wait.js');
  const el = new SetupStepWait();
  el.timeout = timeout;
  document.body.appendChild(el);
  await el.updateComplete;
  return el;
}

describe('SetupStepWait', () => {
  afterEach(() => { document.body.innerHTML = ''; vi.restoreAllMocks(); });

  it('dispatches step-complete when countdown expires', async () => {
    vi.useFakeTimers();
    const el = await createWait('2s');
    const events: CustomEvent[] = [];
    el.addEventListener('step-complete', ((e: CustomEvent) => events.push(e)) as EventListener);

    vi.advanceTimersByTime(2000);
    await el.updateComplete;

    expect(events).toHaveLength(1);
    expect(events[0].detail.stepId).toBe('wait-for-sms');
    expect(events[0].detail.values.expired).toBe(true);
    vi.useRealTimers();
  });

  it('does not dispatch step-complete before countdown expires', async () => {
    vi.useFakeTimers();
    const el = await createWait('5s');
    const events: CustomEvent[] = [];
    el.addEventListener('step-complete', ((e: CustomEvent) => events.push(e)) as EventListener);

    vi.advanceTimersByTime(3000);
    await el.updateComplete;

    expect(events).toHaveLength(0);
    vi.useRealTimers();
  });
});
