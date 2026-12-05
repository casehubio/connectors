import { describe, it, expect } from 'vitest';

describe('SetupCredentialForm', () => {
  it('exports the class', async () => {
    const { SetupCredentialForm } = await import('./setup-credential-form.js');
    expect(SetupCredentialForm).toBeDefined();
    expect(SetupCredentialForm.name).toBe('SetupCredentialForm');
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
