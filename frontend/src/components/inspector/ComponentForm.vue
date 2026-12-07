<script setup lang="ts">
import { computed } from 'vue'
import { assignComponentZone, label, select, state } from '../../editor'
import type { Component } from '../../types'
import EnumSelect from '../ui/EnumSelect.vue'
import Field from '../ui/Field.vue'
import ListInput from '../ui/ListInput.vue'
import PropertiesEditor from '../ui/PropertiesEditor.vue'

const props = defineProps<{ component: Component }>()
const model = computed(() => state.model!)
const inbound = computed(() => model.value.flows.filter((f) => f.targetId === props.component.id))
const outbound = computed(() => model.value.flows.filter((f) => f.sourceId === props.component.id))
const name = (id: string) => model.value.components.find((c) => c.id === id)?.name ?? id

function addUsage() {
  const first = model.value.dataObjects[0]
  if (first) props.component.dataUsages.push({ dataObjectId: first.id, role: 'CONSUMES' })
}
</script>

<template>
  <div class="form">
    <h3>Composant <code>{{ component.id }}</code></h3>
    <Field label="Nom"><input v-model="component.name" /></Field>
    <Field label="Type"><EnumSelect v-model="component.type" list="componentTypes" :allow-empty="false" /></Field>
    <Field label="Technologie / produit"><input v-model="component.technology" placeholder="ex. Spring Boot, PostgreSQL 16, SAP ECC" /></Field>
    <Field label="Zone">
      <select :value="component.zoneId ?? ''" @change="assignComponentZone(component, ($event.target as HTMLSelectElement).value || null)">
        <option value="">— hors zone —</option>
        <option v-for="z in model.zones" :key="z.id" :value="z.id">{{ z.name }}</option>
      </select>
    </Field>
    <Field label="Description"><textarea v-model="component.description" rows="3" /></Field>
    <Field label="Responsable"><input v-model="component.owner" placeholder="équipe ou personne" /></Field>
    <div class="row">
      <Field label="Criticité"><EnumSelect v-model="component.criticality" list="criticalities" /></Field>
      <Field label="Cycle de vie"><EnumSelect v-model="component.lifecycle" list="lifecycles" /></Field>
    </div>
    <Field label="Hébergement"><EnumSelect v-model="component.hosting" list="hostingModels" /></Field>

    <h4>Données détenues ou manipulées</h4>
    <p v-if="!model.dataObjects.length" class="muted small">Créez d'abord des objets de données (onglet Données).</p>
    <div v-for="(usage, index) in component.dataUsages" :key="index" class="usage-row">
      <select v-model="usage.dataObjectId">
        <option v-for="d in model.dataObjects" :key="d.id" :value="d.id">{{ d.name }}</option>
      </select>
      <EnumSelect v-model="usage.role" list="dataRoles" :allow-empty="false" />
      <button class="icon-btn" title="Retirer" @click="component.dataUsages.splice(index, 1)">×</button>
      <input v-model="usage.description" class="usage-desc" placeholder="précision (facultatif)" />
    </div>
    <button v-if="model.dataObjects.length" class="link-btn" @click="addUsage">+ donnée</button>

    <Field label="Tags"><ListInput v-model="component.tags" /></Field>
    <Field label="Propriétés libres"><PropertiesEditor v-model="component.properties" /></Field>

    <h4>Flux</h4>
    <ul class="flow-list">
      <li v-for="f in inbound" :key="f.id">
        <a href="#" @click.prevent="select({ kind: 'flow', id: f.id })">← {{ name(f.sourceId) }}</a>
        <span class="muted"> {{ f.name || label('interactionStyles', f.interaction) }}</span>
      </li>
      <li v-for="f in outbound" :key="f.id">
        <a href="#" @click.prevent="select({ kind: 'flow', id: f.id })">→ {{ name(f.targetId) }}</a>
        <span class="muted"> {{ f.name || label('interactionStyles', f.interaction) }}</span>
      </li>
      <li v-if="!inbound.length && !outbound.length" class="muted">Aucun flux.</li>
    </ul>
  </div>
</template>
