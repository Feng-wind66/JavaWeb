<script setup>
import { ref } from 'vue'
import { UserRound, LockKeyhole, Eye, EyeOff, ArrowRight } from 'lucide-vue-next'

defineProps(['busy', 'error'])
const emit = defineEmits(['login'])
const demos = [
  ['T001', '教师'],
  ['admin', '教务员'],
  ['20250001', '学生'],
]
const login = ref('T001'),
  password = ref('Grade@2026'),
  show = ref(false)

function demo(id) {
  login.value = id
  password.value = 'Grade@2026'
  show.value = false
}
</script>

<template>
  <main class="welcome">
    <form class="login" @submit.prevent="emit('login', { login, password })">
      <div class="brand"><img src="/mark.svg" alt="" />知衡教务</div>
      <h1>大学成绩管理系统</h1>
      <div class="identity">
        <span>演示身份</span>
        <div class="demos" role="group" aria-label="选择演示身份，自动填入账号和密码">
          <button
            type="button"
            v-for="[id, name] of demos"
            :key="id"
            @click="demo(id)"
            :aria-pressed="id === login"
          >
            {{ name }}
          </button>
        </div>
      </div>
      <label for="account">账号</label>
      <div class="field">
        <UserRound />
        <input
          id="account"
          required
          v-model.trim="login"
          autocomplete="username"
          placeholder="学号、工号或教务账号"
        />
      </div>
      <label for="password">密码</label>
      <div class="field">
        <LockKeyhole />
        <input
          id="password"
          required
          v-model="password"
          :type="show ? 'text' : 'password'"
          autocomplete="current-password"
          placeholder="请输入密码"
        />
        <button type="button" class="bare" :aria-label="show ? '隐藏密码' : '显示密码'" @click="show = !show">
          <component :is="show ? EyeOff : Eye" />
        </button>
      </div>
      <p v-if="error" class="err" role="alert">{{ error }}</p>
      <button class="primary loginButton" :disabled="busy">
        {{ busy ? '登录中…' : '登录系统' }}<ArrowRight />
      </button>
    </form>
  </main>
</template>
