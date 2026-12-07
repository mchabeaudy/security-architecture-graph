<script setup lang="ts">
import type { ArchitectureModel } from '../../types'
import Field from '../ui/Field.vue'
import ListInput from '../ui/ListInput.vue'
import PropertiesEditor from '../ui/PropertiesEditor.vue'

defineProps<{ model: ArchitectureModel }>()
</script>

<template>
  <div class="form">
    <h3>Modèle</h3>
    <p class="muted small">Contexte documentaire repris tel quel dans les exports. Sélectionnez un élément du canevas pour l'éditer.</p>
    <Field label="Nom"><input v-model="model.name" /></Field>
    <Field label="Version"><input v-model="model.version" placeholder="1.0" /></Field>
    <Field label="Description"><textarea v-model="model.description" rows="3" /></Field>
    <Field label="Tags"><ListInput v-model="model.tags" /></Field>
    <h4>Contexte</h4>
    <Field label="Objectif" hint="Pourquoi ce modèle existe : ce que le document doit expliquer."><textarea v-model="model.context.purpose" rows="2" /></Field>
    <Field label="Périmètre"><textarea v-model="model.context.scope" rows="2" /></Field>
    <Field label="Parties prenantes (une par ligne)"><ListInput v-model="model.context.stakeholders" multiline /></Field>
    <Field label="Hypothèses (une par ligne)"><ListInput v-model="model.context.assumptions" multiline /></Field>
    <Field label="Contraintes (une par ligne)"><ListInput v-model="model.context.constraints" multiline /></Field>
    <Field label="Glossaire (une entrée par ligne)"><ListInput v-model="model.context.glossary" multiline /></Field>
    <Field label="Propriétés libres"><PropertiesEditor v-model="model.properties" /></Field>
  </div>
</template>
