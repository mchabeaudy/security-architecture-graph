<script setup lang="ts">
import { Handle, Position } from '@vue-flow/core'
import { computed } from 'vue'
import { catalog, label, state } from '../../editor'
import type { Component } from '../../types'
import { CATEGORY_COLORS, TYPE_ICONS } from '../../visuals'
import Icon from '../ui/Icon.vue'

const props = defineProps<{
  data: { component: Component; selected: boolean; dimmed: boolean; highlighted: boolean }
}>()

const component = computed(() => props.data.component)
const typeEntry = computed(() => catalog.value?.componentTypes.find((t) => t.value === component.value.type))
const color = computed(() => CATEGORY_COLORS[typeEntry.value?.category ?? 'other'])
const external = computed(() => ['EXTERNAL_ACTOR', 'EXTERNAL_SYSTEM', 'SAAS'].includes(component.value.type))
const legacy = computed(() => ['LEGACY', 'DEPRECATED', 'RETIRED'].includes(component.value.lifecycle ?? ''))
const dataDots = computed(() =>
  component.value.dataUsages
    .map((u) => ({ usage: u, data: state.model?.dataObjects.find((d) => d.id === u.dataObjectId) }))
    .filter((d) => d.data),
)
const criticalityColor: Record<string, string> = {
  LOW: '#9e9e9e',
  MEDIUM: '#fbc02d',
  HIGH: '#ef6c00',
  CRITICAL: '#c62828',
}
</script>

<template>
  <div
    class="component-node"
    :class="{ selected: data.selected, dimmed: data.dimmed, highlighted: data.highlighted, external, legacy }"
    :style="{ '--accent': color }"
  >
    <Handle id="top" type="source" :position="Position.Top" />
    <Handle id="right" type="source" :position="Position.Right" />
    <Handle id="bottom" type="source" :position="Position.Bottom" />
    <Handle id="left" type="source" :position="Position.Left" />
    <div class="icon"><Icon :name="TYPE_ICONS[component.type] ?? 'box'" :size="22" :color="color" /></div>
    <div class="body">
      <div class="name" :title="component.name">{{ component.name }}</div>
      <div class="meta" :title="component.technology ?? ''">
        {{ component.technology || label('componentTypes', component.type) }}
      </div>
      <div class="badges">
        <span v-if="legacy" class="badge legacy-badge">{{ label('lifecycles', component.lifecycle) }}</span>
        <span v-else-if="component.lifecycle === 'PLANNED'" class="badge planned">Prévu</span>
        <span
          v-for="d in dataDots"
          :key="d.usage.dataObjectId + d.usage.role"
          class="data-dot"
          :class="{ sot: d.usage.role === 'SOURCE_OF_TRUTH' }"
          :style="{ background: d.data!.color || '#777' }"
          :title="`${d.data!.name} — ${label('dataRoles', d.usage.role)}`"
        />
      </div>
    </div>
    <span
      v-if="component.criticality"
      class="criticality"
      :style="{ background: criticalityColor[component.criticality] }"
      :title="`Criticité : ${label('criticalities', component.criticality)}`"
    />
  </div>
</template>
