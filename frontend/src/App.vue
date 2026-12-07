<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { closeModel, loadCatalog, openModel, state } from './editor'
import Editor from './components/Editor.vue'
import ModelList from './components/ModelList.vue'

// Navigation par hash : #/ (liste) et #/m/<id> (éditeur).
const route = ref<{ name: 'list' } | { name: 'editor'; id: string }>({ name: 'list' })
const error = ref('')
const ready = ref(false)

async function applyHash() {
  const match = location.hash.match(/^#\/m\/([^/]+)$/)
  if (match) {
    const id = decodeURIComponent(match[1])
    try {
      await openModel(id)
      route.value = { name: 'editor', id }
      error.value = ''
    } catch (e) {
      error.value = `Impossible d'ouvrir ${id} : ${(e as Error).message}`
      location.hash = '#/'
    }
  } else {
    closeModel()
    route.value = { name: 'list' }
  }
}

function back() {
  location.hash = '#/'
}

function open(id: string) {
  location.hash = `#/m/${encodeURIComponent(id)}`
}

onMounted(async () => {
  try {
    await loadCatalog()
    ready.value = true
  } catch (e) {
    error.value = 'Serveur injoignable : ' + (e as Error).message
  }
  window.addEventListener('hashchange', applyHash)
  await applyHash()
})
onBeforeUnmount(() => window.removeEventListener('hashchange', applyHash))
</script>

<template>
  <p v-if="error" class="banner error">{{ error }}</p>
  <template v-if="ready">
    <Editor v-if="route.name === 'editor' && state.model" @back="back" />
    <ModelList v-else-if="route.name === 'list'" @open="open" />
  </template>
</template>
