<script setup lang="ts">
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import { ConnectionMode, MarkerType, VueFlow, getRectOfNodes, useVueFlow } from '@vue-flow/core'
import type { Connection, EdgeMouseEvent, NodeDragEvent, NodeMouseEvent } from '@vue-flow/core'
import { MiniMap } from '@vue-flow/minimap'
import { toPng, toSvg } from 'html-to-image'
import { computed, nextTick, watch } from 'vue'
import { addComponent, addFlow, addZone, moveComponent, moveZone, select, state } from '../../editor'
import { CLASSIFICATION_COLORS, buildGraph, toAbsolute } from '../../graph'
import ComponentNode from './ComponentNode.vue'
import FlowEdge from './FlowEdge.vue'
import ZoneNode from './ZoneNode.vue'

const { screenToFlowCoordinate, fitView, getNodes, onNodesInitialized } = useVueFlow('architecture')

const graph = computed(() => {
  if (!state.model) return { nodes: [], edges: [] }
  const { nodes, edges } = buildGraph(state.model, state.selection, state.highlight)
  return {
    nodes,
    edges: edges.map((edge) => {
      const color = (edge.data.selected ? '#111' : CLASSIFICATION_COLORS[edge.data.classification as string]) ?? '#78909c'
      const flow = edge.data.flow as { bidirectional: boolean }
      return {
        ...edge,
        markerEnd: { type: MarkerType.ArrowClosed, color, width: 18, height: 18 },
        markerStart: flow.bidirectional ? { type: MarkerType.ArrowClosed, color, width: 18, height: 18 } : undefined,
      }
    }),
  }
})

// Cadrage initial une fois les nœuds mesurés, puis à chaque changement de modèle ouvert.
let fitPending = true
watch(
  () => state.model?.id,
  () => (fitPending = true),
)
onNodesInitialized(async () => {
  if (!fitPending) return
  fitPending = false
  await nextTick()
  void fitView({ padding: 0.1 })
})

function onNodeDragStop(event: NodeDragEvent) {
  if (!state.model) return
  // Zones d'abord (leur contenu suit), puis composants.
  const nodes = [...event.nodes].sort((a, b) => (a.type === 'zone' ? -1 : 1) - (b.type === 'zone' ? -1 : 1))
  for (const node of nodes) {
    const absolute = toAbsolute(state.model, node.parentNode, node.position)
    if (node.type === 'zone') moveZone(node.id, absolute)
    else moveComponent(node.id, absolute)
  }
}

function onConnect(connection: Connection) {
  addFlow(connection.source, connection.target)
}

function onNodeClick(event: NodeMouseEvent) {
  select({ kind: event.node.type === 'zone' ? 'zone' : 'component', id: event.node.id })
}

function onEdgeClick(event: EdgeMouseEvent) {
  select({ kind: 'flow', id: event.edge.id })
}

function onDragOver(event: DragEvent) {
  if (event.dataTransfer?.types.includes('application/x-sag')) {
    event.preventDefault()
    event.dataTransfer.dropEffect = 'copy'
  }
}

function onDrop(event: DragEvent) {
  const raw = event.dataTransfer?.getData('application/x-sag')
  if (!raw || !state.model) return
  event.preventDefault()
  const item = JSON.parse(raw) as { kind: 'component' | 'zone'; value: string }
  const position = screenToFlowCoordinate({ x: event.clientX, y: event.clientY })
  if (item.kind === 'zone') addZone(item.value, position)
  else addComponent(item.value, position)
}

/** Rendu image de tout le diagramme (indépendant du zoom courant). */
async function capture(): Promise<{ png: string; svg: string }> {
  const nodes = getNodes.value
  const bounds = getRectOfNodes(nodes)
  const padding = 40
  const width = Math.max(400, Math.ceil(bounds.width + padding * 2))
  const height = Math.max(300, Math.ceil(bounds.height + padding * 2))
  // Translation pure (zoom 1) : le rendu reste net et indépendant du zoom courant de l'écran.
  const x = padding - bounds.x
  const y = padding - bounds.y
  const zoom = 1
  const viewport = document.querySelector('.vue-flow__transformationpane') as HTMLElement
  const options = {
    backgroundColor: '#ffffff',
    width,
    height,
    style: { overflow: 'visible', width: `${width}px`, height: `${height}px`, transform: `translate(${x}px, ${y}px) scale(${zoom})` },
    filter: (node: HTMLElement) => !node.classList?.contains('vue-flow__resize-control'),
  }
  const png = await toPng(viewport, { ...options, pixelRatio: 2 })
  const svg = decodeURIComponent((await toSvg(viewport, options)).replace(/^data:image\/svg\+xml;charset=utf-8,/, ''))
  return { png, svg }
}

defineExpose({ capture, fitView })
</script>

<template>
  <div class="canvas" @dragover="onDragOver" @drop="onDrop">
    <VueFlow
      id="architecture"
      :nodes="graph.nodes"
      :edges="graph.edges"
      :connection-mode="ConnectionMode.Loose"
      :delete-key-code="null"
      :min-zoom="0.1"
      :max-zoom="2.5"
      :snap-to-grid="true"
      :snap-grid="[10, 10]"
      :elevate-edges-on-select="true"
      :default-edge-options="{ type: 'flow' }"
      @node-drag-stop="onNodeDragStop"
      @connect="onConnect"
      @node-click="onNodeClick"
      @edge-click="onEdgeClick"
      @pane-click="select(null)"
    >
      <template #node-component="nodeProps">
        <ComponentNode v-bind="nodeProps" />
      </template>
      <template #node-zone="nodeProps">
        <ZoneNode v-bind="nodeProps" />
      </template>
      <template #edge-flow="edgeProps">
        <FlowEdge v-bind="edgeProps" />
      </template>
      <Background :gap="20" pattern-color="#d7dde3" />
      <MiniMap pannable zoomable :node-color="(n: any) => (n.type === 'zone' ? 'rgba(21,101,192,0.12)' : '#90a4ae')" />
      <Controls />
    </VueFlow>
  </div>
</template>
