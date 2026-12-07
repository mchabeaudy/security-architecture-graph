<script setup lang="ts">
import { computed, ref } from 'vue'
import { state } from '../../editor'
import type { Flow, Scenario } from '../../types'
import Field from '../ui/Field.vue'

const props = defineProps<{ scenario: Scenario }>()
const model = computed(() => state.model!)
const newFlow = ref('')
const highlighted = computed(() => state.highlight?.kind === 'scenario' && state.highlight.id === props.scenario.id)

function flowLabel(flow?: Flow) {
  if (!flow) return '(flux supprimé)'
  const name = (id: string) => model.value.components.find((c) => c.id === id)?.name ?? id
  return `${name(flow.sourceId)} → ${name(flow.targetId)}${flow.name ? ' : ' + flow.name : ''}`
}

function addStep() {
  if (!newFlow.value) return
  props.scenario.steps.push({ flowId: newFlow.value })
  newFlow.value = ''
}

function move(index: number, delta: number) {
  const steps = props.scenario.steps
  const target = index + delta
  if (target < 0 || target >= steps.length) return
  const [step] = steps.splice(index, 1)
  steps.splice(target, 0, step)
}
</script>

<template>
  <div class="form">
    <h3>Scénario <code>{{ scenario.id }}</code></h3>
    <button class="btn small" :class="{ primary: highlighted }" @click="state.highlight = highlighted ? null : { kind: 'scenario', id: scenario.id }">
      {{ highlighted ? 'Masquer sur le diagramme' : 'Afficher sur le diagramme' }}
    </button>
    <Field label="Nom"><input v-model="scenario.name" /></Field>
    <Field label="Description"><textarea v-model="scenario.description" rows="3" /></Field>
    <h4>Étapes</h4>
    <ol class="steps">
      <li v-for="(step, index) in scenario.steps" :key="index">
        <div class="step-line">
          <select v-model="step.flowId">
            <option v-for="f in model.flows" :key="f.id" :value="f.id">{{ flowLabel(f) }}</option>
          </select>
          <button class="icon-btn" title="Monter" @click="move(index, -1)">↑</button>
          <button class="icon-btn" title="Descendre" @click="move(index, 1)">↓</button>
          <button class="icon-btn" title="Retirer" @click="scenario.steps.splice(index, 1)">×</button>
        </div>
        <input v-model="step.description" placeholder="commentaire de l'étape (facultatif)" />
      </li>
    </ol>
    <div class="step-line">
      <select v-model="newFlow">
        <option value="">— ajouter un flux —</option>
        <option v-for="f in model.flows" :key="f.id" :value="f.id">{{ flowLabel(f) }}</option>
      </select>
      <button class="btn small" :disabled="!newFlow" @click="addStep">Ajouter</button>
    </div>
  </div>
</template>
