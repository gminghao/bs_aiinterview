<template>
  <div class="auth-page">
    <div class="auth-card card">
      <div class="auth-brand"><LogoMark :size="44" /><h1>注册账号</h1></div>
      <p class="muted">注册后即可上传简历、开始模拟面试。</p>
      <el-form :model="form" label-position="top" @submit.prevent="onSubmit">
        <el-form-item label="用户名"><el-input v-model="form.username" placeholder="显示用的名字，如小明" autocomplete="nickname" /></el-form-item>
        <el-form-item label="账号"><el-input v-model="form.userAccount" placeholder="登录用，字母或数字" autocomplete="username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" placeholder="至少 6 位" show-password autocomplete="new-password" /></el-form-item>
        <el-form-item label="确认密码"><el-input v-model="confirm" type="password" placeholder="再输入一次" show-password autocomplete="new-password" @keyup.enter="onSubmit" /></el-form-item>
        <el-button type="primary" :loading="loading" native-type="submit" style="width: 100%">注册</el-button>
      </el-form>
      <p class="muted mt-4">已有账号？<router-link to="/login">去登录</router-link></p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import LogoMark from '@/components/LogoMark.vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api/auth'

const form = reactive({ username: '', userAccount: '', password: '' })
const loading = ref(false)
const confirm = ref('')
const router = useRouter()

async function onSubmit() {
  if (!form.username || !form.userAccount || !form.password) return ElMessage.warning('请填写完整')
  if (form.password.length < 6) return ElMessage.warning('密码至少 6 位')
  if (form.password !== confirm.value) return ElMessage.warning('两次密码不一致')
  loading.value = true
  try {
    await authApi.register(form)
    ElMessage.success('注册成功，请登录')
    router.push('/login')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '注册失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 24px; }
.auth-card { width: 420px; max-width: 100%; padding: 32px; border-radius: 20px; box-shadow: var(--lj-shadow-md); }
.auth-card h1 { margin: 0 0 8px; font-size: 22px; }
</style>
