<template>
  <div class="auth-page">
    <div class="auth-card card">
      <div class="auth-brand"><LogoMark :size="44" /><h1>登阶</h1></div>
      <p class="muted">登录后开始：上传简历 → 生成题库 → 模拟面试 → 错题复盘</p>
      <el-form :model="form" label-position="top" @submit.prevent="onSubmit">
        <el-form-item label="账号"><el-input v-model="form.userAccount" placeholder="登录账号" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" placeholder="密码" show-password @keyup.enter="onSubmit" /></el-form-item>
        <el-button type="primary" :loading="loading" native-type="submit" style="width: 100%">登录</el-button>
      </el-form>
      <p class="muted mt-4">还没有账号？<router-link to="/register">去注册</router-link></p>
      <p class="muted privacy">数据保存在服务端数据库；密钥由环境变量管理，不写入前端代码。</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import LogoMark from '@/components/LogoMark.vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const form = reactive({ userAccount: '', password: '' })
const loading = ref(false)
const auth = useAuthStore()
const router = useRouter()

async function onSubmit() {
  if (!form.userAccount || !form.password) return ElMessage.warning('请填写账号和密码')
  loading.value = true
  try {
    await auth.login(form.userAccount, form.password)
    ElMessage.success('登录成功')
    router.push('/')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 24px; }
.auth-card { width: 420px; max-width: 100%; padding: 32px; border-radius: 20px; box-shadow: var(--lj-shadow-md); }
.auth-card h1 { margin: 0 0 8px; font-size: 22px; }
.privacy { font-size: 12px; color: var(--lj-text-muted); }
</style>
