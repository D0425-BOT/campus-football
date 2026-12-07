import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { parseError, showGuide, KIND } from '../utils/errorCopy'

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

/** 按错误类型决定提示样式：还差一步/填错了用黄色，权限/状态过期用橙色，系统异常才用红色。 */
function toast(info) {
  const style = {
    [KIND.NEED_STEP]: { type: 'warning', duration: 4000, customClass: '' },
    [KIND.NEED_FILL]: { type: 'warning', duration: 4000, customClass: '' },
    [KIND.RULE]:     { type: 'warning', duration: 5000, customClass: '' },
    [KIND.BLOCKED]:  { type: 'warning', duration: 5000, customClass: 'err-blocked' },
    [KIND.SYSTEM]:   { type: 'error',   duration: 6000, customClass: '' }
  }[info.kind] || { type: 'warning', duration: 4500, customClass: '' }

  ElMessage({ message: info.message, ...style, showClose: true })
  showGuide(info)
}

request.interceptors.response.use(
  res => {
    const d = res.data
    if (d && typeof d === 'object' && 'code' in d) {
      if (d.code === 401) {
        localStorage.removeItem('cf_token')
        localStorage.removeItem('cf_user')
        router.push('/login')
        ElMessage.warning('登录时间到了，请重新登录')
        return Promise.reject(new Error('401'))
      }
      if (d.code !== 200) {
        const info = parseError(String(d.msg || '操作没成功'), d.code)
        toast(info)
        return Promise.reject(new Error(info.message))
      }
      return d.data
    }
    return d
  },
  err => {
    toast({ kind: KIND.SYSTEM, message: '连不上服务，检查后端是不是开着', hint: '', action: null })
    return Promise.reject(err)
  }
)

export default request
