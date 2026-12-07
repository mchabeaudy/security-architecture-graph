// Miroir du modèle Java (io.sag.model). Les énumérations sont des chaînes (valeurs fournies par GET /api/catalog).

export interface Bounds {
  x: number
  y: number
  width?: number | null
  height?: number | null
}

export interface ModelContext {
  purpose?: string | null
  scope?: string | null
  stakeholders: string[]
  assumptions: string[]
  constraints: string[]
  glossary: string[]
}

export interface Zone {
  id: string
  name: string
  kind?: string | null
  parentId?: string | null
  provider?: string | null
  trustLevel?: string | null
  description?: string | null
  owner?: string | null
  tags: string[]
  properties: Record<string, string>
  color?: string | null
  layout?: Bounds | null
}

export interface DataUsage {
  dataObjectId: string
  role: string
  description?: string | null
}

export interface Component {
  id: string
  name: string
  type: string
  technology?: string | null
  zoneId?: string | null
  description?: string | null
  owner?: string | null
  criticality?: string | null
  lifecycle?: string | null
  hosting?: string | null
  dataUsages: DataUsage[]
  tags: string[]
  properties: Record<string, string>
  layout?: Bounds | null
}

export interface Flow {
  id: string
  name?: string | null
  sourceId: string
  targetId: string
  description?: string | null
  protocol?: string | null
  interaction?: string | null
  bidirectional: boolean
  scope?: string | null
  dataObjectIds: string[]
  encryption?: string | null
  authentication?: string | null
  channel?: string | null
  frequency?: string | null
  volume?: string | null
  lifecycle?: string | null
  tags: string[]
  properties: Record<string, string>
  layout?: { sourceHandle?: string | null; targetHandle?: string | null } | null
}

export interface DataObject {
  id: string
  name: string
  description?: string | null
  category?: string | null
  classification?: string | null
  owner?: string | null
  format?: string | null
  retention?: string | null
  regulations: string[]
  tags: string[]
  properties: Record<string, string>
  color?: string | null
}

export interface ScenarioStep {
  flowId: string
  description?: string | null
}

export interface Scenario {
  id: string
  name: string
  description?: string | null
  steps: ScenarioStep[]
}

export interface ArchitectureModel {
  id: string
  name: string
  description?: string | null
  version?: string | null
  revision: number
  createdAt?: string | null
  updatedAt?: string | null
  context: ModelContext
  tags: string[]
  properties: Record<string, string>
  zones: Zone[]
  components: Component[]
  flows: Flow[]
  dataObjects: DataObject[]
  scenarios: Scenario[]
}

export interface ModelSummary {
  id: string
  name: string
  description?: string | null
  version?: string | null
  revision: number
  updatedAt?: string | null
  tags: string[]
  zones: number
  components: number
  flows: number
  dataObjects: number
  scenarios: number
}

export interface CatalogEntry {
  value: string
  label: string
  description: string
  category?: string | null
}

export interface Catalog {
  componentTypes: CatalogEntry[]
  componentCategories: CatalogEntry[]
  zoneKinds: CatalogEntry[]
  trustLevels: CatalogEntry[]
  criticalities: CatalogEntry[]
  lifecycles: CatalogEntry[]
  hostingModels: CatalogEntry[]
  interactionStyles: CatalogEntry[]
  flowScopes: CatalogEntry[]
  encryptionLevels: CatalogEntry[]
  authenticationMethods: CatalogEntry[]
  classifications: CatalogEntry[]
  dataCategories: CatalogEntry[]
  dataRoles: CatalogEntry[]
  protocolSuggestions: string[]
  cloudProviderSuggestions: string[]
}

export interface Finding {
  severity: 'HIGH' | 'MEDIUM' | 'LOW' | 'INFO'
  code: string
  message: string
  elementIds: string[]
}

export interface FlowInsight {
  flowId: string
  scope?: string | null
  scopeDeclared: boolean
  crossesTrustBoundary: boolean
  maxClassification?: string | null
}

export interface ModelAnalysis {
  statistics: Record<string, unknown> & { trustBoundaryCrossings: number }
  validationIssues: { elementId: string; field: string; message: string }[]
  findings: Finding[]
  flows: FlowInsight[]
}

export type Selection =
  | { kind: 'zone'; id: string }
  | { kind: 'component'; id: string }
  | { kind: 'flow'; id: string }
  | { kind: 'dataObject'; id: string }
  | { kind: 'scenario'; id: string }
  | null

export type Highlight = { kind: 'dataObject'; id: string } | { kind: 'scenario'; id: string } | null
