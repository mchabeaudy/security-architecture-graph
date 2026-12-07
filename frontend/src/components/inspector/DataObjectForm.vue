<script setup lang="ts">
import { computed } from 'vue'
import { label, state } from '../../editor'
import type { DataObject } from '../../types'
import EnumSelect from '../ui/EnumSelect.vue'
import Field from '../ui/Field.vue'
import ListInput from '../ui/ListInput.vue'
import PropertiesEditor from '../ui/PropertiesEditor.vue'

const props = defineProps<{ data: DataObject }>()
const holders = computed(() =>
  state.model!.components.flatMap((c) =>
    c.dataUsages.filter((u) => u.dataObjectId === props.data.id).map((u) => ({ component: c, role: u.role })),
  ),
)
const flows = computed(() => state.model!.flows.filter((f) => f.dataObjectIds.includes(props.data.id)))
const highlighted = computed(() => state.highlight?.kind === 'dataObject' && state.highlight.id === props.data.id)

function toggleHighlight() {
  state.highlight = highlighted.value ? null : { kind: 'dataObject', id: props.data.id }
}
</script>

<template>
  <div class="form">
    <h3>Donnée <code>{{ data.id }}</code></h3>
    <button class="btn small" :class="{ primary: highlighted }" @click="toggleHighlight">
      {{ highlighted ? 'Masquer le lignage' : 'Afficher le lignage sur le diagramme' }}
    </button>
    <Field label="Nom"><input v-model="data.name" /></Field>
    <div class="row">
      <Field label="Catégorie"><EnumSelect v-model="data.category" list="dataCategories" /></Field>
      <Field label="Classification"><EnumSelect v-model="data.classification" list="classifications" /></Field>
    </div>
    <Field label="Couleur"><input :value="data.color ?? '#777777'" type="color" @input="data.color = ($event.target as HTMLInputElement).value" /></Field>
    <Field label="Description"><textarea v-model="data.description" rows="3" /></Field>
    <Field label="Responsable (data owner)"><input v-model="data.owner" /></Field>
    <div class="row">
      <Field label="Format"><input v-model="data.format" placeholder="JSON, Avro, CSV…" /></Field>
      <Field label="Rétention"><input v-model="data.retention" /></Field>
    </div>
    <Field label="Réglementations"><ListInput v-model="data.regulations" placeholder="RGPD, PCI-DSS, HDS…" /></Field>
    <Field label="Tags"><ListInput v-model="data.tags" /></Field>
    <Field label="Propriétés libres"><PropertiesEditor v-model="data.properties" /></Field>
    <h4>Lignage</h4>
    <ul class="flow-list">
      <li v-for="h in holders" :key="h.component.id + h.role">
        <strong>{{ label('dataRoles', h.role) }}</strong> : {{ h.component.name }}
      </li>
      <li v-for="f in flows" :key="f.id" class="muted">
        Circule : {{ state.model!.components.find((c) => c.id === f.sourceId)?.name }} →
        {{ state.model!.components.find((c) => c.id === f.targetId)?.name }}
      </li>
      <li v-if="!holders.length && !flows.length" class="muted">Utilisée nulle part.</li>
    </ul>
  </div>
</template>
