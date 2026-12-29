<script setup>
import { computed, inject, ref, watch } from 'vue'
import { ArrowLeft, Download, Save, Send, Search, Check, Undo2, AlertTriangle } from 'lucide-vue-next'
import { grade, valid, present, matches, api, csv, percent, statuses, termName } from './support'
import Dialog from './Dialog.vue'
const props = defineProps(['sheet', 'admin'])
defineEmits(['back'])
const { task, after, busy, dirty } = inject('ops')
const mode = ref(''),
  note = ref(''),
  rows = ref([]),
  q = ref(''),
  filter = ref('')
const editable = computed(() => !props.admin && ['DRAFT', 'RETURNED'].includes(props.sheet.status))
watch(
  () => props.sheet,
  (s) => {
    rows.value = s.rows.map((r) => ({ ...r }))
    dirty.value = false
  },
  { immediate: true },
)
const total = (r) => grade(r, props.sheet.weight)
const invalid = (v) => present(v) && !valid(v)
const marked = computed(() => rows.value.map(total).filter(present))
const bands = computed(() =>
  [
    [0, 59, '不及格'],
    [60, 69, '60–69'],
    [70, 79, '70–79'],
    [80, 89, '80–89'],
    [90, 100, '90–100'],
  ].map(([lo, hi, label]) => ({ label, n: marked.value.filter((v) => v >= lo && v <= hi).length })),
)
// 按已保存的分数筛选，避免输入中途行消失。
const visible = computed(() =>
  rows.value.filter((r, i) => {
    const saved = props.sheet.rows[i].total
    return (
      matches(q.value, r.login, r.name) &&
      (!filter.value || (filter.value === 'blank' ? saved === null : saved !== null && saved < 60))
    )
  }),
)
const actions = { SUBMIT: '提交审核', PUBLISH: '发布成绩', RETURN: '退回修改' }
const alert = ref('')
function markChanged() {
  dirty.value = true
  alert.value = ''
}
function save() {
  if (rows.value.some((r) => invalid(r.usual) || invalid(r.exam))) {
    alert.value = '分数应为 0 到 100 的整数，请检查标红的单元格。'
    return
  }
  task(async () => {
    const rowsToSave = rows.value.map((r) => ({
      student_id: r.student_id,
      usual: present(r.usual) ? r.usual : null,
      exam: present(r.exam) ? r.exam : null,
    }))
    await api('offerings/' + props.sheet.id + '/scores', 'PUT', {
      version: props.sheet.version,
      rows: rowsToSave,
    })
    alert.value = ''
    filter.value = ''
    await after('已保存成绩')
  })
}
function confirm() {
  task(async () => {
    await api('offerings/' + props.sheet.id + '/transition', 'POST', {
      version: props.sheet.version,
      action: mode.value,
      note: note.value,
    })
    const msg = { SUBMIT: '已提交教务审核', PUBLISH: '已发布，学生现在可以查分', RETURN: '已退回任课教师' }[
      mode.value
    ]
    mode.value = ''
    await after(msg, true)
  })
}
function download() {
  const s = props.sheet
  csv(s.term + '-' + s.course + '-' + s.cohort, [
    ['学号', '姓名', '平时分 ' + s.weight + '%', '期末分 ' + (100 - s.weight) + '%', '总评'],
    ...rows.value.map((r) => [r.login, r.name, r.usual, r.exam, total(r)]),
  ])
}
</script>
<template>
  <button class="link back" @click="$emit('back')"><ArrowLeft />返回列表</button>
  <div class="pageTitle">
    <div>
      <h1>
        {{ sheet.course }} <span :class="['pill', sheet.status]">{{ statuses[sheet.status] }}</span>
      </h1>
      <p>{{ termName(sheet.term) }} · {{ sheet.cohort }} · {{ sheet.teacher }} · {{ sheet.credits }} 学分</p>
    </div>
    <div class="actions">
      <button title="导出整班成绩" @click="download" :disabled="dirty"><Download />导出</button>
      <template v-if="editable">
        <button @click="save" :disabled="busy || !dirty"><Save />保存草稿</button>
        <button
          class="primary"
          @click="mode = 'SUBMIT'"
          :disabled="busy || dirty || marked.length !== rows.length"
        >
          <Send />提交审核
        </button>
      </template>
      <template v-if="admin && sheet.status === 'SUBMITTED'">
        <button @click="mode = 'RETURN'"><Undo2 />退回修改</button>
        <button class="primary" @click="mode = 'PUBLISH'"><Check />审核发布</button>
      </template>
    </div>
  </div>
  <p v-if="sheet.note" class="warning"><AlertTriangle />退回原因　{{ sheet.note }}</p>
  <section class="panel breakdown">
    <div>
      <span>未录齐人数</span><strong>{{ rows.length - marked.length }}</strong>
    </div>
    <div>
      <span>平均分</span
      ><strong>{{
        marked.length ? (marked.reduce((a, b) => a + b, 0) / marked.length).toFixed(1) : '—'
      }}</strong>
    </div>
    <div>
      <span>及格率</span><strong>{{ percent(marked.filter((t) => t >= 60).length, marked.length) }}</strong>
    </div>
    <div class="bins" aria-label="已录入成绩分布">
      <div v-for="b in bands" :key="b.label">
        <b>{{ b.n }}</b
        ><i :style="{ height: 3 + (b.n / Math.max(1, ...bands.map((a) => a.n))) * 34 + 'px' }"></i
        ><small>{{ b.label }}</small>
      </div>
    </div>
  </section>
  <section class="panel">
    <div class="panelHead filters">
      <h2>
        学生成绩 <em>{{ visible.length }}</em>
      </h2>
      <div class="filterbar">
        <div class="field">
          <Search /><input type="search" v-model="q" placeholder="姓名或学号" aria-label="学生搜索" />
        </div>
        <select v-model="filter" aria-label="筛选学生">
          <option value="">全部学生</option>
          <option value="blank">未录齐</option>
          <option value="fail">未及格</option>
        </select>
      </div>
    </div>
    <div class="hint">
      总评 = 平时分 × {{ sheet.weight }}% + 期末分 ×
      {{ 100 - sheet.weight }}%，四舍五入取整。统计仅含录齐的学生。<span v-if="editable">{{
        dirty ? '当前有未保存的更改。' : '全班录齐并保存后可提交。'
      }}</span>
    </div>
    <p class="err" v-if="alert">{{ alert }}</p>
    <div class="scroll">
      <table class="marks">
        <thead>
          <tr>
            <th>学号</th>
            <th>姓名</th>
            <th>平时分</th>
            <th>期末分</th>
            <th>总评</th>
            <th>结果</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r of visible" :key="r.student_id">
            <td>{{ r.login }}</td>
            <td>
              <b>{{ r.name }}</b>
            </td>
            <td
              :data-label="key === 'usual' ? '平时分' : '期末分'"
              v-for="key in ['usual', 'exam']"
              :key="key"
            >
              <input
                v-if="editable"
                :aria-label="r.name + (key === 'usual' ? '平时分' : '期末分')"
                type="number"
                inputmode="numeric"
                min="0"
                max="100"
                step="1"
                v-model.number="r[key]"
                placeholder="—"
                @input="markChanged"
                :class="{ invalid: invalid(r[key]) }"
              />
              <template v-else>{{ r[key] ?? '—' }}</template>
            </td>
            <td class="total" data-label="总评">
              <b :class="{ bad: present(total(r)) && total(r) < 60 }">{{ total(r) ?? '—' }}</b>
            </td>
            <td>
              <span
                class="pill"
                :class="total(r) === null ? 'DRAFT' : total(r) < 60 ? 'RETURNED' : 'PUBLISHED'"
                >{{ total(r) === null ? '未录齐' : total(r) < 60 ? '未及格' : '及格' }}</span
              >
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div class="empty" v-if="!visible.length">没有匹配的学生</div>
  </section>
  <div class="savebar" v-if="dirty && editable">
    <span>成绩尚未保存</span><button class="primary" @click="save" :disabled="busy"><Save />保存草稿</button>
  </div>
  <Dialog
    v-if="mode"
    :title="actions[mode]"
    :action="'确认' + actions[mode]"
    :danger="mode === 'RETURN'"
    @close="mode = ''"
    @submit="confirm"
  >
    <b>{{ sheet.course }} · {{ sheet.cohort }} · {{ rows.length }} 人</b>
    <label v-if="mode === 'RETURN'"
      >退回原因<textarea
        v-model.trim="note"
        maxlength="250"
        required
        placeholder="告诉教师需要核对的内容"
      ></textarea>
    </label>
    <p v-else>
      {{
        mode === 'PUBLISH'
          ? '发布后，学生可以查看本人成绩。后续更正需要通过成绩复核。'
          : '提交后将锁定成绩，只有教务员退回才可以重新编辑。'
      }}
    </p>
  </Dialog>
</template>
