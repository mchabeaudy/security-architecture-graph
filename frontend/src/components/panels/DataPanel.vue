<script setup lang="ts">
import { addDataObject, label, select, state } from '../../editor'
import { CLASSIFICATION_COLORS } from '../../graph'
</script>

<template>
  <div class="panel">
    <div class="panel-head">
      <h3>Objets de données</h3>
      <button class="btn small primary" @click="addDataObject">+ Donnée</button>
    </div>
    <p class="muted small">Données transverses (entités, événements, documents) : rattachez-les aux flux et aux composants pour en suivre le lignage.</p>
    <ul class="entity-list">
      <li
        v-for="d in state.model!.dataObjects"
        :key="d.id"
        :class="{ active: state.selection?.id === d.id, lit: state.highlight?.id === d.id }"
        @click="select({ kind: 'dataObject', id: d.id })"
      >
        <span class="swatch" :style="{ background: d.color || '#777' }" />
        <span class="entity-name">{{ d.name }}</span>
        <span class="tag" :style="{ color: CLASSIFICATION_COLORS[d.classification ?? ''] }">{{ label('classifications', d.classification) }}</span>
        <button
          class="icon-btn"
          :title="state.highlight?.id === d.id ? 'Masquer le lignage' : 'Afficher le lignage'"
          @click.stop="state.highlight = state.highlight?.id === d.id ? null : { kind: 'dataObject', id: d.id }"
        >
          ◎
        </button>
      </li>
    </ul>
  </div>
</template>
