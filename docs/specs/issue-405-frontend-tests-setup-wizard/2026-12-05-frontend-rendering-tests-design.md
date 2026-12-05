# Frontend Rendering Tests for Setup Wizard Components

## Summary

Add happy-dom rendering tests to the setup wizard Lit components. The existing 21 state machine tests in `setup-dependency-wizard.test.ts` call methods directly on class instances without rendering to DOM. The 3 export-existence tests in `setup-credential-form.test.ts` verify imports only. This work adds tests that render components into a real DOM, query shadow DOM, dispatch user events, and verify custom events fire with correct detail shapes.

## Scope

Five test areas, all within `graphql/src/main/webui/src/`:

### 1. Credential form submission event detail shape

**Component:** `setup-credential-form.ts`
**File:** `setup-credential-form.test.ts` (replace export-only tests)

- Render `<setup-credential-form>` with `.fields` property set
- Verify form inputs render for each field (text and password types)
- Fill inputs, submit form, assert `credential-submit` event carries `{ values: { fieldName: inputValue } }`
- Verify required fields render with required attribute
- Verify placeholder and help text render

### 2. Error recovery: resetSubmitting

**Component:** `setup-credential-form.ts`
**File:** `setup-credential-form.test.ts`

- Submit form → button shows "Saving..." and is disabled
- Call `resetSubmitting()` → button re-enabled, text reverts to "Save credentials"

### 3. Candidate list selection events

**Component:** `setup-candidate-list.ts`
**File:** `setup-candidate-list.test.ts` (new)

- Render with candidates array
- Click available candidate → toggles expanded manual form
- Submit manual form → `manual-submit` event carries `{ goalName, value }`
- Click READY provider pill → `provider-ready` event carries `{ goalName, connectorId }`
- Click non-READY provider pill → `candidate-select` event carries `{ goalName, connectorId }`
- Unavailable candidates render unmet requirements, don't respond to clicks

### 4. Status rendering variants

**Component:** `setup-status.ts`
**File:** `setup-status.test.ts` (new, replaces export test in credential-form file)

- Render with `type="ready"` → shows checkmark icon and message
- Render with `type="setup"` → shows gear icon and message

### 5. Accordion drill-in/out in rendered DOM

**Component:** `setup-dependency-wizard.ts`
**File:** `setup-dependency-wizard.test.ts` (add rendering tests alongside existing method-call tests)

- Render wizard with dependency graph → verify active panel shows root connector
- Drill into dependency → verify collapsed row appears for ancestor, active panel shows dependency
- Click collapsed row → ancestor stack pops, active panel returns to parent

## Setup

Add `happy-dom` as a devDependency. Configure vitest:

```ts
// vitest.config.ts or in package.json
{
  "test": { "environment": "happy-dom" }
}
```

### Test helper pattern

```ts
async function renderElement<T extends LitElement>(tag: string, setup: (el: T) => void): Promise<T> {
  const el = document.createElement(tag) as T;
  setup(el);
  document.body.appendChild(el);
  await el.updateComplete;
  return el;
}
```

Each test cleans up by removing the element from the document after.

## Out of scope

- Visual regression tests (no CSS rendering in happy-dom)
- Playwright E2E tests (not needed for this issue's scope)
- Tests for the wizard's fetch/API integration (covered by existing `setup-graph.test.ts`)
- New component functionality

## References

- `graphql/src/main/webui/src/setup-dependency-wizard.ts` — main wizard component
- `graphql/src/main/webui/src/setup-credential-form.ts` — credential form component
- `graphql/src/main/webui/src/setup-candidate-list.ts` — candidate list component
- `graphql/src/main/webui/src/setup-status.ts` — status display component
- casehubio/connectors#404 — setup wizard implementation
- casehubio/connectors#405 — this issue
- HANDOFF.md — previous session context noting shadow DOM event propagation gaps
