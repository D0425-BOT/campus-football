import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

/**
 * 后端错误信息统一转成人话：去掉内部编号、表名、字段名等技术口径。
 * 只做展示层润色，不改变错误本身的含义。
 */
function friendlyError(raw) {
  let s = String(raw || '操作失败').trim()
  // 系统繁忙类一律固定文案，不回显内部异常
  if (s.includes('系统繁忙') || s.includes('NullPointer') || s.includes('Exception')) return '系统繁忙，请稍后再试'
  // 去掉「比赛#12」「队伍#3」这类内部主键，换成通顺说法
  s = s.replace(/比赛#[0-9]+/g, '该场比赛')
  s = s.replace(/队伍#[0-9]+/g, '该队伍')
  s = s.replace(/赛事#[0-9]+/g, '该赛事')
  s = s.replace(/赛季#[0-9]+/g, '该赛季')
  s = s.replace(/(记录单|账号|记录)#[0-9]+/g, '该$1')
  s = s.replace(/#[0-9]+/g, '')
  // 去掉表名 d10_event 这类
  s = s.replace(/\bd\d{2}_[a-z_]+\b/g, '相关数据')
  // 常见技术方案语替换
  s = s.replace(/乐观锁/g, '数据已被他人更新，请刷新后重试')
  s = s.replace(/INSERT IGNORE/g, '')
  s = s.replace(/\b(status|version|org_id|team_id|event_id|match_id|user_id)\b/g, '')
  s = s.replace(/\s+/g, ' ').replace(/该(比赛|队伍|赛事|赛季|记录单|账号|记录)\s+/g, '该$1')
  s = s.replace(/维护\s*相关数据/g, '完善基础数据')
  s = s.replace(/[，,]\s*[，,]/g, '，').trim()
  if (s.length > 200) s = s.slice(0, 200) + '…'
  return s || '操作失败，请稍后重试'
}

const request = axios.create({
  baseURL: '/api',
  timeout: 30000,
  validateStatus: s => s >= 200 && s < 300
})

request.interceptors.request.use(cfg => {
  const token = localStorage.getItem('cf_token')
  if (token) cfg.headers.Authorization = 'Bearer ' + token
  return cfg
})

request.interceptors.response.use(
  res => {
    const d = res.data
    if (d && typeof d === 'object' && 'code' in d) {
      if (d.code === 401) {
        localStorage.removeItem('cf_token')
        localStorage.removeItem('cf_user')
        router.push('/login')
        ElMessage.error('登录已过期，请重新登录')
        return Promise.reject(new Error('401'))
      }
      if (d.code !== 200) {
        const msg = friendlyError(String(d.msg || '操作失败'))
        ElMessage({ message: msg, type: 'error', duration: 6000, showClose: true })
        return Promise.reject(new Error(msg))
      }
      return d.data
    }
    return d
  },
  err => {
    ElMessage.error('暂时无法连接服务，请确认后端已启动后重试')
    return Promise.reject(err)
  }
)

export default request
