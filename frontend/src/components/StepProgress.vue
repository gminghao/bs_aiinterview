<template>
  <div class="steps">
    <div v-for="(s, i) in steps" :key="s" class="step" :class="{ active: i === current, done: i < current }">
      <span class="dot">{{ i + 1 }}</span>
      <span class="label">{{ s }}</span>
      <span v-if="i < steps.length - 1" class="line" />
    </div>
  </div>
</template>

<script setup lang="ts">
defineProps<{ steps: string[]; current: number }>()
</script>

<style scoped>
.steps { display: flex; align-items: center; gap: 0; flex-wrap: nowrap; overflow-x: auto; padding-bottom: 2px; }
.step { flex-shrink: 0; }
@media (max-width: 640px) {
  .label { font-size: 12px; }
  .line { width: 14px; margin: 0 5px; }
  .dot { width: 22px; height: 22px; }
}
.step { display: flex; align-items: center; gap: 8px; }
.dot { width: 26px; height: 26px; border-radius: 50%; background: var(--lj-surface-muted); border: 1px solid var(--lj-border-strong); display: inline-flex; align-items: center; justify-content: center; font-size: 12px; color: var(--lj-text-secondary); }
.step.active .dot { background: var(--lj-accent); border-color: var(--lj-accent); color: #fff; }
.step.done .dot { background: var(--lj-accent-soft); border-color: var(--lj-accent); color: var(--lj-accent); }
.label { font-size: 13px; color: var(--lj-text-secondary); }
.step.active .label { color: var(--lj-text); font-weight: 600; }
.line { width: 40px; height: 1px; background: var(--lj-border-strong); margin: 0 10px; }
</style>
