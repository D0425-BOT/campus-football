import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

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
        let msg = String(d.msg || '操作失败')
        if (msg.length > 220) msg = msg.slice(0, 220) + '…'
        ElMessage({ message: msg, type: d.code >= 500 ? 'error' : 'warning',
                    duration: d.code >= 500 ? 8000 : 5000, showClose: true })
        return Promise.reject(new Error(msg))
      }
      return d.data
    }
    return d
  },
  err => {
    ElMessage.error('网络异常：' + (err.message || '请确认后端已启动（8080）'))
    return Promise.reject(err)
  }
)

export default request
