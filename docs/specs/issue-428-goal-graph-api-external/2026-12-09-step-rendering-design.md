# Setup Wizard UI Step Rendering — Design

**Issue:** casehubio/connectors#427
**Branch:** issue-428-goal-graph-api-external
**Date:** 2026-12-09

## Problem

The setup wizard renders active goal content by type (credentials, capability, connectivity, setup, ready) but the `setup` case is a static message. With the graph API (#428), graph nodes now produce `setup` type active content with `WizardStep` entries from achieve steps — but `WizardStep(id, label, status)` has no params and no component mapping.

The UI needs to render each step type as an interactive component: input forms for `prompt-field`, spinners for `wait-for-sms`, pickers for `select-number`, etc.

## Approach

Enrich `WizardStep` with safe UI params (filtered per step type), create a step renderer dispatcher, and 5 sub-components grouped by interaction pattern.

## Changes

### 1. Enrich WizardStep with UI params

```java
record WizardStep(String id, String label, String status,
                  Map<String, Object> uiParams) {
    public WizardStep(String id, String label, String status) {
        this(id, label, status, Map.of());
    }
}
```

Filtering in `ConnectorLifecycleOperations.buildGraphFromPlanner()` when constructing WizardStep from achieve steps:

| Step type | Exposed params | Hidden |
|-----------|---------------|--------|
| `prompt-field` | `name`, `label`, `placeholder`, `required` | — |
| `credential-input` | `name`, `label`, `provider` | — |
| `wait-for-sms` | `timeout`, `pattern` | `to` |
| `select-number` | `label` | — |
| `request-intervention` | `reason` | — |
| `capability-check` | `capability`, `operation` | — |
| `json-rpc` | — (empty) | `socket`, `method`, `params` |
| `on-failure` | — (empty) | all |

### 2. Step renderer dispatcher

New `setup-step-renderer.ts` — Lit component that maps step type to sub-component:

```typescript
@customElement('setup-step-renderer')
export class SetupStepRenderer extends LitElement {
  @property({ attribute: false }) step: WizardStep | null = null;
  // dispatches to sub-components based on step.id (the step type name)
}
```

Events bubble up for step completion: `CustomEvent('step-complete', { detail: { stepId, values } })`.

### 3. Five sub-components by interaction pattern

| Component file | Renders | Step types |
|---------------|---------|------------|
| `setup-step-prompt.ts` | Labelled input form with submit button | `prompt-field`, `credential-input` |
| `setup-step-wait.ts` | Spinner with countdown timer, auto-advance | `wait-for-sms` |
| `setup-step-picker.ts` | List of options with selection | `select-number` |
| `setup-step-intervention.ts` | Instruction card with reason text and retry button | `request-intervention` |
| `setup-step-auto.ts` | Hidden or pass/fail indicator | `json-rpc`, `capability-check` |

Each component follows the existing Lit patterns in the webui: CSS-in-JS via `static styles`, custom events for user actions, `@property` for data binding.

### 4. Integration in dependency wizard

In `setup-dependency-wizard.ts`, the `setup` case in `_renderActiveContent()` changes from a static message to a step list:

```typescript
case 'setup': {
  const steps = activeGoal.steps ?? [];
  const currentStep = steps.find(s => s.status === 'current' || s.status === 'active');
  return html`
    <div class="step-list">
      ${steps.map(s => html`<div class="step-indicator ...">...</div>`)}
    </div>
    <setup-step-renderer .step=${currentStep}
      @step-complete=${this._handleStepComplete}>
    </setup-step-renderer>
  `;
}
```

### 5. TypeScript type update

```typescript
export interface WizardStep {
  id: string;
  label: string;
  status: string;
  uiParams?: Record<string, unknown>;
}
```

## Testing

1. **WizardStep params filtering test** — Java unit test: build WizardStep from achieve step, verify sensitive params excluded, safe params included
2. **Step renderer dispatch test** — TypeScript unit test: renderer creates correct sub-component for each step type
3. **Prompt step test** — renders input, fires event on submit with values
4. **Wait step test** — renders spinner, shows countdown from timeout param
5. **Picker step test** — renders options list, fires event on selection
6. **Intervention step test** — renders reason text, fires retry event
7. **Auto step test** — renders nothing for json-rpc, renders indicator for capability-check
8. **Integration test** — dependency wizard renders step list when active goal type is setup
9. **Serialization test** — WizardStep with uiParams round-trips through Jackson

## What doesn't change

- `PreFlightExecutor` — still runs steps as batch
- `GoalBackedPreFlight` — still produces flat sequence
- `setup-credential-form.ts` — still handles the credentials active content type
- `setup-candidate-list.ts` — still handles the capability active content type
- `setup-graph.ts` API client — no new endpoints needed

## References

- `setup-dependency-wizard.ts:336-378` — `_renderActiveContent()` dispatch
- `setup-credential-form.ts` — existing Lit component pattern to follow
- `setup-candidate-list.ts` — existing interactive component pattern
- `ConnectorLifecycleOperations.java` — WizardStep construction in buildGraphFromPlanner
- `SetupStatusResult.java:66` — WizardStep record
- `types.ts` — TypeScript WizardStep interface
- casehubio/connectors#428 — graph API (dependency, completed)
- casehubio/connectors#425 — step executor (dependency, completed)
