<script setup lang="ts">
import { ref } from 'vue'
import { api } from '../../api'
import { save, state } from '../../editor'

const props = defineProps<{ capture: () => Promise<{ png: string; svg: string }> }>()
const preview = ref('')
const previewFormat = ref('')
const busy = ref(false)
const message = ref('')

const formats = [
  { key: 'bundle', label: 'Document bundle (JSON)', description: 'Export complet pour un outil de rédaction : vue résolue, analyse, lignage, scénarios, diagrammes.' },
  { key: 'markdown', label: 'Markdown', description: "Trame factuelle d'un dossier d'architecture." },
  { key: 'json', label: 'Modèle (JSON)', description: 'Modèle source, réimportable.' },
  { key: 'mermaid', label: 'Mermaid', description: 'Flowchart avec zones en sous-graphes.' },
  { key: 'plantuml', label: 'PlantUML', description: 'Diagramme de composants.' },
  { key: 'dot', label: 'Graphviz DOT', description: 'Graphe avec clusters.' },
  { key: 'zip', label: 'Archive complète (ZIP)', description: 'Tous les formats + image du diagramme.' },
]

async function show(format: string) {
  if (format === 'zip') return
  if (state.dirty) await save()
  previewFormat.value = format
  preview.value = await api.exportText(state.model!.id, format)
  if (typeof preview.value !== 'string') preview.value = JSON.stringify(preview.value, null, 2)
}

async function saveImage(download: boolean) {
  busy.value = true
  message.value = ''
  try {
    const { png, svg } = await props.capture()
    await api.snapshot(state.model!.id, png, svg)
    message.value = 'Image enregistrée : incluse dans les exports ZIP et Markdown.'
    if (download) {
      const link = document.createElement('a')
      link.href = png
      link.download = `${state.model!.id}.png`
      link.click()
    }
  } catch (e) {
    message.value = 'Échec du rendu : ' + (e as Error).message
  } finally {
    busy.value = false
  }
}

async function copy() {
  await navigator.clipboard.writeText(preview.value)
  message.value = 'Copié dans le presse-papiers.'
}
</script>

<template>
  <div class="panel">
    <h3>Exports</h3>
    <p class="muted small">
      Les exports sont aussi disponibles par l'API :
      <code>GET /api/models/{{ state.model!.id }}/export/&lt;format&gt;</code>
    </p>
    <div class="export-actions">
      <button class="btn primary" :disabled="busy" @click="saveImage(false)">Enregistrer l'image du diagramme</button>
      <button class="btn" :disabled="busy" @click="saveImage(true)">Télécharger PNG</button>
    </div>
    <p v-if="message" class="small">{{ message }}</p>
    <ul class="export-list">
      <li v-for="f in formats" :key="f.key">
        <div>
          <strong>{{ f.label }}</strong>
          <div class="muted small">{{ f.description }}</div>
        </div>
        <div class="export-buttons">
          <button v-if="f.key !== 'zip'" class="btn small" @click="show(f.key)">Aperçu</button>
          <a class="btn small" :href="api.exportUrl(state.model!.id, f.key)">Télécharger</a>
        </div>
      </li>
    </ul>
    <div v-if="preview" class="preview">
      <div class="panel-head">
        <strong>{{ previewFormat }}</strong>
        <span>
          <button class="btn small" @click="copy">Copier</button>
          <button class="btn small" @click="preview = ''">Fermer</button>
        </span>
      </div>
      <pre>{{ preview }}</pre>
    </div>
  </div>
</template>
