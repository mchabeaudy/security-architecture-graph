<script setup lang="ts">
import { computed } from 'vue'
import { ICON_PATHS } from '../../visuals'

const props = withDefaults(defineProps<{ name: string; size?: number; color?: string }>(), {
  size: 18,
  color: 'currentColor',
})
const path = computed(() => ICON_PATHS[props.name] ?? ICON_PATHS.box)
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    :stroke="color"
    stroke-width="1.8"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <path :d="path" />
  </svg>
</template>
