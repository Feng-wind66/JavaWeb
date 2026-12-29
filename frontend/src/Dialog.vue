<script setup>
import { onMounted, ref, inject } from 'vue'
import { X } from 'lucide-vue-next'
defineProps(['title', 'action', 'danger'])
const { busy, notice, error } = inject('ops')
defineEmits(['close', 'submit'])
const modal = ref()
onMounted(() => modal.value.showModal())
</script>
<template>
  <dialog ref="modal" :aria-label="title" @cancel.prevent="$emit('close')">
    <form @submit.prevent="$emit('submit')">
      <div class="panelHead">
        <h2>{{ title }}</h2>
        <button type="button" class="bare" @click="$emit('close')" aria-label="关闭"><X /></button>
      </div>
      <div class="formBody">
        <slot /><span v-if="notice && error" class="err" role="alert">{{ notice }}</span>
      </div>
      <footer>
        <button type="button" @click="$emit('close')">取消</button>
        <button :class="danger ? 'danger' : 'primary'" :disabled="busy">{{ action || '确认' }}</button>
      </footer>
    </form>
  </dialog>
</template>
