<script setup lang="ts">
import { computed } from 'vue'
import { catalog } from '../../editor'
import type { Catalog, CatalogEntry } from '../../types'

const props = withDefaults(defineProps<{ list: keyof Catalog; allowEmpty?: boolean; emptyLabel?: string }>(), {
  allowEmpty: true,
  emptyLabel: '— non renseigné —',
})
const model = defineModel<string | null | undefined>()
const entries = computed(() => (catalog.value?.[props.list] ?? []) as CatalogEntry[])
const groups = computed(() => {
  if (props.list !== 'componentTypes' || !catalog.value) return null
  return catalog.value.componentCategories.map((cat) => ({
    label: cat.label,
    entries: entries.value.filter((e) => e.category === cat.value),
  }))
})
const description = computed(() => entries.value.find((e) => e.value === model.value)?.description ?? '')
</script>

<template>
  <select :value="model ?? ''" :title="description" @change="model = ($event.target as HTMLSelectElement).value || null">
    <option v-if="allowEmpty" value="">{{ emptyLabel }}</option>
    <template v-if="groups">
      <optgroup v-for="g in groups" :key="g.label" :label="g.label">
        <option v-for="e in g.entries" :key="e.value" :value="e.value" :title="e.description">{{ e.label }}</option>
      </optgroup>
    </template>
    <template v-else>
      <option v-for="e in entries" :key="e.value" :value="e.value" :title="e.description">{{ e.label }}</option>
    </template>
  </select>
</template>
