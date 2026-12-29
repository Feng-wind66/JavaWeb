export const roles = { ADMIN: '教务员', TEACHER: '教师', STUDENT: '学生' }
export const statuses = {
  DRAFT: '录入中',
  SUBMITTED: '待审核',
  RETURNED: '已退回',
  PUBLISHED: '已发布',
  PENDING: '待复核',
  CHANGED: '已更正',
  KEPT: '维持原分',
}
export const labels = { majors: '专业', cohorts: '班级', courses: '课程', accounts: '账号', offerings: '开课' }
export const termName = (t) => (t ? t.slice(0, 9) + ' 学年 第' + (t.endsWith('1') ? '一' : '二') + '学期' : '')
export const when = (t) =>
  String(t || '')
    .replace('T', ' ')
    .slice(0, 16)
export const present = (v) => v !== null && v !== undefined && v !== ''
export const valid = (v) => Number.isInteger(v) && v >= 0 && v <= 100
export const grade = (row, w) =>
  valid(row.usual) && valid(row.exam) ? Math.floor((row.usual * w + row.exam * (100 - w) + 50) / 100) : null
export const gpa = (score) => (score < 60 ? 0 : Math.min(4, (score - 50) / 10))
export const percent = (x, y) => (y ? Math.round((x * 100) / y) + '%' : '—')
export const matches = (q, ...values) => values.join(' ').toLowerCase().includes(q.trim().toLowerCase())
export async function api(path, method = 'GET', data) {
  const options = { method, headers: { Accept: 'application/json' }, cache: 'no-store' }
  if (method !== 'GET') {
    options.headers['Content-Type'] = 'application/json'
    options.body = JSON.stringify(data ?? {})
  }
  const response = await fetch('/api/' + path, options)
  const text = await response.text()
  let body
  try {
    body = text ? JSON.parse(text) : null
  } catch {
    throw new Error('无法读取服务响应，请检查后端')
  }
  if (!response.ok) {
    const e = new Error(body?.message || '服务暂时不可用，请重试')
    e.status = response.status
    throw e
  }
  return body
}
// 保存成带 BOM 的 UTF-8 CSV。引号转义，并避免电子表格执行以特殊符号开头的内容。
export function csv(filename, rows) {
  const quote = (value) => {
    let s = String(value ?? '')
    if (/^[\s]*[=+@-]/.test(s)) s = "'" + s
    return '"' + s.replaceAll('"', '""') + '"'
  }
  const blob = new Blob(['\uFEFF' + rows.map((r) => r.map(quote).join(',')).join('\r\n')], {
    type: 'text/csv;charset=utf-8',
  })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = filename + '.csv'
  a.click()
  setTimeout(() => URL.revokeObjectURL(a.href), 2000)
}
