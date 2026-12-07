<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '../api'
import type { ModelSummary } from '../types'

const emit = defineEmits<{ open: [id: string] }>()
const models = ref<ModelSummary[]>([])
const error = ref('')
const newName = ref('')
const fileInput = ref<HTMLInputElement | null>(null)

async function refresh() {
  try {
    models.value = await api.list()
    error.value = ''
  } catch (e) {
    error.value = 'Serveur injoignable : ' + (e as Error).message
  }
}

async function create() {
  const model = await api.create({ name: newName.value.trim() || 'Nouveau modèle' })
  newName.value = ''
  emit('open', model.id)
}

async function duplicate(id: string) {
  await api.duplicate(id)
  await refresh()
}

async function remove(model: ModelSummary) {
  if (!confirm(`Supprimer définitivement « ${model.name} » ?`)) return
  await api.remove(model.id)
  await refresh()
}

async function importFile(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  try {
    const content = JSON.parse(await file.text())
    // Un document bundle contient le modèle source dans « model ».
    const model = content.format === 'sag-document-bundle' ? content.model : content
    const created = await api.create(model)
    emit('open', created.id)
  } catch (e) {
    error.value = 'Import impossible : ' + (e as Error).message
  } finally {
    if (fileInput.value) fileInput.value.value = ''
  }
}

onMounted(refresh)
</script>

<template>
  <div class="home">
    <header class="home-header">
      <div>
        <h1>Security Architecture Graph</h1>
        <p class="muted">
          Modélisez zones, composants, flux et données transverses ; exportez un modèle structuré pour produire vos documents
          d'architecture.
        </p>
      </div>
      <a class="btn" href="/api/guide" target="_blank">Guide de l'API</a>
    </header>
    <section class="home-actions">
      <form class="create" @submit.prevent="create">
        <input v-model="newName" placeholder="Nom du nouveau modèle" />
        <button class="btn primary" type="submit">Créer</button>
      </form>
      <button class="btn" @click="fileInput?.click()">Importer un JSON…</button>
      <input ref="fileInput" type="file" accept="application/json,.json" hidden @change="importFile" />
    </section>
    <p v-if="error" class="error">{{ error }}</p>
    <div class="model-grid">
      <article v-for="m in models" :key="m.id" class="model-card" @click="emit('open', m.id)">
        <h2>{{ m.name }}</h2>
        <p class="muted small">{{ m.description || 'Sans description' }}</p>
        <p class="counts">
          {{ m.zones }} zones · {{ m.components }} composants · {{ m.flows }} flux · {{ m.dataObjects }} données ·
          {{ m.scenarios }} scénarios
        </p>
        <p class="muted small">
          <code>{{ m.id }}</code> · rév. {{ m.revision }}
          <template v-if="m.updatedAt"> · {{ new Date(m.updatedAt).toLocaleString() }}</template>
        </p>
        <div class="card-actions" @click.stop>
          <button class="btn small" @click="emit('open', m.id)">Ouvrir</button>
          <button class="btn small" @click="duplicate(m.id)">Dupliquer</button>
          <a class="btn small" :href="api.exportUrl(m.id, 'zip')">ZIP</a>
          <button class="btn small danger" @click="remove(m)">Supprimer</button>
        </div>
      </article>
    </div>
  </div>
</template>
