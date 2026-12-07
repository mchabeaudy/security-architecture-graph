<script setup lang="ts">
import { computed } from 'vue'
import { deleteElement, state } from '../../editor'
import ComponentForm from './ComponentForm.vue'
import DataObjectForm from './DataObjectForm.vue'
import FlowForm from './FlowForm.vue'
import ModelForm from './ModelForm.vue'
import ScenarioForm from './ScenarioForm.vue'
import ZoneForm from './ZoneForm.vue'

const model = computed(() => state.model!)
const selected = computed(() => {
  const s = state.selection
  if (!s) return null
  switch (s.kind) {
    case 'zone':
      return model.value.zones.find((z) => z.id === s.id)
    case 'component':
      return model.value.components.find((c) => c.id === s.id)
    case 'flow':
      return model.value.flows.find((f) => f.id === s.id)
    case 'dataObject':
      return model.value.dataObjects.find((d) => d.id === s.id)
    case 'scenario':
      return model.value.scenarios.find((d) => d.id === s.id)
  }
  return null
})
</script>

<template>
  <div class="inspector">
    <template v-if="state.selection && selected">
      <ZoneForm v-if="state.selection.kind === 'zone'" :key="selected.id" :zone="selected as any" />
      <ComponentForm v-else-if="state.selection.kind === 'component'" :key="selected.id" :component="selected as any" />
      <FlowForm v-else-if="state.selection.kind === 'flow'" :key="selected.id" :flow="selected as any" />
      <DataObjectForm v-else-if="state.selection.kind === 'dataObject'" :key="selected.id" :data="selected as any" />
      <ScenarioForm v-else-if="state.selection.kind === 'scenario'" :key="selected.id" :scenario="selected as any" />
      <div class="inspector-actions">
        <button class="btn" @click="state.selection = null">Fermer</button>
        <button class="btn danger" @click="deleteElement(state.selection!)">Supprimer</button>
      </div>
    </template>
    <ModelForm v-else :model="model" />
  </div>
</template>
