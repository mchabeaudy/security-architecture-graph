// Fonctions pures de passage modèle ⇄ graphe Vue Flow. Le modèle stocke des positions absolues ; Vue Flow attend
// des positions relatives au parent (zone) pour que déplacer une zone déplace son contenu.
import type { ArchitectureModel, Bounds, Component, Flow, Highlight, Selection, Zone } from './types'

export const COMPONENT_WIDTH = 190
export const COMPONENT_HEIGHT = 76
export const DEFAULT_ZONE_WIDTH = 420
export const DEFAULT_ZONE_HEIGHT = 260

export interface Rect {
  x: number
  y: number
  width: number
  height: number
}

export const CLASSIFICATION_COLORS: Record<string, string> = {
  PUBLIC: '#2e7d32',
  INTERNAL: '#1565c0',
  CONFIDENTIAL: '#e65100',
  SECRET: '#b71c1c',
}

const CLASSIFICATION_ORDER = ['PUBLIC', 'INTERNAL', 'CONFIDENTIAL', 'SECRET']

export function zoneRect(zone: Zone): Rect {
  return {
    x: zone.layout?.x ?? 0,
    y: zone.layout?.y ?? 0,
    width: zone.layout?.width ?? DEFAULT_ZONE_WIDTH,
    height: zone.layout?.height ?? DEFAULT_ZONE_HEIGHT,
  }
}

export function componentRect(component: Component): Rect {
  return {
    x: component.layout?.x ?? 0,
    y: component.layout?.y ?? 0,
    width: COMPONENT_WIDTH,
    height: COMPONENT_HEIGHT,
  }
}

export function zoneDepth(zones: Zone[], id: string): number {
  const byId = new Map(zones.map((z) => [z.id, z]))
  let depth = 0
  let current = byId.get(id)?.parentId
  const seen = new Set<string>()
  while (current && byId.has(current) && !seen.has(current)) {
    seen.add(current)
    depth++
    current = byId.get(current)?.parentId
  }
  return depth
}

/** Identifiants de toutes les zones descendantes (récursif). */
export function descendantZoneIds(zones: Zone[], id: string): Set<string> {
  const result = new Set<string>()
  const stack = [id]
  while (stack.length) {
    const current = stack.pop()!
    for (const zone of zones) {
      if (zone.parentId === current && !result.has(zone.id)) {
        result.add(zone.id)
        stack.push(zone.id)
      }
    }
  }
  return result
}

/** Zone la plus profonde contenant le centre du rectangle (hors zones exclues). */
export function containingZone(zones: Zone[], rect: Rect, exclude: Set<string> = new Set()): Zone | null {
  const cx = rect.x + rect.width / 2
  const cy = rect.y + rect.height / 2
  let best: Zone | null = null
  let bestDepth = -1
  for (const zone of zones) {
    if (exclude.has(zone.id)) continue
    const r = zoneRect(zone)
    if (cx >= r.x && cx <= r.x + r.width && cy >= r.y && cy <= r.y + r.height) {
      const depth = zoneDepth(zones, zone.id)
      if (depth > bestDepth) {
        best = zone
        bestDepth = depth
      }
    }
  }
  return best
}

/** Choix des poignées d'ancrage selon la position relative des deux composants. */
export function handlesFor(source: Rect, target: Rect): { sourceHandle: string; targetHandle: string } {
  const dx = target.x + target.width / 2 - (source.x + source.width / 2)
  const dy = target.y + target.height / 2 - (source.y + source.height / 2)
  if (Math.abs(dx) >= Math.abs(dy) * 0.8) {
    return dx >= 0 ? { sourceHandle: 'right', targetHandle: 'left' } : { sourceHandle: 'left', targetHandle: 'right' }
  }
  return dy >= 0 ? { sourceHandle: 'bottom', targetHandle: 'top' } : { sourceHandle: 'top', targetHandle: 'bottom' }
}

export function maxClassification(model: ArchitectureModel, flow: Flow): string | null {
  let best = -1
  for (const id of flow.dataObjectIds) {
    const data = model.dataObjects.find((d) => d.id === id)
    const index = data?.classification ? CLASSIFICATION_ORDER.indexOf(data.classification) : -1
    best = Math.max(best, index)
  }
  return best >= 0 ? CLASSIFICATION_ORDER[best] : null
}

/** Éléments mis en avant par un filtre (donnée ou scénario) ; null = pas de filtre. */
export function highlightedIds(
  model: ArchitectureModel,
  highlight: Highlight,
): { flows: Map<string, number[]>; components: Set<string> } | null {
  if (!highlight) return null
  const flows = new Map<string, number[]>()
  const components = new Set<string>()
  if (highlight.kind === 'dataObject') {
    for (const flow of model.flows) {
      if (flow.dataObjectIds.includes(highlight.id)) {
        flows.set(flow.id, [])
        components.add(flow.sourceId)
        components.add(flow.targetId)
      }
    }
    for (const component of model.components) {
      if (component.dataUsages.some((u) => u.dataObjectId === highlight.id)) components.add(component.id)
    }
  } else {
    const scenario = model.scenarios.find((s) => s.id === highlight.id)
    scenario?.steps.forEach((step, index) => {
      const flow = model.flows.find((f) => f.id === step.flowId)
      if (!flow) return
      flows.set(flow.id, [...(flows.get(flow.id) ?? []), index + 1])
      components.add(flow.sourceId)
      components.add(flow.targetId)
    })
  }
  return { flows, components }
}

export interface GraphNode {
  id: string
  type: 'zone' | 'component'
  position: { x: number; y: number }
  parentNode?: string
  data: Record<string, unknown>
  style?: Record<string, string>
  zIndex: number
  dragHandle?: string
  class?: string
  width?: number
  height?: number
}

export interface GraphEdge {
  id: string
  type: 'flow'
  source: string
  target: string
  sourceHandle: string
  targetHandle: string
  data: Record<string, unknown>
  zIndex: number
}

export function buildGraph(
  model: ArchitectureModel,
  selection: Selection,
  highlight: Highlight,
): { nodes: GraphNode[]; edges: GraphEdge[] } {
  const zoneIds = new Set(model.zones.map((z) => z.id))
  const zonesById = new Map(model.zones.map((z) => [z.id, z]))
  const marked = highlightedIds(model, highlight)
  const nodes: GraphNode[] = []
  const sortedZones = [...model.zones].sort((a, b) => zoneDepth(model.zones, a.id) - zoneDepth(model.zones, b.id))
  for (const zone of sortedZones) {
    const rect = zoneRect(zone)
    const parent = zone.parentId && zoneIds.has(zone.parentId) ? zonesById.get(zone.parentId)! : null
    const parentRect = parent ? zoneRect(parent) : null
    nodes.push({
      id: zone.id,
      type: 'zone',
      position: { x: rect.x - (parentRect?.x ?? 0), y: rect.y - (parentRect?.y ?? 0) },
      parentNode: parent?.id,
      data: { zone, selected: selection?.kind === 'zone' && selection.id === zone.id, dimmed: !!marked },
      style: { width: `${rect.width}px`, height: `${rect.height}px` },
      width: rect.width,
      height: rect.height,
      zIndex: zoneDepth(model.zones, zone.id),
      dragHandle: '.zone-header',
    })
  }
  const componentRects = new Map<string, Rect>()
  for (const component of model.components) {
    const rect = componentRect(component)
    componentRects.set(component.id, rect)
    const parent = component.zoneId && zoneIds.has(component.zoneId) ? zonesById.get(component.zoneId)! : null
    const parentRect = parent ? zoneRect(parent) : null
    nodes.push({
      id: component.id,
      type: 'component',
      position: { x: rect.x - (parentRect?.x ?? 0), y: rect.y - (parentRect?.y ?? 0) },
      parentNode: parent?.id,
      data: {
        component,
        selected: selection?.kind === 'component' && selection.id === component.id,
        dimmed: !!marked && !marked.components.has(component.id),
        highlighted: !!marked && marked.components.has(component.id),
      },
      zIndex: 1000,
    })
  }
  const edges: GraphEdge[] = model.flows
    .filter((f) => componentRects.has(f.sourceId) && componentRects.has(f.targetId))
    .map((flow) => {
      const handles = handlesFor(componentRects.get(flow.sourceId)!, componentRects.get(flow.targetId)!)
      return {
        id: flow.id,
        type: 'flow',
        source: flow.sourceId,
        target: flow.targetId,
        sourceHandle: flow.layout?.sourceHandle ?? handles.sourceHandle,
        targetHandle: flow.layout?.targetHandle ?? handles.targetHandle,
        zIndex: 999,
        data: {
          flow,
          classification: maxClassification(model, flow),
          dataColors: flow.dataObjectIds
            .map((id) => model.dataObjects.find((d) => d.id === id))
            .filter((d) => d)
            .map((d) => ({ name: d!.name, color: d!.color || CLASSIFICATION_COLORS[d!.classification ?? ''] || '#777' })),
          selected: selection?.kind === 'flow' && selection.id === flow.id,
          dimmed: !!marked && !marked.flows.has(flow.id),
          highlighted: !!marked && marked.flows.has(flow.id),
          steps: marked?.flows.get(flow.id) ?? [],
        },
      }
    })
  return { nodes, edges }
}

/** Translate une position absolue d'un nœud Vue Flow (relative au parent) en absolue. */
export function toAbsolute(model: ArchitectureModel, parentId: string | undefined | null, position: { x: number; y: number }) {
  const parent = parentId ? model.zones.find((z) => z.id === parentId) : undefined
  const offset = parent ? zoneRect(parent) : { x: 0, y: 0 }
  return { x: Math.round(position.x + offset.x), y: Math.round(position.y + offset.y) }
}

export function slug(value: string): string {
  return value
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/(^-+|-+$)/g, '')
    .slice(0, 60)
}

export function allIds(model: ArchitectureModel): Set<string> {
  return new Set([
    ...model.zones.map((z) => z.id),
    ...model.components.map((c) => c.id),
    ...model.flows.map((f) => f.id),
    ...model.dataObjects.map((d) => d.id),
    ...model.scenarios.map((s) => s.id),
  ])
}

export function uniqueId(model: ArchitectureModel, prefix: string, name: string): string {
  const existing = allIds(model)
  const base = slug(name) || prefix
  let candidate = base
  let counter = 2
  while (existing.has(candidate)) candidate = `${base}-${counter++}`
  return candidate
}

export function boundsEqual(a?: Bounds | null, b?: Bounds | null): boolean {
  return JSON.stringify(a ?? null) === JSON.stringify(b ?? null)
}
