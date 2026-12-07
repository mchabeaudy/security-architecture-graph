<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { api } from '../../api'
import { select, state } from '../../editor'
import type { ModelAnalysis, Selection } from '../../types'
import { SEVERITY_COLORS } from '../../visuals'

const analysis = ref<ModelAnalysis | null>(null)
const error = ref('')
const filter = ref<string>('')

async function refresh() {
  if (!state.model) return
  try {
    analysis.value = await api.analysis(state.model.id)
    error.value = ''
  } catch (e) {
    error.value = (e as Error).message
  }
}

watch(() => state.model?.revision, refresh, { immediate: true })

const findings = computed(() => (analysis.value?.findings ?? []).filter((f) => !filter.value || f.severity === filter.value))
const counts = computed(() => {
  const result: Record<string, number> = {}
  for (const f of analysis.value?.findings ?? []) result[f.severity] = (result[f.severity] ?? 0) + 1
  return result
})

function focus(id: string) {
  const m = state.model!
  const selection: Selection = m.zones.some((z) => z.id === id)
    ? { kind: 'zone', id }
    : m.components.some((c) => c.id === id)
      ? { kind: 'component', id }
      : m.flows.some((f) => f.id === id)
        ? { kind: 'flow', id }
        : m.dataObjects.some((d) => d.id === id)
          ? { kind: 'dataObject', id }
          : null
  select(selection)
}
</script>

<template>
  <div class="panel">
    <div class="panel-head">
      <h3>Analyse</h3>
      <button class="btn small" @click="refresh">Actualiser</button>
    </div>
    <p class="muted small">Calculée par le serveur à chaque enregistrement : frontières de confiance, données sensibles, manques de modélisation.</p>
    <p v-if="error" class="error">{{ error }}</p>
    <template v-if="analysis">
      <div class="severity-filter">
        <button :class="{ active: !filter }" @click="filter = ''">Tous ({{ analysis.findings.length }})</button>
        <button
          v-for="s in ['HIGH', 'MEDIUM', 'LOW', 'INFO']"
          :key="s"
          :class="{ active: filter === s }"
          :style="{ color: SEVERITY_COLORS[s] }"
          @click="filter = filter === s ? '' : s"
        >
          {{ s }} ({{ counts[s] ?? 0 }})
        </button>
      </div>
      <p class="small">Franchissements de frontière de confiance : <strong>{{ analysis.statistics.trustBoundaryCrossings }}</strong></p>
      <ul class="findings">
        <li v-for="(f, i) in findings" :key="i" @click="focus(f.elementIds[0])">
          <span class="severity" :style="{ background: SEVERITY_COLORS[f.severity] }">{{ f.severity }}</span>
          <div>
            <div>{{ f.message }}</div>
            <code class="muted small">{{ f.code }}</code>
          </div>
        </li>
      </ul>
    </template>
  </div>
</template>
