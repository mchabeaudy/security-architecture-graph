<script setup lang="ts">
import { computed, ref } from 'vue'
import { catalog } from '../editor'
import { CATEGORY_COLORS, TYPE_ICONS, ZONE_ICONS } from '../visuals'
import Icon from './ui/Icon.vue'

const search = ref('')
const collapsed = ref<Record<string, boolean>>({})

const groups = computed(() => {
  if (!catalog.value) return []
  const term = search.value.trim().toLowerCase()
  const match = (text: string) => !term || text.toLowerCase().includes(term)
  const zoneGroup = {
    key: 'zones',
    label: 'Zones & frontières',
    color: '#1565c0',
    items: catalog.value.zoneKinds
      .filter((z) => match(z.label + z.description))
      .map((z) => ({ kind: 'zone' as const, value: z.value, label: z.label, description: z.description, icon: ZONE_ICONS[z.value] ?? 'zone' })),
  }
  const componentGroups = catalog.value.componentCategories.map((cat) => ({
    key: cat.value,
    label: cat.label,
    color: CATEGORY_COLORS[cat.value],
    items: catalog.value!.componentTypes
      .filter((t) => t.category === cat.value && match(t.label + t.description))
      .map((t) => ({ kind: 'component' as const, value: t.value, label: t.label, description: t.description, icon: TYPE_ICONS[t.value] ?? 'box' })),
  }))
  return [zoneGroup, ...componentGroups].filter((g) => g.items.length)
})

function onDragStart(event: DragEvent, item: { kind: string; value: string }) {
  event.dataTransfer?.setData('application/x-sag', JSON.stringify({ kind: item.kind, value: item.value }))
  if (event.dataTransfer) event.dataTransfer.effectAllowed = 'copy'
}
</script>

<template>
  <aside class="palette">
    <input v-model="search" class="palette-search" placeholder="Rechercher un type…" />
    <p class="palette-hint">Glisser sur le canevas. Relier deux composants depuis leurs poignées pour créer un flux.</p>
    <section v-for="group in groups" :key="group.key" class="palette-group">
      <button class="palette-group-title" @click="collapsed[group.key] = !collapsed[group.key]">
        <span class="chevron">{{ collapsed[group.key] && !search ? '▸' : '▾' }}</span>
        <span :style="{ color: group.color }">{{ group.label }}</span>
      </button>
      <div v-show="!collapsed[group.key] || search" class="palette-items">
        <div
          v-for="item in group.items"
          :key="item.kind + item.value"
          class="palette-item"
          draggable="true"
          :title="item.description"
          @dragstart="onDragStart($event, item)"
        >
          <Icon :name="item.icon" :size="16" :color="group.color" />
          <span>{{ item.label }}</span>
        </div>
      </div>
    </section>
  </aside>
</template>
