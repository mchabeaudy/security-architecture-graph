<script setup lang="ts">
import { NodeResizer } from '@vue-flow/node-resizer'
import type { OnResizeEnd } from '@vue-flow/node-resizer'
import { computed } from 'vue'
import { label, resizeZone, state } from '../../editor'
import { toAbsolute } from '../../graph'
import type { Zone } from '../../types'
import { NEUTRAL_TRUST, TRUST_STYLES, ZONE_ICONS } from '../../visuals'
import Icon from '../ui/Icon.vue'

const props = defineProps<{ id: string; data: { zone: Zone; selected: boolean; dimmed: boolean } }>()

const zone = computed(() => props.data.zone)
const style = computed(() => {
  const trust = TRUST_STYLES[zone.value.trustLevel ?? ''] ?? NEUTRAL_TRUST
  return {
    '--zone-border': zone.value.color || trust.border,
    '--zone-bg': trust.background,
    borderStyle: trust.dash ? 'dashed' : 'solid',
  }
})

function onResizeEnd(event: OnResizeEnd) {
  if (!state.model) return
  const absolute = toAbsolute(state.model, zone.value.parentId, { x: event.params.x, y: event.params.y })
  resizeZone(props.id, { ...absolute, width: event.params.width, height: event.params.height })
}
</script>

<template>
  <div class="zone-node" :class="{ selected: data.selected, dimmed: data.dimmed }" :style="style">
    <NodeResizer
      :is-visible="data.selected"
      :min-width="200"
      :min-height="120"
      color="var(--zone-border)"
      @resize-end="onResizeEnd"
    />
    <div class="zone-header">
      <Icon :name="ZONE_ICONS[zone.kind ?? 'OTHER'] ?? 'zone'" :size="15" color="var(--zone-border)" />
      <span class="zone-name">{{ zone.name }}</span>
      <span class="zone-kind">
        {{ label('zoneKinds', zone.kind) }}<template v-if="zone.provider"> · {{ zone.provider }}</template>
      </span>
      <span v-if="zone.trustLevel" class="zone-trust">{{ label('trustLevels', zone.trustLevel) }}</span>
    </div>
  </div>
</template>
