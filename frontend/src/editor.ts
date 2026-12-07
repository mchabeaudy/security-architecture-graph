// État de l'éditeur : modèle courant, sélection, filtres, sauvegarde automatique, détection des modifications
// faites par un autre client (agent via l'API) et annulation.
import { reactive, ref, watch } from 'vue'
import { api, ApiError } from './api'
import {
  COMPONENT_HEIGHT,
  COMPONENT_WIDTH,
  DEFAULT_ZONE_HEIGHT,
  DEFAULT_ZONE_WIDTH,
  containingZone,
  descendantZoneIds,
  uniqueId,
  zoneRect,
} from './graph'
import type {
  ArchitectureModel,
  Catalog,
  CatalogEntry,
  Component,
  DataObject,
  Flow,
  Highlight,
  Scenario,
  Selection,
  Zone,
} from './types'

export const catalog = ref<Catalog | null>(null)

export async function loadCatalog() {
  if (!catalog.value) catalog.value = await api.catalog()
  return catalog.value
}

export function label(list: keyof Catalog, value?: string | null): string {
  if (!value || !catalog.value) return value ?? ''
  const entries = catalog.value[list] as CatalogEntry[]
  return entries.find((e) => e.value === value)?.label ?? value
}

export const state = reactive({
  model: null as ArchitectureModel | null,
  selection: null as Selection,
  highlight: null as Highlight,
  saving: false,
  dirty: false,
  conflict: false,
  error: '' as string,
  issues: [] as { elementId: string; field: string; message: string }[],
  remoteNotice: '' as string,
  graphVersion: 0,
})

let lastSaved = ''
let saveTimer: ReturnType<typeof setTimeout> | undefined
let pollTimer: ReturnType<typeof setInterval> | undefined
const undoStack: string[] = []
const redoStack: string[] = []
let restoring = false

watch(
  () => state.model,
  (model) => {
    if (!model) return
    const serialized = serialize(model)
    if (serialized === lastSaved) return
    if (!restoring) {
      undoStack.push(lastSaved)
      if (undoStack.length > 100) undoStack.shift()
      redoStack.length = 0
    }
    restoring = false
    state.dirty = true
    clearTimeout(saveTimer)
    saveTimer = setTimeout(save, 600)
  },
  { deep: true },
)

/** Sérialisation hors révision/horodatage : sert à détecter les vraies modifications. */
function serialize(model: ArchitectureModel): string {
  const { revision: _r, updatedAt: _u, createdAt: _c, ...rest } = model
  return JSON.stringify(rest)
}

function setModel(model: ArchitectureModel) {
  lastSaved = serialize(model)
  state.model = model
  state.dirty = false
  state.conflict = false
  state.graphVersion++
}

export async function openModel(id: string) {
  stopPolling()
  undoStack.length = 0
  redoStack.length = 0
  state.selection = null
  state.highlight = null
  state.error = ''
  state.issues = []
  setModel(await api.get(id))
  pollTimer = setInterval(poll, 3000)
}

export function closeModel() {
  stopPolling()
  clearTimeout(saveTimer)
  if (state.dirty) void save()
  state.model = null
}

function stopPolling() {
  if (pollTimer) clearInterval(pollTimer)
  pollTimer = undefined
}

async function poll() {
  const model = state.model
  if (!model || state.saving || state.dirty || state.conflict) return
  try {
    const { revision } = await api.revision(model.id)
    if (revision > model.revision && !state.dirty && state.model?.id === model.id) {
      await reloadKeepingSelection()
      state.remoteNotice = `Modèle mis à jour par un autre client (révision ${revision}).`
      setTimeout(() => (state.remoteNotice = ''), 4000)
    }
  } catch {
    // serveur momentanément indisponible : nouvel essai au prochain cycle
  }
}

export async function reloadKeepingSelection() {
  if (!state.model) return
  const selection = state.selection
  setModel(await api.get(state.model.id))
  state.selection = selection && exists(selection) ? selection : null
}

function exists(selection: NonNullable<Selection>): boolean {
  const m = state.model!
  const lists: Record<string, { id: string }[]> = {
    zone: m.zones,
    component: m.components,
    flow: m.flows,
    dataObject: m.dataObjects,
    scenario: m.scenarios,
  }
  return lists[selection.kind].some((e) => e.id === selection.id)
}

export async function save() {
  const model = state.model
  if (!model || state.saving) return
  clearTimeout(saveTimer)
  state.saving = true
  const sent = serialize(model)
  try {
    const saved = await api.replace(JSON.parse(JSON.stringify(model)))
    if (state.model?.id === saved.id) {
      state.model.revision = saved.revision
      state.model.updatedAt = saved.updatedAt
      lastSaved = sent
      state.dirty = serialize(state.model) !== sent
      state.error = ''
      state.issues = []
      if (state.dirty) saveTimer = setTimeout(save, 300)
    }
  } catch (e) {
    if (e instanceof ApiError && e.status === 409) {
      state.conflict = true
    } else if (e instanceof ApiError) {
      state.error = e.message
      state.issues = e.issues
    } else {
      state.error = 'Serveur injoignable : modifications non enregistrées.'
      saveTimer = setTimeout(save, 3000)
    }
  } finally {
    state.saving = false
  }
}

export function undo() {
  const previous = undoStack.pop()
  if (previous === undefined || !state.model) return
  redoStack.push(serialize(state.model))
  restore(previous)
}

export function redo() {
  const next = redoStack.pop()
  if (next === undefined || !state.model) return
  undoStack.push(serialize(state.model))
  restore(next)
}

function restore(serialized: string) {
  const model = state.model!
  restoring = true
  state.model = { ...JSON.parse(serialized), revision: model.revision, updatedAt: model.updatedAt }
  if (state.selection && !exists(state.selection)) state.selection = null
  state.graphVersion++
}

export const canUndo = () => undoStack.length > 0
export const canRedo = () => redoStack.length > 0

// ------------------------------------------------------------------ mutations du modèle

function m(): ArchitectureModel {
  if (!state.model) throw new Error('Aucun modèle ouvert')
  return state.model
}

export function select(selection: Selection) {
  state.selection = selection
}

export function addComponent(type: string, position: { x: number; y: number }): Component {
  const model = m()
  const typeLabel = label('componentTypes', type)
  const name = nextName(typeLabel, model.components.map((c) => c.name))
  const x = Math.round(position.x - COMPONENT_WIDTH / 2)
  const y = Math.round(position.y - COMPONENT_HEIGHT / 2)
  const zone = containingZone(model.zones, { x, y, width: COMPONENT_WIDTH, height: COMPONENT_HEIGHT })
  const component: Component = {
    id: uniqueId(model, 'cmp', name),
    name,
    type,
    zoneId: zone?.id ?? null,
    lifecycle: 'ACTIVE',
    dataUsages: [],
    tags: [],
    properties: {},
    layout: { x, y },
  }
  model.components.push(component)
  state.selection = { kind: 'component', id: component.id }
  state.graphVersion++
  return component
}

export function addZone(kind: string, position: { x: number; y: number }): Zone {
  const model = m()
  const name = nextName(label('zoneKinds', kind), model.zones.map((z) => z.name))
  const x = Math.round(position.x - 40)
  const y = Math.round(position.y - 20)
  const parent = containingZone(model.zones, { x, y, width: 1, height: 1 })
  const trust: Record<string, string> = {
    INTERNET: 'UNTRUSTED',
    PARTNER_NETWORK: 'PARTNER',
    SAAS_TENANT: 'PARTNER',
    DMZ: 'SEMI_TRUSTED',
  }
  const zone: Zone = {
    id: uniqueId(model, 'zone', name),
    name,
    kind,
    parentId: parent?.id ?? null,
    trustLevel: parent ? null : (trust[kind] ?? 'TRUSTED'),
    tags: [],
    properties: {},
    layout: { x, y, width: DEFAULT_ZONE_WIDTH, height: DEFAULT_ZONE_HEIGHT },
  }
  model.zones.push(zone)
  if (parent) growToContain(parent.id)
  state.selection = { kind: 'zone', id: zone.id }
  state.graphVersion++
  return zone
}

export function addFlow(sourceId: string, targetId: string): Flow | null {
  const model = m()
  if (sourceId === targetId) return null
  const source = model.components.find((c) => c.id === sourceId)
  const target = model.components.find((c) => c.id === targetId)
  if (!source || !target) return null
  const flow: Flow = {
    id: uniqueId(model, 'flow', `${source.name}-${target.name}`),
    name: '',
    sourceId,
    targetId,
    interaction: 'SYNC_REQUEST',
    bidirectional: false,
    dataObjectIds: [],
    tags: [],
    properties: {},
  }
  model.flows.push(flow)
  state.selection = { kind: 'flow', id: flow.id }
  state.graphVersion++
  return flow
}

export function addDataObject(): DataObject {
  const model = m()
  const name = nextName('Donnée', model.dataObjects.map((d) => d.name))
  const palette = ['#8e44ad', '#2980b9', '#c0392b', '#d35400', '#27ae60', '#16a085', '#f39c12', '#7f8c8d']
  const data: DataObject = {
    id: uniqueId(model, 'data', name),
    name,
    category: 'BUSINESS',
    classification: 'INTERNAL',
    regulations: [],
    tags: [],
    properties: {},
    color: palette[model.dataObjects.length % palette.length],
  }
  model.dataObjects.push(data)
  state.selection = { kind: 'dataObject', id: data.id }
  return data
}

export function addScenario(): Scenario {
  const model = m()
  const name = nextName('Scénario', model.scenarios.map((s) => s.name))
  const scenario: Scenario = { id: uniqueId(model, 'scenario', name), name, steps: [] }
  model.scenarios.push(scenario)
  state.selection = { kind: 'scenario', id: scenario.id }
  state.highlight = { kind: 'scenario', id: scenario.id }
  return scenario
}

/** Suppression avec nettoyage des références (mêmes règles que l'API). */
export function deleteElement(selection: NonNullable<Selection>) {
  const model = m()
  const id = selection.id
  switch (selection.kind) {
    case 'zone': {
      const zone = model.zones.find((z) => z.id === id)
      const parent = zone?.parentId ?? null
      model.zones = model.zones.filter((z) => z.id !== id)
      model.zones.forEach((z) => z.parentId === id && (z.parentId = parent))
      model.components.forEach((c) => c.zoneId === id && (c.zoneId = parent))
      break
    }
    case 'component': {
      const removed = new Set(model.flows.filter((f) => f.sourceId === id || f.targetId === id).map((f) => f.id))
      model.components = model.components.filter((c) => c.id !== id)
      model.flows = model.flows.filter((f) => !removed.has(f.id))
      model.scenarios.forEach((s) => (s.steps = s.steps.filter((st) => !removed.has(st.flowId))))
      break
    }
    case 'flow':
      model.flows = model.flows.filter((f) => f.id !== id)
      model.scenarios.forEach((s) => (s.steps = s.steps.filter((st) => st.flowId !== id)))
      break
    case 'dataObject':
      model.dataObjects = model.dataObjects.filter((d) => d.id !== id)
      model.flows.forEach((f) => (f.dataObjectIds = f.dataObjectIds.filter((d) => d !== id)))
      model.components.forEach((c) => (c.dataUsages = c.dataUsages.filter((u) => u.dataObjectId !== id)))
      break
    case 'scenario':
      model.scenarios = model.scenarios.filter((s) => s.id !== id)
      break
  }
  if (state.highlight?.id === id) state.highlight = null
  state.selection = null
  state.graphVersion++
}

/** Fin de déplacement d'un composant : nouvelle position absolue et zone d'appartenance recalculée. */
export function moveComponent(id: string, absolute: { x: number; y: number }) {
  const model = m()
  const component = model.components.find((c) => c.id === id)
  if (!component) return
  component.layout = { x: absolute.x, y: absolute.y }
  const zone = containingZone(model.zones, { ...absolute, width: COMPONENT_WIDTH, height: COMPONENT_HEIGHT })
  component.zoneId = zone?.id ?? null
  if (zone) growToContain(zone.id)
  state.graphVersion++
}

/** Fin de déplacement d'une zone : son contenu suit, et elle peut changer de zone parente. */
export function moveZone(id: string, absolute: { x: number; y: number }) {
  const model = m()
  const zone = model.zones.find((z) => z.id === id)
  if (!zone) return
  const rect = zoneRect(zone)
  const dx = absolute.x - rect.x
  const dy = absolute.y - rect.y
  const descendants = descendantZoneIds(model.zones, id)
  zone.layout = { ...rect, x: absolute.x, y: absolute.y }
  for (const z of model.zones) {
    if (descendants.has(z.id) && z.layout) z.layout = { ...z.layout, x: z.layout.x + dx, y: z.layout.y + dy }
  }
  for (const c of model.components) {
    if (c.zoneId && (c.zoneId === id || descendants.has(c.zoneId)) && c.layout) {
      c.layout = { x: c.layout.x + dx, y: c.layout.y + dy }
    }
  }
  const exclude = new Set([id, ...descendants])
  const parent = containingZone(model.zones, { x: absolute.x, y: absolute.y, width: 1, height: 1 }, exclude)
  zone.parentId = parent?.id ?? null
  if (parent) growToContain(parent.id)
  state.graphVersion++
}

export function resizeZone(id: string, bounds: { x: number; y: number; width: number; height: number }) {
  const zone = m().zones.find((z) => z.id === id)
  if (!zone) return
  zone.layout = {
    x: Math.round(bounds.x),
    y: Math.round(bounds.y),
    width: Math.round(bounds.width),
    height: Math.round(bounds.height),
  }
  state.graphVersion++
}

/** Agrandit une zone (et ses ancêtres) pour contenir ses enfants. */
export function growToContain(zoneId: string) {
  const model = m()
  let current: string | null | undefined = zoneId
  const seen = new Set<string>()
  while (current && !seen.has(current)) {
    seen.add(current)
    const zone = model.zones.find((z) => z.id === current)
    if (!zone) return
    const rect = zoneRect(zone)
    let right = rect.x + rect.width
    let bottom = rect.y + rect.height
    for (const c of model.components) {
      if (c.zoneId === zone.id && c.layout) {
        right = Math.max(right, c.layout.x + COMPONENT_WIDTH + 20)
        bottom = Math.max(bottom, c.layout.y + COMPONENT_HEIGHT + 20)
      }
    }
    for (const z of model.zones) {
      if (z.parentId === zone.id) {
        const r = zoneRect(z)
        right = Math.max(right, r.x + r.width + 20)
        bottom = Math.max(bottom, r.y + r.height + 20)
      }
    }
    if (right !== rect.x + rect.width || bottom !== rect.y + rect.height) {
      zone.layout = { ...rect, width: right - rect.x, height: bottom - rect.y }
    }
    current = zone.parentId
  }
}

export async function autoLayout() {
  const model = m()
  clearTimeout(saveTimer)
  if (state.dirty) await save()
  setModel(await api.layout(model.id, 'full'))
}

function nextName(base: string, existing: string[]): string {
  if (!existing.includes(base)) return base
  let i = 2
  while (existing.includes(`${base} ${i}`)) i++
  return `${base} ${i}`
}

function inside(outer: { x: number; y: number; width: number; height: number }, x: number, y: number, w: number, h: number) {
  return x >= outer.x && y >= outer.y && x + w <= outer.x + outer.width && y + h <= outer.y + outer.height
}

/** Rattache un composant à une zone depuis le formulaire : il y est déplacé s'il est hors de ses limites. */
export function assignComponentZone(component: Component, zoneId: string | null) {
  component.zoneId = zoneId
  const zone = zoneId ? m().zones.find((z) => z.id === zoneId) : null
  if (zone) {
    const r = zoneRect(zone)
    const l = component.layout
    if (!l || !inside(r, l.x, l.y, COMPONENT_WIDTH, COMPONENT_HEIGHT)) component.layout = { x: r.x + 30, y: r.y + 50 }
    growToContain(zone.id)
  }
  state.graphVersion++
}

/** Change la zone parente depuis le formulaire : la zone (et son contenu) y est déplacée si nécessaire. */
export function assignZoneParent(zone: Zone, parentId: string | null) {
  const model = m()
  zone.parentId = parentId
  const parent = parentId ? model.zones.find((z) => z.id === parentId) : null
  if (parent) {
    const r = zoneRect(parent)
    const own = zoneRect(zone)
    if (!inside(r, own.x, own.y, own.width, own.height)) {
      const dx = r.x + 30 - own.x
      const dy = r.y + 50 - own.y
      const descendants = descendantZoneIds(model.zones, zone.id)
      zone.layout = { ...own, x: own.x + dx, y: own.y + dy }
      for (const z of model.zones) {
        if (descendants.has(z.id) && z.layout) z.layout = { ...z.layout, x: z.layout.x + dx, y: z.layout.y + dy }
      }
      for (const c of model.components) {
        if (c.zoneId && (c.zoneId === zone.id || descendants.has(c.zoneId)) && c.layout) {
          c.layout = { x: c.layout.x + dx, y: c.layout.y + dy }
        }
      }
    }
    growToContain(parent.id)
  }
  state.graphVersion++
}
