<script setup>
import { ref, computed, inject } from 'vue'
import {
  BookOpen,
  UsersRound,
  ClipboardCheck,
  FileClock,
  Download,
  ChevronRight,
  Search,
  Plus,
  ChartNoAxesColumn,
  Medal,
  GraduationCap,
  Files,
  ArrowUpRight,
  CheckCircle2,
} from 'lucide-vue-next'
import { statuses, api, csv, gpa, percent, matches } from './support'
import Dialog from './Dialog.vue'
const props = defineProps(['db', 'term', 'home'])
const emit = defineEmits(['go', 'open'])
const { task, after } = inject('ops')
const student = props.db.user.role === 'STUDENT',
  admin = props.db.user.role === 'ADMIN'
const list = computed(() => props.db.offerings.filter((x) => x.term === props.term))
const q = ref(''),
  status = ref(!props.home && admin ? 'SUBMITTED' : ''),
  major = ref(''),
  focus = ref(),
  reason = ref('')
const colors = { PUBLISHED: '#198477', SUBMITTED: '#638fe1', DRAFT: '#efb254', RETURNED: '#df7971' }
const count = (s) => list.value.filter((r) => r.status === s).length
const sum = (fn) => list.value.reduce((n, r) => n + fn(r), 0)
const weighted = (fn) =>
  sum((x) => x.credits) ? (sum((r) => fn(r.total) * r.credits) / sum((x) => x.credits)).toFixed(2) : '—'
const stats = computed(() =>
  student
    ? [
        [BookOpen, '已发布课程', list.value.length, '门'],
        [GraduationCap, '已获学分', sum((r) => (r.total >= 60 ? r.credits : 0)), '分'],
        [ChartNoAxesColumn, '加权平均分', weighted((s) => s), ''],
        [Medal, '平均绩点', weighted(gpa), ' / 4.0'],
      ]
    : [
        [BookOpen, '开课班次', list.value.length, '个'],
        [UsersRound, '选课人次', sum((r) => r.size), '人次'],
        [
          FileClock,
          admin ? '待我审核' : '待我处理',
          admin ? count('SUBMITTED') : count('DRAFT') + count('RETURNED'),
          '份',
        ],
        [ClipboardCheck, '已发布成绩单', count('PUBLISHED'), '份'],
      ],
)
const legend = computed(() => {
  let start = 0
  return Object.entries(colors).map(([key, color]) => {
    const n = count(key),
      prev = start
    start += (100 * n) / (list.value.length || 1)
    return { key, color, n, slice: color + ' ' + prev + '% ' + start + '%' }
  })
})
const todo = computed(() =>
  list.value.filter((x) => (admin ? x.status === 'SUBMITTED' : ['DRAFT', 'RETURNED'].includes(x.status))),
)
const entries = computed(() =>
  list.value.filter(
    (x) =>
      (!status.value || x.status === status.value) &&
      (!major.value || x.major === major.value) &&
      matches(q.value, x.course, x.code, x.cohort, x.teacher),
  ),
)
const majors = computed(() => [...new Set(list.value.map((x) => x.major))])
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
  <div v-if="home" class="stats">
    <section v-for="([icon, label, n, unit], i) in stats" :key="label" class="panel metric">
      <div>
        <span>{{ label }}</span
        ><strong
          >{{ n }}<small>{{ unit }}</small></strong
        >
      </div>
      <div :class="'tile t' + i"><component :is="icon" /></div>
    </section>
  </div>
  <div v-if="home && !student" class="summaries">
    <section class="panel">
      <div class="panelHead">
        <h2>成绩单进度</h2>
        <small>按开课班次统计</small>
      </div>
      <div class="ringZone">
        <div
          class="ring"
          :style="{ background: 'conic-gradient(' + legend.map((x) => x.slice).join(',') + ')' }"
        >
          <div>
            <b>{{ percent(count('PUBLISHED'), list.length) }}</b
            ><small>发布率</small>
          </div>
        </div>
        <div class="legend">
          <button
            v-for="row in legend"
            :key="row.key"
            class="bare"
            @click="
              status = status === row.key ? '' : row.key;
              major = '';
              q = ''
            "
          >
            <i :style="{ background: row.color }"></i>{{ statuses[row.key] }}<strong>{{ row.n }}</strong>
          </button>
        </div>
      </div>
    </section>
    <section class="panel">
      <div class="panelHead">
        <h2>
          待办事项 <em>{{ todo.length }}</em>
        </h2>
        <button class="link" @click="emit('go', 'list')">全部成绩单 <ChevronRight /></button>
      </div>
      <div v-if="!todo.length" class="empty"><CheckCircle2 />本学期的成绩单已处理完毕</div>
      <div class="todo" v-else>
        <button class="bare" v-for="r in todo.slice(0, 3)" :key="r.id" @click="emit('open', r)">
          <div class="tile smallTile" :class="r.status"><Files /></div>
          <div>
            <b>{{ r.course }}</b
            ><small
              >{{ r.cohort }} · {{ admin ? r.teacher : '已录入 ' + r.filled + ' / ' + r.size + ' 人' }}</small
            >
          </div>
          <span class="spacer"></span><span :class="['pill', r.status]">{{ statuses[r.status] }}</span
          ><ChevronRight />
        </button>
      </div>
    </section>
  </div>
  <template v-if="student">
    <section class="panel">
      <div class="panelHead">
        <h2>课程成绩</h2>
        <button @click="download" :disabled="!list.length"><Download />导出成绩单</button>
      </div>
      <div v-if="list.length" class="scroll">
        <table class="mygrades">
          <thead>
            <tr>
              <th>课程 / 教师</th>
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
              <td>
                <b>{{ r.course }}</b
                ><small>{{ r.code }} · {{ r.teacher }}</small>
              </td>
              <td>{{ r.credits }}</td>
              <td>
                {{ r.usual }} <span class="dim">（{{ r.weight }}%）</span>
              </td>
              <td>{{ r.exam }}</td>
              <td>
                <div class="scorebar" :class="{ bad: r.total < 60 }">
                  <b>{{ r.total }}</b>
                  <div class="track"><i :style="{ width: r.total + '%' }"></i></div>
                </div>
              </td>
              <td>{{ gpa(r.total).toFixed(1) }}</td>
              <td>
                <button class="link" v-if="prior(r.id)" @click="emit('go', 'appeals')">
                  {{ statuses[prior(r.id).status] }}<ArrowUpRight />
                </button>
                <button
                  v-else
                  class="link"
                  @click="
                    focus = r;
                    reason = ''
                  "
                >
                  申请复核
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-else class="empty">暂无已发布成绩</div>
    </section>
    <section class="panel explanation">
      <h2>成绩说明</h2>
      <p>总评按平时分和期末分的权重相加，四舍五入取整。总评达到 60 分即可取得相应学分。</p>
      <p>
        单科绩点为（总评 − 50）÷ 10，最高 4.0，未及格记 0。平均绩点与平均分均按本学期已发布课程的学分加权计算。
      </p>
      <p>每门课可申请一次复核，任课教师处理后可在「成绩复核」查看回复。</p>
    </section>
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
    <div class="panelHead filters">
      <h2>
        开课列表 <em>{{ entries.length }}</em>
      </h2>
      <div class="filterbar">
        <div class="field">
          <Search /><input v-model="q" type="search" placeholder="课程、班级或教师" aria-label="搜索开课" />
        </div>
        <select v-model="major" aria-label="专业">
          <option value="">全部专业</option>
          <option v-for="m of majors" :key="m">{{ m }}</option>
        </select>
        <select v-model="status" aria-label="成绩状态">
          <option value="">全部状态</option>
          <option v-for="s in Object.keys(colors)" :key="s" :value="s">{{ statuses[s] }}</option>
        </select>
        <button class="primary" v-if="admin" @click="emit('go', 'catalog', 'offerings')"><Plus />开课</button>
      </div>
    </div>
    <div class="scroll">
      <table>
        <thead>
          <tr>
            <th>课程名称</th>
            <th>教学班</th>
            <th v-if="admin">教师</th>
            <th>录入进度</th>
            <th>平均分</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in entries" :key="r.id">
            <td>
              <b>{{ r.course }}</b
              ><small>{{ r.code }} · {{ r.credits }} 学分</small>
            </td>
            <td>
              {{ r.cohort }}<small>{{ r.major }}</small>
            </td>
            <td v-if="admin">{{ r.teacher }}</td>
            <td>
              <div class="scorebar">
                <div class="track"><i :style="{ width: percent(r.filled, r.size) }"></i></div>
                {{ r.filled }} / {{ r.size }}
              </div>
            </td>
            <td>{{ r.mean ?? '—' }}</td>
            <td>
              <span :class="['pill', r.status]">{{ statuses[r.status] }}</span>
            </td>
            <td>
              <button class="link" @click="emit('open', r)">
                {{
                  admin && r.status === 'SUBMITTED'
                    ? '审核'
                    : !admin && ['DRAFT', 'RETURNED'].includes(r.status)
                      ? '录入'
                      : '查看'
                }}<ChevronRight />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="!entries.length" class="empty">
      暂无匹配的开课记录<button
        class="link"
        @click="
          q = '';
          major = '';
          status = ''
        "
      >
        清除筛选
      </button>
    </div>
  </section>
</template>
