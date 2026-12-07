<script setup lang="ts">
// Propriétés libres clé/valeur (métadonnées non prévues par le modèle : dépôt, SLA, coût, lien de documentation...).
import { ref, watch } from 'vue'

const model = defineModel<Record<string, string>>({ required: true })
const rows = ref<{ key: string; value: string }[]>([])

watch(
  model,
  (value) => {
    const current = Object.fromEntries(rows.value.filter((r) => r.key.trim()).map((r) => [r.key.trim(), r.value]))
    if (JSON.stringify(current) !== JSON.stringify(value)) {
      rows.value = Object.entries(value ?? {}).map(([key, v]) => ({ key, value: v }))
    }
  },
  { immediate: true },
)

function commit() {
  model.value = Object.fromEntries(rows.value.filter((r) => r.key.trim()).map((r) => [r.key.trim(), r.value]))
}

function add() {
  rows.value.push({ key: '', value: '' })
}

function remove(index: number) {
  rows.value.splice(index, 1)
  commit()
}
</script>

<template>
  <div class="kv">
    <div v-for="(row, index) in rows" :key="index" class="kv-row">
      <input v-model="row.key" placeholder="clé" @input="commit" />
      <input v-model="row.value" placeholder="valeur" @input="commit" />
      <button class="icon-btn" title="Supprimer" @click.prevent="remove(index)">×</button>
    </div>
    <button class="link-btn" @click.prevent="add">+ propriété</button>
  </div>
</template>
