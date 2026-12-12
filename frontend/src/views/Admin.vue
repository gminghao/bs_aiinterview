<template>
  <div class="page">
    <div class="page-head"><h1>管理员</h1><p>用户、知识文档、面试官提示词与调用统计。</p></div>
    <div class="grid-2" style="align-items:start">
      <div class="card">
        <h2>统计</h2>
        <p>用户 {{ stats.userCount ?? '-' }} · 面试 {{ stats.interviewCount ?? '-' }} 场 · 报告 {{ stats.reportCount ?? '-' }} 份 · 消息 {{ stats.messageCount ?? '-' }} 条</p>
        <h2 class="mt-3">用户列表</h2>
        <div v-for="u in users" :key="u.id" class="row-between" style="padding:8px 0;border-bottom:1px solid var(--lj-border)">
          <span>{{ u.username }}（{{ u.userAccount }}）</span>
          <span><el-tag size="small" :type="u.role === 'ADMIN' ? 'warning' : 'info'">{{ u.role }}</el-tag>
          <el-tag size="small" class="ml-2">{{ u.hasResume ? '有简历' : '无简历' }}</el-tag></span>
        </div>
      </div>
      <div>
        <div class="card">
          <h2>面试官提示词配置</h2>
          <p class="muted">附加要求会注入每场面试开场，保存后下一场生效。</p>
          <el-input v-model="prompt" type="textarea" :rows="5" placeholder="例如：多问项目细节，少问八股" />
          <el-button type="primary" class="mt-3" :loading="saving" @click="savePrompt">保存配置</el-button>
        </div>
        <div class="card">
          <h2>RAG 知识文档（{{ docs.length }} 篇）</h2>
          <p v-for="d in docs" :key="d.name" class="muted">{{ d.name }} · {{ Math.round(d.size / 102.4) / 10 }} KB</p>
        </div>
      </div>
    </div>
  </div>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, unwrap } from '@/api/http'
const stats = ref<any>({})
const users = ref<any[]>([])
const docs = ref<any[]>([])
const prompt = ref('')
const saving = ref(false)
async function savePrompt() {
  saving.value = true
  try { await unwrap(http.put('/admin/prompt', { content: prompt.value })); ElMessage.success('已保存') }
  catch (e) { ElMessage.error(e instanceof Error ? e.message : '保存失败') } finally { saving.value = false }
}
onMounted(async () => {
  try {
    stats.value = await unwrap(http.get('/admin/stats'))
    users.value = await unwrap(http.get('/admin/users'))
    docs.value = await unwrap(http.get('/admin/documents'))
    prompt.value = await unwrap(http.get('/admin/prompt'))
  } catch (e) { ElMessage.error(e instanceof Error ? e.message : '加载失败') }
})
</script>
