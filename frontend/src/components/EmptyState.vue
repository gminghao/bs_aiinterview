<template>
  <div class="empty">
    <p class="empty-title">{{ title }}</p>
    <p class="empty-desc">{{ desc }}</p>
    <el-button v-if="actionLabel" type="primary" @click="$emit('action')">{{ actionLabel }}</el-button>
  </div>
</template>

<script setup lang="ts">
defineProps<{ title: string; desc: string; actionLabel?: string }>()
defineEmits<{ action: [] }>()
</script>

<style scoped>
.empty { text-align: center; padding: 40px 16px; color: var(--lj-text-secondary); }
.empty-title { font-size: 16px; font-weight: 600; color: var(--lj-text); margin: 0 0 6px; }
.empty-desc { margin: 0 0 16px; font-size: 13px; }
</style>
