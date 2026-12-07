<script setup lang="ts">
import { addScenario, select, state } from '../../editor'
</script>

<template>
  <div class="panel">
    <div class="panel-head">
      <h3>Scénarios</h3>
      <button class="btn small primary" @click="addScenario">+ Scénario</button>
    </div>
    <p class="muted small">Parcours ordonnés de flux (cas d'usage, processus) : chaque scénario devient une section narrative ou un diagramme de séquence.</p>
    <ul class="entity-list">
      <li
        v-for="s in state.model!.scenarios"
        :key="s.id"
        :class="{ active: state.selection?.id === s.id, lit: state.highlight?.id === s.id }"
        @click="select({ kind: 'scenario', id: s.id })"
      >
        <span class="entity-name">{{ s.name }}</span>
        <span class="tag">{{ s.steps.length }} étapes</span>
        <button
          class="icon-btn"
          title="Afficher sur le diagramme"
          @click.stop="state.highlight = state.highlight?.id === s.id ? null : { kind: 'scenario', id: s.id }"
        >
          ◎
        </button>
      </li>
    </ul>
  </div>
</template>
