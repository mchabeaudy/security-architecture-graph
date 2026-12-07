<script setup lang="ts">
// Liste de chaînes éditée en texte : séparateur virgule (inline) ou une valeur par ligne (multiline).
import { ref, watch } from 'vue'

const props = withDefaults(defineProps<{ multiline?: boolean; placeholder?: string }>(), { multiline: false })
const model = defineModel<string[]>({ required: true })
const separator = props.multiline ? '\n' : ', '
const text = ref(model.value.join(separator))

watch(model, (value) => {
  if (parse(text.value).join('|') !== value.join('|')) text.value = value.join(separator)
})

function parse(value: string): string[] {
  return value
    .split(props.multiline ? /\n/ : /,/)
    .map((v) => v.trim())
    .filter(Boolean)
}

function commit() {
  const parsed = parse(text.value)
  if (parsed.join('|') !== model.value.join('|')) model.value = parsed
}
</script>

<template>
  <textarea v-if="multiline" v-model="text" rows="3" :placeholder="placeholder" @input="commit" />
  <input v-else v-model="text" :placeholder="placeholder ?? 'valeur1, valeur2'" @input="commit" />
</template>
