<script setup>
import { ref, computed, inject, watch } from 'vue'
import {
  Download,
  Search,
  Plus,
  ArrowUpRight,
  ChevronLeft,
  ChevronRight,
  UsersRound,
  CircleHelp,
  ChevronDown,
} from 'lucide-vue-next'
import { statuses, api, csv, gpa, matches } from './support'
import Dialog from './Dialog.vue'
const props = defineProps(['db', 'term'])
const emit = defineEmits(['go', 'open'])
const { task, after } = inject('ops')
const student = props.db.user.role === 'STUDENT',
  admin = props.db.user.role === 'ADMIN'
const list = computed(() => props.db.offerings.filter((x) => x.term === props.term))
const q = ref(''),
  status = ref(''),
  pendingOnly = ref(false),
  page = ref(1),
  major = ref(''),
  focus = ref(),
  reason = ref('')
const states = ['DRAFT', 'RETURNED', 'SUBMITTED', 'PUBLISHED']
const majors = computed(() => [...new Set(list.value.map((x) => x.major))])
const actionable = (r) => (admin ? r.status === 'SUBMITTED' : ['DRAFT', 'RETURNED'].includes(r.status))
const action = (r) => (!actionable(r) ? '查看' : admin ? '审核' : r.status === 'RETURNED' ? '修改' : '录入')
const filtered = computed(() =>
  list.value.filter(
    (x) =>
      (!major.value || x.major === major.value) && matches(q.value, x.course, x.code, x.cohort, x.teacher),
  ),
)
const todo = computed(() => filtered.value.filter(actionable))
const entries = computed(() => {
  if (pendingOnly.value) return todo.value
  if (status.value) return filtered.value.filter((r) => r.status === status.value)
  return [...filtered.value].sort((a, b) => Number(actionable(b)) - Number(actionable(a)))
})
function switchView(pending) {
  pendingOnly.value = pending
  status.value = ''
  page.value = 1
}
function clearFilters() {
  q.value = ''
  major.value = ''
  switchView(false)
}
function requestReview(course) {
  focus.value = course
  reason.value = ''
}
const pageSize = 10
const pages = computed(() => Math.max(1, Math.ceil(entries.value.length / pageSize)))
const visible = computed(() => entries.value.slice((page.value - 1) * pageSize, page.value * pageSize))
watch([q, major, status], () => (page.value = 1))
watch(pages, (n) => (page.value = Math.min(n, page.value)))
function turn(delta) {
  page.value += delta
  window.scrollTo(0, 0)
}
const sum = (fn) => list.value.reduce((n, r) => n + fn(r), 0)
const weighted = (fn) =>
  sum((x) => x.credits) ? (sum((r) => fn(r.total) * r.credits) / sum((x) => x.credits)).toFixed(2) : '—'
const stats = computed(() => [
  ['已发布课程', list.value.length, '门'],
  ['已获学分', sum((r) => (r.total >= 60 ? r.credits : 0)), '分'],
  ['加权平均分', weighted((s) => s), ''],
  ['平均绩点', weighted(gpa), ' / 4.0'],
])
const prior = (id) => props.db.appeals.find((a) => a.offering_id === id)
function submit() {
  task(async () => {
    await api('offerings/' + focus.value.id + '/appeals', 'POST', { reason: reason.value })
    focus.value = null
    reason.value = ''
    await after('复核申请已送达任课教师')
  })
}
function download() {
  csv('个人成绩-' + props.term, [
    ['学期', '课程编号', '课程', '学分', '平时分', '平时占比', '期末分', '总评', '绩点'],
    ...list.value.map((r) => [
      r.term,
      r.code,
      r.course,
      r.credits,
      r.usual,
      r.weight + '%',
      r.exam,
      r.total,
      gpa(r.total).toFixed(1),
    ]),
  ])
}
</script>
<template>
  <template v-if="student">
    <div class="panel stats">
      <div class="metric" v-for="[label, n, unit] of stats" :key="label">
        <span>{{ label }}</span
        ><strong
          >{{ n }}<small>{{ unit }}</small></strong
        >
      </div>
    </div>
    <section class="panel">
      <div class="panelHead">
        <h2>课程成绩</h2>
        <button class="primary" @click="download" :disabled="!list.length"><Download />导出成绩单</button>
      </div>
      <div v-if="list.length" class="scroll">
        <table class="mygrades">
          <thead>
            <tr>
              <th>课程名称</th>
              <th>学分</th>
              <th>平时分（占比）</th>
              <th>期末分</th>
              <th>总评</th>
              <th>绩点</th>
              <th>复核</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in list" :key="r.id">
              <td class="course">
                <b>{{ r.course }}</b
                ><small>{{ r.code }} · {{ r.teacher }}</small>
              </td>
              <td data-label="学分">{{ r.credits }}</td>
              <td data-label="平时分">
                {{ r.usual }}<span class="dim">（{{ r.weight }}%）</span>
              </td>
              <td data-label="期末分">{{ r.exam }}</td>
              <td class="total" data-label="总评">
                <b :class="{ bad: r.total < 60 }">{{ r.total }}</b>
              </td>
              <td data-label="绩点">{{ gpa(r.total).toFixed(1) }}</td>
              <td class="appealAction">
                <button class="link" v-if="prior(r.id)" @click="emit('go', 'appeals')">
                  {{ statuses[prior(r.id).status] }}<ArrowUpRight />
                </button>
                <button v-else class="link" @click="requestReview(r)">申请复核</button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-else class="empty">暂无已发布成绩</div>
    </section>
    <details class="explanation">
      <summary><CircleHelp />成绩计算与复核说明<ChevronDown /></summary>
      <p>总评按平时分和期末分的权重相加，四舍五入取整。总评达到 60 分即可取得相应学分。</p>
      <p>
        单科绩点为（总评 − 50）÷ 10，最高 4.0，未及格记
        0。平均绩点与平均分均按本学期已发布课程的学分加权计算。
      </p>
      <p>每门课可申请一次复核，任课教师处理后可在「成绩复核」查看回复。</p>
    </details>
    <Dialog v-if="focus" title="申请成绩复核" action="提交申请" @submit="submit" @close="focus = null">
      <p>{{ focus.course }} · {{ focus.teacher }}老师 · 总评 {{ focus.total }} 分</p>
      <label
        >复核原因<textarea
          v-model.trim="reason"
          maxlength="250"
          required
          placeholder="请指出需要核实的题目、作业或分数"
        ></textarea>
      </label>
    </Dialog>
  </template>
  <section v-else class="panel">
    <div class="panelHead courseTools">
      <div class="views" role="group" aria-label="成绩单范围">
        <button :aria-pressed="!pendingOnly" @click="switchView(false)">
          全部班级 <span>{{ filtered.length }}</span>
        </button>
        <button :aria-pressed="pendingOnly" @click="switchView(true)">
          {{ admin ? '待我审核' : '待我处理' }} <span>{{ todo.length }}</span>
        </button>
      </div>
      <div class="filterbar">
        <div class="field">
          <Search /><input
            v-model="q"
            type="search"
            :placeholder="admin ? '搜索课程、班级或教师' : '搜索课程或班级'"
            aria-label="搜索开课"
          />
        </div>
        <select v-model="major" aria-label="专业">
          <option value="">全部专业</option>
          <option v-for="m of majors" :key="m">{{ m }}</option>
        </select>
        <select v-if="!pendingOnly" v-model="status" aria-label="成绩状态">
          <option value="">全部状态</option>
          <option v-for="s in states" :key="s" :value="s">{{ statuses[s] }}</option>
        </select>
      </div>
      <button class="primary addCourse" v-if="admin" @click="emit('go', 'catalog', 'offerings')">
        <Plus />开课
      </button>
    </div>
    <div class="scroll">
      <table class="classes">
        <thead>
          <tr>
            <th>教学班</th>
            <th>课程名称</th>
            <th v-if="admin">教师</th>
            <th>学生人数</th>
            <th>平均分</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in visible" :key="r.id">
            <td class="className">
              <div class="classInfo">
                <span class="classIcon" :class="'tone' + (majors.indexOf(r.major) % 3)"><UsersRound /></span>
                <div>
                  <b>{{ r.cohort }}</b
                  ><small>{{ r.major }}</small>
                </div>
              </div>
            </td>
            <td class="course">
              {{ r.course }}<small>{{ r.code }} · {{ r.credits }} 学分</small>
            </td>
            <td v-if="admin" class="teacher">{{ r.teacher }}</td>
            <td class="size">{{ r.size }}<span class="mobileUnit"> 人</span></td>
            <td class="avg">
              <span class="mobileUnit">均分 </span>{{ r.mean == null ? '—' : r.mean.toFixed(1) }}
            </td>
            <td class="state">
              <span :class="['pill', r.status]">{{ statuses[r.status] }}</span>
            </td>
            <td class="open">
              <button :class="actionable(r) ? 'primary' : 'link'" @click="emit('open', r)">
                {{ action(r) }}<ChevronRight v-if="!actionable(r)" />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="!entries.length" class="empty">
      {{ pendingOnly && !q && !major ? '本学期暂无待处理的成绩单' : '暂无匹配的教学班' }}
      <button class="link" v-if="q || major || status || pendingOnly" @click="clearFilters">清除筛选</button>
    </div>
    <div class="pagination" v-else-if="pages > 1">
      共 {{ entries.length }} 个教学班
      <div class="spacer"></div>
      <button aria-label="上一页" :disabled="page === 1" @click="turn(-1)"><ChevronLeft /></button>
      {{ page }} / {{ pages }}
      <button aria-label="下一页" :disabled="page === pages" @click="turn(1)"><ChevronRight /></button>
    </div>
  </section>
</template>
