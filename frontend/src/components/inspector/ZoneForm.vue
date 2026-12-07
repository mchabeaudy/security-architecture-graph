<script setup lang="ts">
import { computed } from 'vue'
import { assignZoneParent, catalog, state } from '../../editor'
import { descendantZoneIds } from '../../graph'
import type { Zone } from '../../types'
import EnumSelect from '../ui/EnumSelect.vue'
import Field from '../ui/Field.vue'
import ListInput from '../ui/ListInput.vue'
import PropertiesEditor from '../ui/PropertiesEditor.vue'

const props = defineProps<{ zone: Zone }>()
const parents = computed(() => {
  const excluded = descendantZoneIds(state.model!.zones, props.zone.id)
  return state.model!.zones.filter((z) => z.id !== props.zone.id && !excluded.has(z.id))
})
const content = computed(() => state.model!.components.filter((c) => c.zoneId === props.zone.id))
</script>

<template>
  <div class="form">
    <h3>Zone <code>{{ zone.id }}</code></h3>
    <Field label="Nom"><input v-model="zone.name" /></Field>
    <Field label="Nature"><EnumSelect v-model="zone.kind" list="zoneKinds" /></Field>
    <Field label="Niveau de confiance" hint="Hérité de la zone parente si non renseigné. Un flux entre niveaux différents franchit une frontière de confiance.">
      <EnumSelect v-model="zone.trustLevel" list="trustLevels" empty-label="— hérité —" />
    </Field>
    <Field label="Zone parente">
      <select :value="zone.parentId ?? ''" @change="assignZoneParent(zone, ($event.target as HTMLSelectElement).value || null)">
        <option value="">— aucune —</option>
        <option v-for="z in parents" :key="z.id" :value="z.id">{{ z.name }}</option>
      </select>
    </Field>
    <Field label="Fournisseur / hébergeur">
      <input v-model="zone.provider" list="providers" />
      <datalist id="providers"><option v-for="p in catalog?.cloudProviderSuggestions" :key="p" :value="p" /></datalist>
    </Field>
    <Field label="Responsable"><input v-model="zone.owner" /></Field>
    <Field label="Description"><textarea v-model="zone.description" rows="3" /></Field>
    <Field label="Couleur de bordure"><input :value="zone.color ?? '#1565c0'" type="color" @input="zone.color = ($event.target as HTMLInputElement).value" /></Field>
    <Field label="Tags"><ListInput v-model="zone.tags" /></Field>
    <Field label="Propriétés libres"><PropertiesEditor v-model="zone.properties" /></Field>
    <p class="muted small">{{ content.length }} composant(s) directement dans la zone.</p>
  </div>
</template>
