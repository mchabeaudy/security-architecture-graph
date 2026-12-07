<script setup lang="ts">
import { computed } from 'vue'
import { catalog, state } from '../../editor'
import type { Flow } from '../../types'
import EnumSelect from '../ui/EnumSelect.vue'
import Field from '../ui/Field.vue'
import ListInput from '../ui/ListInput.vue'
import PropertiesEditor from '../ui/PropertiesEditor.vue'

const props = defineProps<{ flow: Flow }>()
const model = computed(() => state.model!)

function toggleData(id: string) {
  const ids = props.flow.dataObjectIds
  const index = ids.indexOf(id)
  if (index >= 0) ids.splice(index, 1)
  else ids.push(id)
}

function reverse() {
  const source = props.flow.sourceId
  props.flow.sourceId = props.flow.targetId
  props.flow.targetId = source
  state.graphVersion++
}
</script>

<template>
  <div class="form">
    <h3>Flux <code>{{ flow.id }}</code></h3>
    <div class="row">
      <Field label="Source">
        <select v-model="flow.sourceId">
          <option v-for="c in model.components" :key="c.id" :value="c.id">{{ c.name }}</option>
        </select>
      </Field>
      <button class="icon-btn swap" title="Inverser le sens" @click="reverse">⇄</button>
      <Field label="Cible">
        <select v-model="flow.targetId">
          <option v-for="c in model.components" :key="c.id" :value="c.id">{{ c.name }}</option>
        </select>
      </Field>
    </div>
    <Field label="Nom"><input v-model="flow.name" placeholder="ex. Publication OrderPlaced" /></Field>
    <Field label="Description"><textarea v-model="flow.description" rows="2" /></Field>
    <Field label="Interaction"><EnumSelect v-model="flow.interaction" list="interactionStyles" /></Field>
    <div class="row">
      <Field label="Protocole">
        <input v-model="flow.protocol" list="protocols" />
        <datalist id="protocols"><option v-for="p in catalog?.protocolSuggestions" :key="p" :value="p" /></datalist>
      </Field>
      <Field label="Canal" hint="Topic, file, endpoint, chemin SFTP…"><input v-model="flow.channel" /></Field>
    </div>
    <label class="checkbox"><input v-model="flow.bidirectional" type="checkbox" /> Bidirectionnel</label>

    <h4>Données transportées</h4>
    <div class="chips">
      <button
        v-for="d in model.dataObjects"
        :key="d.id"
        class="chip"
        :class="{ active: flow.dataObjectIds.includes(d.id) }"
        :style="{ '--chip': d.color || '#777' }"
        @click="toggleData(d.id)"
      >
        {{ d.name }}
      </button>
      <span v-if="!model.dataObjects.length" class="muted small">Aucun objet de données défini.</span>
    </div>

    <h4>Sécurité</h4>
    <div class="row">
      <Field label="Chiffrement"><EnumSelect v-model="flow.encryption" list="encryptionLevels" /></Field>
      <Field label="Authentification"><EnumSelect v-model="flow.authentication" list="authenticationMethods" /></Field>
    </div>
    <Field label="Portée" hint="Laisser vide pour la déduire des zones et types des extrémités.">
      <EnumSelect v-model="flow.scope" list="flowScopes" empty-label="— déduite automatiquement —" />
    </Field>

    <h4>Exploitation</h4>
    <div class="row">
      <Field label="Fréquence"><input v-model="flow.frequency" placeholder="temps réel, quotidien…" /></Field>
      <Field label="Volume"><input v-model="flow.volume" placeholder="10k msg/j, 2 Go…" /></Field>
    </div>
    <Field label="Cycle de vie"><EnumSelect v-model="flow.lifecycle" list="lifecycles" /></Field>
    <Field label="Tags"><ListInput v-model="flow.tags" /></Field>
    <Field label="Propriétés libres"><PropertiesEditor v-model="flow.properties" /></Field>
  </div>
</template>
