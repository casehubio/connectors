import { describe, it, expect } from 'vitest';

describe('SetupDependencyWizard', () => {
  it('exports the class', async () => {
    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    expect(SetupDependencyWizard).toBeDefined();
    expect(SetupDependencyWizard.name).toBe('SetupDependencyWizard');
  });

  it('has connector-id as an observed attribute', async () => {
    const { SetupDependencyWizard } = await import('./setup-dependency-wizard.js');
    expect(SetupDependencyWizard.observedAttributes).toContain('connector-id');
  });
});
