<script setup>
import { ref } from 'vue'
import {
  UserRound,
  LockKeyhole,
  Eye,
  EyeOff,
  ArrowRight,
  GraduationCap,
  BookOpenCheck,
  Landmark,
} from 'lucide-vue-next'
import Campus from './Campus.vue'
defineProps(['busy', 'error'])
const emit = defineEmits(['login'])
const demos = [
  ['T001', '教师', BookOpenCheck],
  ['admin', '教务员', Landmark],
  ['20250001', '学生', GraduationCap],
]
const login = ref('T001'),
  password = ref('Grade@2026'),
  show = ref(false)
function demo(id) {
  login.value = id
  password.value = 'Grade@2026'
}
</script>
<template>
  <main class="welcome">
    <section class="art">
      <div class="brand"><img src="/mark.svg" />知衡教务</div>
      <div class="coverTitle">
        <span>ACADEMIC AFFAIRS</span>
        <h1>大学成绩管理系统</h1>
        <p>课程成绩录入、审核发布与学业查询</p>
      </div>
      <Campus />
    </section>
    <section class="access">
      <form class="login" @submit.prevent="emit('login', { login, password })">
        <div class="mobileBrand brand"><img src="/mark.svg" />知衡教务</div>
        <h1>欢迎登录</h1>
        <p>请使用教务账号或下方演示账号登录</p>
        <label
          >账号
          <div class="field">
            <UserRound /><input
              required
              v-model.trim="login"
              autocomplete="username"
              placeholder="学号、工号或教务账号"
            /></div
        ></label>
        <label
          >密码
          <div class="field">
            <LockKeyhole /><input
              required
              v-model="password"
              :type="show ? 'text' : 'password'"
              autocomplete="current-password"
            />
            <button type="button" class="bare" aria-label="显示或隐藏密码" @click="show = !show">
              <component :is="show ? EyeOff : Eye" />
            </button></div
        ></label>
        <p v-if="error" class="err" role="alert">{{ error }}</p>
        <button class="primary loginButton" :disabled="busy">
          {{ busy ? '登录中…' : '登录系统' }}<ArrowRight />
        </button>
        <div class="divider">选择演示身份</div>
        <div class="demos">
          <button
            type="button"
            v-for="[id, n, icon] of demos"
            :key="id"
            @click="demo(id)"
            :class="{ chosen: id === login }"
          >
            <component :is="icon" />{{ n }}
          </button>
        </div>
        <small>演示密码为 Grade@2026，选择身份后自动填入。</small>
      </form>
    </section>
  </main>
</template>
