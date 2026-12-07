<script setup lang="ts">
import { BaseEdge, EdgeLabelRenderer, getSmoothStepPath } from '@vue-flow/core'
import type { EdgeProps } from '@vue-flow/core'
import { computed } from 'vue'
import { label, select } from '../../editor'
import { CLASSIFICATION_COLORS } from '../../graph'
import type { Flow } from '../../types'
import { INTERACTION_DASH } from '../../visuals'

interface FlowEdgeData {
  flow: Flow
  classification: string | null
  dataColors: { name: string; color: string }[]
  selected: boolean
  dimmed: boolean
  highlighted: boolean
  steps: number[]
}

const props = defineProps<EdgeProps<FlowEdgeData>>()

const path = computed(() =>
  getSmoothStepPath({
    sourceX: props.sourceX,
    sourceY: props.sourceY,
    sourcePosition: props.sourcePosition,
    targetX: props.targetX,
    targetY: props.targetY,
    targetPosition: props.targetPosition,
    borderRadius: 14,
    offset: 24,
  }),
)

const flow = computed(() => props.data.flow)
const color = computed(() => CLASSIFICATION_COLORS[props.data.classification ?? ''] ?? '#78909c')
const unencrypted = computed(() => !flow.value.encryption || ['NONE', 'UNKNOWN'].includes(flow.value.encryption))
const edgeStyle = computed(() => ({
  fill: 'none',
  stroke: props.data.selected ? '#111' : color.value,
  strokeWidth: props.data.selected || props.data.highlighted ? 3 : 2,
  strokeDasharray: INTERACTION_DASH[flow.value.interaction ?? ''] ?? '',
  opacity: props.data.dimmed ? 0.15 : 1,
}))
const title = computed(() => {
  const f = flow.value
  return [
    f.name,
    label('interactionStyles', f.interaction),
    f.protocol,
    f.channel && `canal ${f.channel}`,
    `chiffrement : ${label('encryptionLevels', f.encryption) || 'non renseigné'}`,
    `authentification : ${label('authenticationMethods', f.authentication) || 'non renseignée'}`,
    ...props.data.dataColors.map((d) => `• ${d.name}`),
  ]
    .filter(Boolean)
    .join('\n')
})
</script>

<template>
  <BaseEdge
    :id="id"
    :path="path[0]"
    :marker-end="markerEnd"
    :marker-start="markerStart"
    :style="edgeStyle"
    :interaction-width="18"
  />
  <EdgeLabelRenderer>
    <div
      class="flow-label nodrag nopan"
      :class="{ selected: data.selected, dimmed: data.dimmed }"
      :style="{ transform: `translate(-50%, -50%) translate(${path[1]}px, ${path[2]}px)` }"
      :title="title"
      @click.stop="select({ kind: 'flow', id })"
    >
      <span v-for="step in data.steps" :key="step" class="step">{{ step }}</span>
      <span v-if="flow.name" class="flow-name">{{ flow.name }}</span>
      <span v-if="flow.protocol" class="flow-protocol">{{ flow.protocol }}</span>
      <span v-if="unencrypted && data.classification && ['CONFIDENTIAL', 'SECRET'].includes(data.classification)" class="warn" title="Données sensibles sans chiffrement déclaré">!</span>
      <span v-for="d in data.dataColors" :key="d.name" class="data-dot" :style="{ background: d.color }" />
    </div>
  </EdgeLabelRenderer>
</template>
