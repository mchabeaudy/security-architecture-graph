<script setup lang="ts">
defineProps<{ label: string; hint?: string }>()
</script>

<template>
  <label class="field">
    <span class="field-label" :title="hint">{{ label }}<span v-if="hint" class="hint-mark">?</span></span>
    <slot />
  </label>
</template>
