<script setup>
import { ref, computed, onMounted, provide } from 'vue'
import {
  LayoutDashboard,
  ClipboardList,
  FileSearch,
  LibraryBig,
  History,
  Menu,
  LogOut,
  RefreshCw,
  CalendarDays,
  ChevronDown,
  ChevronRight,
  X,
  GraduationCap,
  PanelLeftClose,
} from 'lucide-vue-next'
import Login from './Login.vue'
import Overview from './Overview.vue'
import Roster from './Roster.vue'
import Appeals from './Appeals.vue'
import Catalog from './Catalog.vue'
import { api, roles, termName, when } from './support'

const db = ref(null),
  busy = ref(false),
  ready = ref(false),
  loginError = ref(''),
  notice = ref(''),
  error = ref(false)
const page = ref('home'),
  term = ref(''),
  menu = ref(false),
  opened = ref(null),
  dirty = ref(false),
  selectedTab = ref('majors')
const user = computed(() => db.value?.user)
const terms = computed(() => [...new Set(db.value?.offerings.map((x) => x.term))].sort().reverse())
const student = computed(() => user.value.role === 'STUDENT')
const admin = computed(() => user.value.role === 'ADMIN')
const pending = computed(() => db.value.appeals.filter((x) => x.status === 'PENDING').length)
const pages = computed(() => [
  ['home', student.value ? '我的成绩' : admin.value ? '教务概览' : '教学工作台', LayoutDashboard],
  ...(student.value ? [] : [['list', admin.value ? '成绩审核' : '成绩管理', ClipboardList]]),
  ['appeals', '成绩复核', FileSearch],
  ...(admin.value
    ? [
        ['catalog', '教务管理', LibraryBig],
        ['events', '操作日志', History],
      ]
    : []),
])
const title = computed(() => pages.value.find((x) => x[0] === page.value)?.[1])
let timeout
function notify(msg, fail = false) {
  clearTimeout(timeout)
  notice.value = msg
  error.value = fail
  timeout = setTimeout(() => (notice.value = ''), fail ? 5200 : 2900)
}
async function reload() {
  const data = await api('workspace')
  db.value = data
  if (!terms.value.includes(term.value)) term.value = terms.value[0] || ''
}
async function task(fn) {
  if (busy.value) return
  busy.value = true
  try {
    await fn()
  } catch (e) {
    if (e.status === 401) {
      db.value = null
      opened.value = null
      loginError.value = e.message
      dirty.value = false
    } else if (db.value) notify(e.message, true)
    else loginError.value = e.message
  } finally {
    busy.value = false
  }
}
function login(input) {
  loginError.value = ''
  task(async () => {
    await api('login', 'POST', input)
    term.value = ''
    page.value = 'home'
    await reload()
  })
}
function leave() {
  if (dirty.value && !window.confirm('有未保存的成绩，确定放弃更改吗？')) return false
  dirty.value = false
  return true
}
function go(key, tab) {
  if (!leave() || busy.value) return
  if (tab) selectedTab.value = tab
  page.value = key
  opened.value = null
  menu.value = false
  window.scrollTo(0, 0)
}
function logout() {
  if (!leave()) return
  task(async () => {
    await api('logout', 'POST')
    db.value = null
    opened.value = null
    menu.value = false
    loginError.value = ''
    notice.value = ''
  })
}
async function open(item) {
  const sheet = await api('offerings/' + item.id)
  if (sheet.version !== item.version) {
    await reload()
    throw new Error('成绩单有更新，请重新打开')
  }
  opened.value = { ...item, ...sheet }
  window.scrollTo(0, 0)
}
function refresh() {
  if (!leave()) return
  task(async () => {
    await reload()
    if (opened.value) await open(db.value.offerings.find((x) => x.id === opened.value.id))
    notify('已刷新')
  })
}
function after(message, close = false) {
  dirty.value = false
  return reload().then(async () => {
    if (close) opened.value = null
    else if (opened.value) await open(db.value.offerings.find((x) => x.id === opened.value.id))
    notify(message)
  })
}
provide('ops', { task, after, notify, busy, dirty, notice, error })
window.addEventListener('beforeunload', (e) => {
  if (dirty.value) {
    e.preventDefault()
    e.returnValue = true
  }
})
onMounted(async () => {
  try {
    await reload()
  } catch (e) {
    if (e.status !== 401) loginError.value = e.message
  } finally {
    ready.value = true
  }
})
</script>
<template>
  <div v-if="!ready" class="empty">正在加载…</div>
  <Login v-else-if="!user" :busy="busy" :error="loginError" @login="login" />
  <div v-else class="shell">
    <div v-if="menu" class="scrim" @click="menu = false"></div>
    <aside :class="{ slide: menu }">
      <div class="brand">
        <img src="/mark.svg" />知衡教务<button class="bare mobile" @click="menu = false" aria-label="收起菜单">
          <PanelLeftClose />
        </button>
      </div>
      <div class="navTitle">工作空间</div>
      <nav>
        <button
          v-for="[key, label, icon] of pages"
          :key="key"
          :class="{ active: page === key }"
          @click="go(key)"
        >
          <component :is="icon" />{{ label }}<b v-if="key === 'appeals' && pending">{{ pending }}</b>
        </button>
      </nav>
      <div class="asideBase"><GraduationCap />大学成绩管理系统</div>
    </aside>
    <main class="workspace">
      <header>
        <button class="bare mobile" aria-label="打开菜单" @click="menu = true"><Menu /></button>
        <div class="crumb">
          <span>{{ roles[user.role] }}端</span><ChevronRight />{{ title
          }}<template v-if="opened"><ChevronRight />成绩单</template>
        </div>
        <div class="spacer"></div>
        <button class="bare" aria-label="刷新数据" title="刷新数据" @click="refresh" :disabled="busy">
          <RefreshCw :class="{ spin: busy }" />
        </button>
        <div class="who">
          <span class="avatar">{{ user.name[0] }}</span>
          <div>
            {{ user.name }}<small>{{ user.cohort || roles[user.role] }} · {{ user.login }}</small>
          </div>
        </div>
        <button title="退出登录" aria-label="退出登录" class="bare" @click="logout" :disabled="busy">
          <LogOut />
        </button>
      </header>
      <div class="content">
        <Roster v-if="opened" :sheet="opened" :admin="admin" @back="go(page)" />
        <template v-else>
          <div class="pageTitle">
            <h1>{{ title }}</h1>
            <div v-if="['home', 'list'].includes(page) && terms.length" class="term">
              <CalendarDays /><select v-model="term" aria-label="选择学期">
                <option v-for="t in terms" :key="t" :value="t">{{ termName(t) }}</option></select
              ><ChevronDown />
            </div>
          </div>
          <Overview
            v-if="page === 'home' || page === 'list'"
            :key="page + term"
            :db="db"
            :term="term"
            :home="page === 'home'"
            @open="(x) => task(() => open(x))"
            @go="go"
          />
          <Appeals v-if="page === 'appeals'" :db="db" />
          <Catalog
            v-if="page === 'catalog' && admin"
            :db="db"
            v-model:tab="selectedTab"
            :term="term"
            @created="(v) => (term = v)"
          />
          <section class="panel" v-if="page === 'events' && admin">
            <div class="panelHead">
              <h2>最近操作</h2>
              <small>最多显示最近 200 条</small>
            </div>
            <div class="scroll">
              <table>
                <thead>
                  <tr>
                    <th>操作时间</th>
                    <th>操作人</th>
                    <th>事项</th>
                    <th>开课信息</th>
                    <th>记录</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="r in db.events" :key="r.id">
                    <td>{{ when(r.created_at) }}</td>
                    <td>{{ r.actor }}</td>
                    <td>{{ r.action }}</td>
                    <td>
                      {{ r.course ? r.course + ' · ' + r.cohort : '—' }}<small>{{ r.term }}</small>
                    </td>
                    <td class="long">{{ r.detail }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </template>
      </div>
    </main>
  </div>
  <div v-if="notice" :class="['toast', { error }]" role="status">
    {{ notice }}<button class="bare" aria-label="关闭提示" @click="notice = ''"><X /></button>
  </div>
</template>
