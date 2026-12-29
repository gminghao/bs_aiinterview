<template>
  <div class="steps">
    <template v-for="(s, i) in steps" :key="s">
      <div class="step" :class="{ active: i === current, done: i < current }">
        <span class="dot">{{ i < current ? '✓' : i + 1 }}</span>
        <span class="label">{{ s }}</span>
      </div>
      <span v-if="i < steps.length - 1" class="line" :class="{ done: i < current }" />
    </template>
  </div>
</template>

<script setup lang="ts">
defineProps<{ steps: string[]; current: number }>()
</script>

<style scoped>
.steps {
  display: flex; align-items: center; flex-wrap: nowrap; overflow-x: auto;
  background: var(--lj-surface-muted); border-radius: var(--lj-radius-lg);
  padding: 16px 22px; scrollbar-width: none;
}
.steps::-webkit-scrollbar { display: none; }
.step { display: flex; align-items: center; gap: 9px; flex-shrink: 0; }
.dot {
  width: 32px; height: 32px; border-radius: 50%;
  background: var(--lj-surface); border: 1.5px solid var(--lj-border);
  display: inline-flex; align-items: center; justify-content: center;
  font-size: 13px; font-weight: 700; color: var(--lj-text-muted);
}
.step.active .dot { border-color: var(--wp-orange); color: var(--wp-orange); box-shadow: 0 0 0 3px var(--wp-orange-bg); }
.step.done .dot { background: var(--wp-green); border-color: var(--wp-green); color: #fff; }
.label { font-size: 14px; color: var(--lj-text-secondary); white-space: nowrap; }
.step.active .label { color: var(--lj-text); font-weight: 700; }
.line { width: 42px; height: 1.5px; background: var(--lj-border); margin: 0 13px; flex-shrink: 0; }
.line.done { background: var(--wp-green); }
@media (max-width: 640px) {
  .steps { padding: 13px 16px; }
  .label { font-size: 12.5px; }
  .line { width: 18px; margin: 0 7px; }
  .dot { width: 26px; height: 26px; font-size: 12px; }
}
</style>
