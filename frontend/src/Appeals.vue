<script setup>
import { ref, computed, inject } from 'vue'
import Dialog from './Dialog.vue'
import { statuses, api, when, grade } from './support'
const props = defineProps(['db'])
const { task, after } = inject('ops')
const filter = ref(''),
  item = ref(null),
  form = ref({})
const list = computed(() => props.db.appeals.filter((a) => !filter.value || a.status === filter.value))
function edit(a) {
  item.value = a
  form.value = { action: 'KEEP', reply: '', usual: a.usual, exam: a.exam }
}
function submit() {
  task(async () => {
    await api('appeals/' + item.value.id + '/resolve', 'POST', form.value)
    item.value = null
    await after('复核结论已保存')
  })
}
</script>
<template>
  <section class="panel">
    <div class="panelHead">
      <h2>
        复核记录 <em>{{ list.length }}</em>
      </h2>
      <select v-model="filter" aria-label="复核状态">
        <option value="">全部状态</option>
        <option v-for="s in ['PENDING', 'KEPT', 'CHANGED']" :value="s" :key="s">{{ statuses[s] }}</option>
      </select>
    </div>
    <div v-if="!list.length" class="empty">暂无复核记录</div>
    <article class="appeal" v-for="a in list" :key="a.id">
      <div class="row">
        <h3>{{ a.course }}</h3>
        <span :class="['pill', a.status]">{{ statuses[a.status] }}</span> <span class="spacer"></span
        ><button v-if="db.user.role === 'TEACHER' && a.status === 'PENDING'" class="primary" @click="edit(a)">
          处理申请
        </button>
      </div>
      <small>{{ a.term }} · {{ a.cohort }} · {{ a.student }}（{{ a.login }}） · {{ when(a.created_at) }}</small>
      <p><b>申请原因</b>　{{ a.reason }}</p>
      <p>
        原平时分 {{ a.before_usual }}，原期末分 {{ a.before_exam }}。<span v-if="a.status === 'CHANGED'"
          >更正后平时分 {{ a.usual }}，期末分 {{ a.exam }}。</span
        >当前总评 {{ a.total }} 分。
      </p>
      <div v-if="a.reply" class="reply">
        <strong>{{ a.teacher }}老师</strong>　{{ a.reply }}<small>{{ when(a.resolved_at) }}</small>
      </div>
    </article>
  </section>
  <Dialog v-if="item" title="处理成绩复核" action="提交结论" @close="item = null" @submit="submit">
    <b>{{ item.student }} · {{ item.course }}</b>
    <p>{{ item.reason }}</p>
    <label
      >处理结果<select v-model="form.action">
        <option value="KEEP">维持原分</option>
        <option value="CHANGE">更正成绩</option>
      </select></label
    >
    <template v-if="form.action === 'CHANGE'">
      <div class="pair">
        <label>平时分<input type="number" v-model.number="form.usual" required min="0" max="100" /></label>
        <label>期末分<input type="number" v-model.number="form.exam" required min="0" max="100" /></label>
      </div>
      <span>总评将由 {{ item.total }} 调整为 {{ grade(form, item.weight) ?? '—' }} 分。</span>
    </template>
    <label
      >答复学生<textarea
        v-model.trim="form.reply"
        maxlength="250"
        required
        placeholder="填写核对依据和复核结论"
      ></textarea>
    </label>
  </Dialog>
</template>
