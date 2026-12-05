import { describe, it, expect, afterEach } from 'vitest';
import type { SetupCandidateList } from './setup-candidate-list.js';
import type { GoalCandidate } from './types.js';

const TEST_CANDIDATES: GoalCandidate[] = [
  {
    goalName: 'signal-phone-manual', description: 'Enter a phone number manually',
    available: true, unmetRequires: [], achieveType: 'prompt-field', providers: [],
  },
  {
    goalName: 'signal-phone-from-provider', description: 'Select from a configured SMS provider',
    available: true, unmetRequires: [], achieveType: 'select-number',
    providers: [
      { connectorId: 'numbrrs', label: 'Numbrrs — UK SIM numbers', status: 'READY', setupUrl: '/setup?connector=numbrrs' },
      { connectorId: 'twilio', label: 'Twilio — SMS messaging', status: 'UNCONFIGURED', setupUrl: '/setup?connector=twilio' },
    ],
  },
  {
    goalName: 'signal-phone-blocked', description: 'Requires external service',
    available: false, unmetRequires: ['external-sms-provider'], achieveType: 'select-number', providers: [],
  },
];

async function renderCandidateList(candidates: GoalCandidate[]): Promise<SetupCandidateList> {
  const { SetupCandidateList: Cls } = await import('./setup-candidate-list.js');
  const el = new Cls();
  el.candidates = candidates;
  document.body.appendChild(el);
  await el.updateComplete;
  return el;
}

describe('SetupCandidateList', () => {
  afterEach(() => { document.body.innerHTML = ''; });

  it('renders a card per candidate', async () => {
    const el = await renderCandidateList(TEST_CANDIDATES);
    const cards = el.shadowRoot!.querySelectorAll('.candidate');
    expect(cards).toHaveLength(3);
    expect(cards[0].classList.contains('candidate--available')).toBe(true);
    expect(cards[2].classList.contains('candidate--unavailable')).toBe(true);
  });

  it('unavailable candidate shows unmet requirements', async () => {
    const el = await renderCandidateList(TEST_CANDIDATES);
    const cards = el.shadowRoot!.querySelectorAll('.candidate');
    const unmet = cards[2].querySelector('.unmet');
    expect(unmet).not.toBeNull();
    expect(unmet!.textContent).toContain('external-sms-provider');
  });

  it('clicking available candidate toggles the manual form', async () => {
    const el = await renderCandidateList(TEST_CANDIDATES);
    const cards = el.shadowRoot!.querySelectorAll('.candidate');

    cards[0].dispatchEvent(new Event('click', { bubbles: true }));
    await el.updateComplete;
    let form = el.shadowRoot!.querySelector('.manual-form');
    expect(form).not.toBeNull();

    cards[0].dispatchEvent(new Event('click', { bubbles: true }));
    await el.updateComplete;
    form = el.shadowRoot!.querySelector('.manual-form');
    expect(form).toBeNull();
  });

  it('clicking unavailable candidate does not toggle form', async () => {
    const el = await renderCandidateList(TEST_CANDIDATES);
    const cards = el.shadowRoot!.querySelectorAll('.candidate');

    cards[2].dispatchEvent(new Event('click', { bubbles: true }));
    await el.updateComplete;
    const form = el.shadowRoot!.querySelector('.manual-form');
    expect(form).toBeNull();
  });

  it('manual form submit dispatches manual-submit with goalName and value', async () => {
    const el = await renderCandidateList(TEST_CANDIDATES);
    const eventPromise = new Promise<CustomEvent>(resolve => {
      el.addEventListener('manual-submit', (e) => resolve(e as CustomEvent));
    });

    const cards = el.shadowRoot!.querySelectorAll('.candidate');
    cards[0].dispatchEvent(new Event('click', { bubbles: true }));
    await el.updateComplete;

    const input = el.shadowRoot!.querySelector('.manual-form input') as HTMLInputElement;
    input.value = '+447700900001';
    const form = el.shadowRoot!.querySelector('.manual-form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

    const event = await eventPromise;
    expect(event.detail.goalName).toBe('signal-phone-manual');
    expect(event.detail.value).toBe('+447700900001');
    expect(event.composed).toBe(true);
  });

  it('clicking READY provider pill dispatches provider-ready event', async () => {
    const el = await renderCandidateList(TEST_CANDIDATES);
    const eventPromise = new Promise<CustomEvent>(resolve => {
      el.addEventListener('provider-ready', (e) => resolve(e as CustomEvent));
    });

    const readyPill = el.shadowRoot!.querySelector('.provider-pill--ready') as HTMLElement;
    expect(readyPill).not.toBeNull();
    readyPill.click();

    const event = await eventPromise;
    expect(event.detail.goalName).toBe('signal-phone-from-provider');
    expect(event.detail.connectorId).toBe('numbrrs');
    expect(event.composed).toBe(true);
  });

  it('clicking non-READY provider pill dispatches candidate-select event', async () => {
    const el = await renderCandidateList(TEST_CANDIDATES);
    const eventPromise = new Promise<CustomEvent>(resolve => {
      el.addEventListener('candidate-select', (e) => resolve(e as CustomEvent));
    });

    const pills = el.shadowRoot!.querySelectorAll('.provider-pill');
    const twilioPill = Array.from(pills).find(p => p.textContent!.includes('Twilio')) as HTMLElement;
    expect(twilioPill).not.toBeNull();
    twilioPill.click();

    const event = await eventPromise;
    expect(event.detail.goalName).toBe('signal-phone-from-provider');
    expect(event.detail.connectorId).toBe('twilio');
    expect(event.composed).toBe(true);
  });
});
