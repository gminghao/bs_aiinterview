<template>
  <svg :width="size" :height="size" viewBox="0 0 96 96" role="img" aria-label="AI 面试助手图标">
    <rect width="96" height="96" rx="22" fill="#141414" />
    <path
      d="M20 68 L38 68 L38 54 L54 54 L54 40 L76 40"
      fill="none"
      stroke="#FFFFFF"
      stroke-width="7"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
    <circle cx="76" cy="28" r="8" fill="#D96C00" />
  </svg>
</template>

<script setup lang="ts">
withDefaults(defineProps<{ size?: number }>(), { size: 32 })
</script>
