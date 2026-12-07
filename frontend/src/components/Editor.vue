<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  autoLayout,
  canRedo,
  canUndo,
  deleteElement,
  redo,
  reloadKeepingSelection,
  save,
  state,
  undo,
} from '../editor'
import Canvas from './canvas/Canvas.vue'
import Inspector from './inspector/Inspector.vue'
import Palette from './Palette.vue'
import AnalysisPanel from './panels/AnalysisPanel.vue'
import DataPanel from './panels/DataPanel.vue'
import ExportPanel from './panels/ExportPanel.vue'
import ScenariosPanel from './panels/ScenariosPanel.vue'

defineEmits<{ back: [] }>()

const canvas = ref<InstanceType<typeof Canvas> | null>(null)
const tab = ref<'properties' | 'data' | 'scenarios' | 'analysis' | 'export'>('properties')
const tabs = [
  { key: 'properties', label: 'Propriétés' },
  { key: 'data', label: 'Données' },
  { key: 'scenarios', label: 'Scénarios' },
  { key: 'analysis', label: 'Analyse' },
  { key: 'export', label: 'Export' },
] as const

const status = computed(() => {
  if (state.conflict) return 'Conflit'
  if (state.saving) return 'Enregistrement…'
  if (state.error) return 'Erreur'
  if (state.dirty) return 'Modifié'
  return `Enregistré · rév. ${state.model?.revision}`
})

const highlightLabel = computed(() => {
  const h = state.highlight
  if (!h || !state.model) return ''
  if (h.kind === 'dataObject') return 'Lignage : ' + (state.model.dataObjects.find((d) => d.id === h.id)?.name ?? '')
  return 'Scénario : ' + (state.model.scenarios.find((s) => s.id === h.id)?.name ?? '')
})

function capture() {
  return canvas.value!.capture()
}

function onKey(event: KeyboardEvent) {
  const target = event.target as HTMLElement
  const typing = ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName) || target.isContentEditable
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
    event.preventDefault()
    void save()
    return
  }
  if (typing) return
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'z') {
    event.preventDefault()
    if (event.shiftKey) redo()
    else undo()
  } else if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'y') {
    event.preventDefault()
    redo()
  } else if ((event.key === 'Delete' || event.key === 'Backspace') && state.selection) {
    event.preventDefault()
    deleteElement(state.selection)
  } else if (event.key === 'Escape') {
    state.selection = null
    state.highlight = null
  }
}

function onSelectionChange() {
  if (state.selection && ['zone', 'component', 'flow'].includes(state.selection.kind)) tab.value = 'properties'
}

onMounted(() => window.addEventListener('keydown', onKey))
onBeforeUnmount(() => window.removeEventListener('keydown', onKey))

watch(() => state.selection, onSelectionChange)
watch(
  () => state.selection?.kind,
  (kind) => {
    if (kind === 'dataObject' && tab.value !== 'data') tab.value = 'properties'
    if (kind === 'scenario' && tab.value !== 'scenarios') tab.value = 'properties'
  },
)
</script>

<template>
  <div class="editor">
    <header class="toolbar">
      <button class="btn" title="Retour à la liste" @click="$emit('back')">← Modèles</button>
      <input v-model="state.model!.name" class="title-input" aria-label="Nom du modèle" />
      <span class="status" :class="{ warn: state.dirty || state.saving, error: state.error || state.conflict }">{{ status }}</span>
      <div class="toolbar-spacer" />
      <button class="btn" :disabled="!canUndo()" title="Annuler (Ctrl+Z)" @click="undo">↶</button>
      <button class="btn" :disabled="!canRedo()" title="Rétablir (Ctrl+Y)" @click="redo">↷</button>
      <button class="btn" title="Réorganiser automatiquement tout le diagramme" @click="autoLayout">Disposition auto</button>
      <button class="btn" title="Ajuster la vue" @click="canvas?.fitView({ padding: 0.1 })">Ajuster</button>
    </header>
    <div v-if="state.conflict" class="banner error">
      Le modèle a été modifié par un autre client pendant que vous l'éditiez.
      <button class="btn small" @click="reloadKeepingSelection">Recharger la version serveur</button>
    </div>
    <div v-if="state.error" class="banner error">
      {{ state.error }}
      <ul v-if="state.issues.length">
        <li v-for="(issue, i) in state.issues" :key="i">{{ issue.elementId }} · {{ issue.field }} : {{ issue.message }}</li>
      </ul>
    </div>
    <div v-if="state.remoteNotice" class="banner info">{{ state.remoteNotice }}</div>
    <div class="workspace">
      <Palette />
      <main class="canvas-area">
        <div v-if="highlightLabel" class="highlight-pill">
          {{ highlightLabel }} <button class="icon-btn" @click="state.highlight = null">×</button>
        </div>
        <Canvas ref="canvas" />
        <div class="legend">
          <span><i class="line solid" /> synchrone</span>
          <span><i class="line dashed" /> asynchrone</span>
          <span><i class="line dotted" /> streaming</span>
          <span><i class="line dashdot" /> batch / fichier</span>
          <span><i class="dot" style="background: #2e7d32" /> public</span>
          <span><i class="dot" style="background: #1565c0" /> interne</span>
          <span><i class="dot" style="background: #e65100" /> confidentiel</span>
          <span><i class="dot" style="background: #b71c1c" /> secret</span>
        </div>
      </main>
      <aside class="sidebar">
        <nav class="tabs">
          <button v-for="t in tabs" :key="t.key" :class="{ active: tab === t.key }" @click="tab = t.key">{{ t.label }}</button>
        </nav>
        <div class="sidebar-content">
          <Inspector v-if="tab === 'properties'" />
          <template v-else-if="tab === 'data'">
            <DataPanel />
            <Inspector v-if="state.selection?.kind === 'dataObject'" />
          </template>
          <template v-else-if="tab === 'scenarios'">
            <ScenariosPanel />
            <Inspector v-if="state.selection?.kind === 'scenario'" />
          </template>
          <AnalysisPanel v-else-if="tab === 'analysis'" />
          <ExportPanel v-else-if="tab === 'export'" :capture="capture" />
        </div>
      </aside>
    </div>
  </div>
</template>
