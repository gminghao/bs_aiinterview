<template>
  <div class="home">
    <header><div class="brand"><span class="logo">阶</span><b>登阶</b></div>
      <div><router-link to="/login" class="login">登录</router-link><router-link to="/register" class="cta">免费开始</router-link></div></header>
    <section class="hero">
      <h1>上传简历<br>AI 按你的经历面试你</h1>
      <div class="roles"><span v-for="(r,i) in roles" :key="r" :class="{on:i===active}">{{r}}</span></div>
      <router-link to="/register" class="big">免费开始 10 分钟模拟面试</router-link>
      <p class="hint">简历仅用于出题，可随时删除</p>
    </section>
    <section class="chat card">
      <div v-for="(m,i) in shown" :key="i" :class="m.role"><b>{{m.role==='ai'?'面试官':'你'}}：</b>{{m.text}}</div>
      <div class="why">追问依据：给了数字，没说验证方法</div>
    </section>
    <section class="grid">
      <div class="card"><b>按简历出题</b><div class="num">86</div><span>示例评分</span></div>
      <div class="card"><b>接力追问</b><div class="num">3 位</div><span>技术 · HR · 压力</span></div>
      <div class="card"><b>复盘报告</b><svg viewBox="0 0 120 40"><polyline class="line" points="4,34 34,26 64,29 94,15 116,8" fill="none" stroke="#D96C00" stroke-width="3" stroke-linecap="round"/></svg><span>进步看得见</span></div>
    </section>
    <footer>登阶 · AI 模拟面试</footer>
  </div>
</template>
<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue'
const roles=['技术面','HR 面','压力面']; const active=ref(0)
const lines=[{role:'ai',text:'你简历里 RAG 阈值设 0.65，依据是什么？'},{role:'user',text:'用 50 条标注问题测过，0.65 时最平衡…'},{role:'ai',text:'那降到 0.5 会发生什么？'}]
const shown=ref<any[]>([]); let timers:any[]=[]
onMounted(()=>{ timers.push(setInterval(()=>active.value=(active.value+1)%3,1400))
  lines.forEach((l,i)=>timers.push(setTimeout(()=>shown.value.push(l),600+i*1100))) })
onBeforeUnmount(()=>timers.forEach(t=>{clearInterval(t);clearTimeout(t)}))
</script>
<style scoped>
.home{max-width:960px;margin:0 auto;padding:20px;font-family:inherit}
header{display:flex;justify-content:space-between;align-items:center}
.brand{display:flex;gap:8px;align-items:center}.logo{background:#141414;color:#fff;border-radius:8px;padding:5px 9px}
.login{color:#A65300;text-decoration:underline;margin-right:14px}.cta,.big{background:#141414;color:#fff;border-radius:999px;padding:8px 16px;text-decoration:none}
.hero{text-align:center;padding:48px 0 24px}.hero h1{font-size:40px;line-height:1.35;margin:0}
.roles{display:flex;gap:8px;justify-content:center;margin:20px 0}.roles span{background:#F5F3EF;border-radius:999px;padding:5px 14px;transition:.3s;color:#756F67}
.roles span.on{background:#141414;color:#fff;transform:scale(1.08)}
.big{display:inline-block;padding:13px 26px;font-size:16px}.hint{color:#999;font-size:12px;margin-top:12px}
.card{background:#fff;border:1px solid #E7E3DA;border-radius:16px;padding:18px}
.chat{min-height:130px;line-height:2}.chat .why{color:#A65300;font-size:12px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:12px;margin-top:12px}
.num{font-size:32px;font-weight:800;margin:8px 0}.grid span{color:#756F67;font-size:12px}
.line{stroke-dasharray:200;stroke-dashoffset:200;animation:draw 2s ease forwards .5s}
@keyframes draw{to{stroke-dashoffset:0}}
footer{text-align:center;color:#999;font-size:12px;margin:28px 0}
</style>
