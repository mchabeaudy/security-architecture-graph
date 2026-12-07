import { describe, expect, it } from 'vitest'
import { buildGraph, containingZone, handlesFor, highlightedIds, toAbsolute, uniqueId } from './graph'
import type { ArchitectureModel } from './types'

function model(): ArchitectureModel {
  return {
    id: 'm',
    name: 'M',
    revision: 1,
    context: { stakeholders: [], assumptions: [], constraints: [], glossary: [] },
    tags: [],
    properties: {},
    zones: [
      { id: 'outer', name: 'Outer', tags: [], properties: {}, layout: { x: 0, y: 0, width: 1000, height: 800 } },
      { id: 'inner', name: 'Inner', parentId: 'outer', tags: [], properties: {}, layout: { x: 100, y: 100, width: 400, height: 300 } },
    ],
    components: [
      { id: 'a', name: 'A', type: 'MICROSERVICE', zoneId: 'inner', dataUsages: [], tags: [], properties: {}, layout: { x: 150, y: 150 } },
      { id: 'b', name: 'B', type: 'RELATIONAL_DB', zoneId: 'outer', dataUsages: [{ dataObjectId: 'd', role: 'SOURCE_OF_TRUTH' }], tags: [], properties: {}, layout: { x: 700, y: 150 } },
    ],
    flows: [{ id: 'f', sourceId: 'a', targetId: 'b', bidirectional: false, dataObjectIds: ['d'], tags: [], properties: {} }],
    dataObjects: [{ id: 'd', name: 'Donnée', classification: 'SECRET', regulations: [], tags: [], properties: {} }],
    scenarios: [{ id: 's', name: 'S', steps: [{ flowId: 'f' }] }],
  }
}

describe('graph', () => {
  it('positions children relative to their zone and orders parents first', () => {
    const { nodes, edges } = buildGraph(model(), null, null)
    expect(nodes.map((n) => n.id)).toEqual(['outer', 'inner', 'a', 'b'])
    expect(nodes.find((n) => n.id === 'a')!.position).toEqual({ x: 50, y: 50 })
    expect(nodes.find((n) => n.id === 'inner')!.parentNode).toBe('outer')
    expect(edges[0].data.classification).toBe('SECRET')
    expect(edges[0].sourceHandle).toBe('right')
  })

  it('finds the deepest containing zone', () => {
    const m = model()
    expect(containingZone(m.zones, { x: 150, y: 150, width: 10, height: 10 })?.id).toBe('inner')
    expect(containingZone(m.zones, { x: 800, y: 600, width: 10, height: 10 })?.id).toBe('outer')
    expect(containingZone(m.zones, { x: 2000, y: 0, width: 10, height: 10 })).toBeNull()
    expect(containingZone(m.zones, { x: 150, y: 150, width: 10, height: 10 }, new Set(['inner']))?.id).toBe('outer')
  })

  it('converts relative positions back to absolute', () => {
    expect(toAbsolute(model(), 'inner', { x: 10, y: 20 })).toEqual({ x: 110, y: 120 })
    expect(toAbsolute(model(), null, { x: 10, y: 20 })).toEqual({ x: 10, y: 20 })
  })

  it('picks handles from relative positions', () => {
    const a = { x: 0, y: 0, width: 100, height: 50 }
    expect(handlesFor(a, { x: 0, y: 300, width: 100, height: 50 })).toEqual({ sourceHandle: 'bottom', targetHandle: 'top' })
    expect(handlesFor(a, { x: -400, y: 0, width: 100, height: 50 })).toEqual({ sourceHandle: 'left', targetHandle: 'right' })
  })

  it('highlights data lineage and scenario steps', () => {
    const m = model()
    const data = highlightedIds(m, { kind: 'dataObject', id: 'd' })!
    expect([...data.components].sort()).toEqual(['a', 'b'])
    expect(highlightedIds(m, { kind: 'scenario', id: 's' })!.flows.get('f')).toEqual([1])
  })

  it('generates unique slug ids', () => {
    expect(uniqueId(model(), 'cmp', 'Élément A')).toBe('element-a')
    expect(uniqueId(model(), 'cmp', 'A')).toBe('a-2')
  })
})
