// Entry point for esbuild — imports Pages web components used by the fixture.
// The bundle registers custom elements: pages-provider-status-row, pages-credential-row,
// pages-status-step-list, pages-dev-auth
import '@casehubio/pages-auth/dist/primitives/provider-status-row.js';
import '@casehubio/pages-auth/dist/primitives/credential-row.js';
import '@casehubio/pages-auth/dist/pages/provider-admin.js';
import '@casehubio/pages-primitives/status-step';
import '@casehubio/pages-ui/dist/auth/dev-auth-gate.js';
