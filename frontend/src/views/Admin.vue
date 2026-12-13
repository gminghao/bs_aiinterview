<template>
  <div class="admin">
    <aside :class="{collapsed}">
      <div class="brand">{{collapsed?"管":"登阶 · 管理"}}</div><button class="collapse" @click="collapsed=!collapsed">{{collapsed?"»":"« 收起"}}</button>
      <button v-for="t in tabs" :key="t.key" :class="{on:tab===t.key}" @click="tab=t.key">{{t.label}}</button>
      <button class="back" @click="logout">退出登录</button>
    </aside>
    <main>
      <div class="top"><input v-model="q" placeholder="搜索用户 / 文档" /><span>{{auth.username}} · ADMIN</span></div>
      <template v-if="tab==='overview'">
        <div class="cards"><div v-for="c in cards" :key="c.label" class="card"><div class="num">{{c.value}}</div><span>{{c.label}}</span></div></div>
        <div class="row">
          <div class="card grow"><b>转化漏斗</b>
            <div v-for="f in funnel" :key="f.label" class="funnel"><span>{{f.label}}</span><div class="bar" :style="{width:f.pct+'%'}"></div><b>{{f.value}}</b></div>
          </div>
          <div class="card"><b>报告完成率</b><div class="ring">{{rate}}%</div><span>已完成 / 总场次</span></div>
        </div>
      </template>
      <div v-if="tab==='users'" class="card">
        <table><thead><tr><th>用户</th><th>账号</th><th>角色</th><th>简历</th><th>操作</th></tr></thead>
        <tbody><tr v-for="u in filteredUsers" :key="u.id"><td>{{u.username}}</td><td>{{u.userAccount}}</td><td>{{u.role}}</td><td>{{u.hasResume?'有':'无'}}</td>
        <td><button @click="toggleRole(u)">{{u.role==='ADMIN'?'降为用户':'设管理员'}}</button><button @click="reset(u)">重置密码</button><button class="danger" @click="del(u)">删除</button></td></tr></tbody></table>
      </div>
      <div v-if="tab==='docs'" class="card">
        <table><thead><tr><th>知识文档</th><th>大小</th></tr></thead>
        <tbody><tr v-for="d in filteredDocs" :key="d.name"><td>{{d.name}}</td><td>{{(d.size/1024).toFixed(1)}} KB</td></tr></tbody></table>
      </div>
      <div v-if="tab==='records'" class="card">
        <table><thead><tr><th>用户</th><th>类型</th><th>状态</th><th>消息</th><th>评分</th><th>时间</th></tr></thead>
        <tbody><tr v-for="r in records" :key="r.id"><td>{{r.username}}</td><td>{{r.type}}</td><td>{{r.status}}</td><td>{{r.messages}}</td><td>{{r.score??'-'}}</td><td>{{r.time}}</td></tr></tbody></table>
      </div>
      <div v-if="tab==='prompt'" class="card">
        <b>面试官附加要求</b><p class="muted">保存后下一场面试生效</p>
        <textarea v-model="prompt" rows="6"></textarea>
        <button class="primary" @click="savePrompt">保存</button>
      </div>
    </main>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, unwrap } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
const auth=useAuthStore(); const tab=ref('overview'); const q=ref(''); const collapsed=ref(false); const records=ref<any[]>([])
const tabs=[{key:'overview',label:'概览'},{key:'users',label:'用户管理'},{key:'docs',label:'知识文档'},{key:'records',label:'面试记录'},{key:'prompt',label:'提示词配置'}]
const stats=ref<any>({}); const users=ref<any[]>([]); const docs=ref<any[]>([]); const prompt=ref('')
const cards=computed(()=>[
 {label:'注册用户',value:stats.value.userCount??'-'},{label:'简历',value:stats.value.resumeCount??'-'},
 {label:'面试场次',value:stats.value.interviewCount??'-'},{label:'报告',value:stats.value.reportCount??'-'},
 {label:'消息',value:stats.value.messageCount??'-'},{label:'知识文档',value:docs.value.length}])
const funnel=computed(()=>{const u=stats.value.userCount||1;return[
 {label:'注册',value:stats.value.userCount??0,pct:100},
 {label:'上传简历',value:stats.value.usersWithResume??0,pct:Math.round((stats.value.usersWithResume||0)/u*100)},
 {label:'开始面试',value:stats.value.interviewCount??0,pct:Math.min(100,Math.round((stats.value.interviewCount||0)/u*100))},
 {label:'生成报告',value:stats.value.reportCount??0,pct:Math.min(100,Math.round((stats.value.reportCount||0)/u*100))}]})
const rate=computed(()=>stats.value.interviewCount?Math.round((stats.value.finishedCount||0)/stats.value.interviewCount*100):0)
const filteredUsers=computed(()=>users.value.filter(u=>!q.value||(u.username+u.userAccount).includes(q.value)))
const filteredDocs=computed(()=>docs.value.filter(d=>!q.value||d.name.includes(q.value)))
async function load(){ const [s,u,d,p,r]:any[]=await Promise.allSettled([unwrap(http.get('/admin/stats')),unwrap(http.get('/admin/users')),unwrap(http.get('/admin/documents')),unwrap(http.get('/admin/prompt')),unwrap(http.get('/admin/records'))])
 stats.value=s.value??{}; users.value=u.value??[]; docs.value=d.value??[]; prompt.value=p.value??''; records.value=r.value??[] }
async function toggleRole(u:any){ await http.patch(`/admin/users/${u.id}/role`,{role:u.role==='ADMIN'?'USER':'ADMIN'}); ElMessage.success('已更新'); load() }
async function reset(u:any){ await ElMessageBox.confirm(`重置 ${u.username} 密码为 12345678？`); await http.post(`/admin/users/${u.id}/reset-password`); ElMessage.success('已重置') }
async function del(u:any){ await ElMessageBox.confirm(`删除用户 ${u.username}？不可恢复`); await http.delete(`/admin/users/${u.id}`); ElMessage.success('已删除'); load() }
async function savePrompt(){ await http.put('/admin/prompt',{content:prompt.value}); ElMessage.success('已保存') }
async function logout(){ await auth.logout(); location.href='/login' }
onMounted(load)
</script>
<style scoped>
.admin{display:flex;min-height:100vh;background:#F5F5F5;color:#111}
aside{width:180px;transition:width .25s}aside.collapsed{width:64px}aside.collapsed button{text-align:center;padding:12px 4px;font-size:12px}.collapse{color:#888!important;font-size:12px}aside{;background:#111;color:#ccc;display:flex;flex-direction:column;padding:18px 0;flex-shrink:0}
.brand{color:#fff;font-weight:800;padding:0 18px 18px}
aside button{background:none;border:none;color:#ccc;text-align:left;padding:12px 18px;cursor:pointer;font:inherit}
aside button.on{background:#fff;color:#111;font-weight:700}
.back{color:#999;text-decoration:none;padding:18px;margin-top:auto;font-size:13px}
main{flex:1;padding:18px;min-width:0}
.top{display:flex;justify-content:space-between;margin-bottom:14px}.top input{border:1px solid #ddd;border-radius:8px;padding:8px 12px;width:240px}
.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:12px}
.card{background:#fff;border:1px solid #E5E5E5;border-radius:6px;padding:16px}
.num{font-size:30px;font-weight:800}.card span{color:#888;font-size:12px}
.row{display:flex;gap:12px;margin-top:12px;flex-wrap:wrap}.grow{flex:1;min-width:280px}
.funnel{display:flex;align-items:center;gap:10px;margin-top:12px;font-size:13px}
.funnel span{width:70px}.bar{height:18px;background:#111;border-radius:3px;min-width:4px;transition:width .6s}
.ring{font-size:40px;font-weight:800;margin:14px 0}
table{width:100%;border-collapse:collapse;font-size:13px}th,td{text-align:left;padding:9px 6px;border-bottom:1px solid #EEE}
td button{margin-right:6px;border:1px solid #ddd;background:#fff;border-radius:6px;padding:4px 10px;cursor:pointer}
.danger{color:#B4232A}.primary{background:#111;color:#fff;border:none;border-radius:8px;padding:9px 20px;cursor:pointer;margin-top:10px}
textarea{width:100%;border:1px solid #ddd;border-radius:8px;padding:10px}.muted{color:#888;font-size:12px}
@media(max-width:700px){aside{width:110px}.top input{width:150px}}
</style>
