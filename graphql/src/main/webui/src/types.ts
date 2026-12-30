export type GoalStatus = 'satisfied' | 'active' | 'pending' | 'blocked' | 'error' | 're-validating' | 're-checking' | 'invalidated';

export interface RequirementNode {
  name: string;
  type: 'named' | 'capability' | 'unknown';
}

export interface GoalNode {
  id: string;
  label: string;
  status: GoalStatus;
  description?: string;
  provides?: string[];
  requires?: RequirementNode[];
  achieveSteps?: string[];
}

export interface FormField {
  name: string;
  label: string;
  type: string;
  required: boolean;
  help: string | null;
  placeholder: string | null;
  value: string | null;
  source: 'credential_store' | 'config' | 'environment' | null;
  readOnly: boolean;
}

export interface ConnectivityResult {
  endpoint: string;
  status: 'connected' | 'unreachable' | 'timeout' | 'error';
  message: string;
  retryable: boolean;
}

export interface ProviderOption {
  connectorId: string;
  label: string;
  status: string;
  setupUrl: string;
}

export interface GoalCandidate {
  goalName: string;
  description: string | null;
  available: boolean;
  unmetRequires: string[];
  achieveType: string | null;
  providers: ProviderOption[];
}

export interface WizardStep {
  id: string;
  label: string;
  status: string;
  uiParams?: Record<string, unknown>;
}

export interface ActiveGoalContent {
  id: string;
  type: 'credentials' | 'capability' | 'setup' | 'ready' | 'connectivity';
  fields: FormField[] | null;
  providers: ProviderOption[] | null;
  candidates: GoalCandidate[] | null;
  steps: WizardStep[] | null;
  connectivity: ConnectivityResult | null;
}

export interface DependencyNode {
  connectorId: string;
  reason: string;
  status: string;
  goals: GoalNode[];
  activeGoal: ActiveGoalContent | null;
  dependencies: DependencyNode[];
}

export interface SetupEdge {
  from: string;
  to: string;
  type: 'named' | 'capability' | 'lifecycle';
  label: string | null;
}

export interface InstanceSummary {
  name: string;
  status: string;
}

export interface SetupGraph {
  connectorId: string;
  status: string;
  goals: GoalNode[];
  activeGoal: ActiveGoalContent | null;
  dependencies: DependencyNode[];
  edges: SetupEdge[];
  variables?: {
    instances?: InstanceSummary[];
    nameFieldLabel?: string;
    addInstanceFields?: FormField[];
    [key: string]: unknown;
  };
}
