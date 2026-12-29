<script setup>
import { computed, inject, ref, watch } from 'vue'
import { Plus, Search } from 'lucide-vue-next'
import { matches, labels, roles, api, statuses } from './support'
import Dialog from './Dialog.vue'
const props = defineProps(['db', 'term'])
const tab = defineModel('tab')
const emit = defineEmits(['created'])
const { task, after } = inject('ops')
const q = ref(''),
  form = ref(null)
const columns = {
  majors: { name: '专业名称' },
  cohorts: { name: '行政班级', major: '所属专业', size: '学生人数' },
  courses: { code: '课程代码', name: '课程名称', credits: '学分' },
  accounts: { login: '登录账号', name: '姓名', role: '角色', cohort: '所属班级' },
  offerings: {
    term: '学期',
    course: '课程',
    cohort: '班级',
    teacher: '教师',
    weight: '平时占比（%）',
    status: '状态',
  },
}
const content = (r, k) => (k === 'role' ? roles[r.role] : k === 'status' ? statuses[r.status] : (r[k] ?? '—'))
const list = computed(() =>
  props.db[tab.value]
    .filter((r) => matches(q.value, ...Object.keys(columns[tab.value]).map((k) => content(r, k))))
    .sort((a, b) => b.id - a.id),
)
const teachers = computed(() => props.db.accounts.filter((x) => x.role === 'TEACHER'))
watch(tab, () => (q.value = ''))
function add() {
  form.value = { role: 'STUDENT', term: props.term || '2026-2027-1', weight: 40, credits: 3 }
}
function save() {
  task(async () => {
    await api('admin/' + tab.value, 'POST', form.value)
    const term = form.value.term
    form.value = null
    q.value = ''
    await after('已新增' + labels[tab.value])
    if (tab.value === 'offerings') emit('created', term)
  })
}
</script>
<template>
  <section class="panel">
    <div class="tabs">
      <button
        v-for="(label, key) in labels"
        :class="['bare', { selected: tab === key }]"
        :key="key"
        @click="tab = key"
      >
        {{ label }}
      </button>
    </div>
    <div class="panelHead filters">
      <div class="field">
        <Search /><input v-model="q" type="search" :placeholder="'搜索' + labels[tab]" />
      </div>
      <button class="primary" @click="add"><Plus />新增{{ labels[tab] }}</button>
    </div>
    <div class="scroll">
      <table :class="{ catalogList: tab !== 'majors' }">
        <thead>
          <tr>
            <th v-for="(v, k) in columns[tab]" :key="k">{{ v }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in list" :key="row.id">
            <td v-for="(v, k) in columns[tab]" :key="k" :data-label="v">{{ content(row, k) }}</td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="!list.length" class="empty">没有匹配的记录</div>
  </section>
  <Dialog v-if="form" :title="'新增' + labels[tab]" action="确认新增" @close="form = null" @submit="save">
    <label v-if="tab !== 'offerings'"
      >{{ tab === 'accounts' ? '姓名' : labels[tab] + '名称'
      }}<input v-model.trim="form.name" maxlength="40" required
    /></label>
    <label v-if="tab === 'cohorts'"
      >专业<select v-model="form.major_id" required>
        <option v-for="r in db.majors" :value="r.id" :key="r.id">{{ r.name }}</option>
      </select></label
    >
    <template v-if="tab === 'courses'">
      <label>课程代码<input v-model.trim="form.code" maxlength="20" required /></label
      ><label
        >学分<input v-model.number="form.credits" type="number" step="0.1" min="0.5" max="12" required
      /></label>
    </template>
    <template v-if="tab === 'accounts'">
      <label
        >角色<select v-model="form.role">
          <option value="STUDENT">学生</option>
          <option value="TEACHER">教师</option>
        </select></label
      >
      <label
        >登录账号<input
          v-model.trim="form.login"
          minlength="3"
          maxlength="30"
          required
          placeholder="学号或工号"
      /></label>
      <label
        >初始密码<input
          v-model="form.password"
          autocomplete="new-password"
          type="password"
          minlength="8"
          maxlength="32"
          required
          placeholder="8 至 32 位英文、数字或符号"
      /></label>
    </template>
    <template v-if="tab === 'offerings'">
      <label>学期<input v-model.trim="form.term" required placeholder="2026-2027-1" /></label>
      <label
        >课程<select v-model="form.course_id" required>
          <option v-for="r in db.courses" :key="r.id" :value="r.id">{{ r.code }} · {{ r.name }}</option>
        </select></label
      >
      <label
        >教师<select v-model="form.teacher_id" required>
          <option v-for="r in teachers" :key="r.id" :value="r.id">{{ r.name }} · {{ r.login }}</option>
        </select></label
      >
      <label
        >平时分占比（%）<input v-model.number="form.weight" type="number" min="0" max="100" required
      /></label>
    </template>
    <template v-if="tab === 'offerings' || (tab === 'accounts' && form.role === 'STUDENT')">
      <label
        >班级<select v-model="form.cohort_id" required>
          <option v-for="r in db.cohorts" :key="r.id" :value="r.id">{{ r.name }} · {{ r.size }} 人</option>
        </select></label
      >
      <small>开课时按当时的班级名单生成成绩单。请先注册学生，再开课。</small>
    </template>
  </Dialog>
</template>
