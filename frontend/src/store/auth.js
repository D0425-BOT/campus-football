import { defineStore } from 'pinia'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('cf_token') || '',
    user: JSON.parse(localStorage.getItem('cf_user') || 'null'),
    menus: JSON.parse(localStorage.getItem('cf_menus') || '[]')
  }),
  getters: {
    logged: s => !!s.token,
    roleCode: s => s.user?.role_code || '',
    roleName: s => ({ SCHOOL: '学校端', COLLEGE: '学院端', REFEREE: '裁判端',
                      COACH: '教练端', STUDENT: '学生端' })[s.user?.role_code] || '未知角色'
  },
  actions: {
    setLogin(data) {
      this.token = data.token
      this.user = data.user
      this.menus = data.menus || []
      localStorage.setItem('cf_token', data.token)
      localStorage.setItem('cf_user', JSON.stringify(data.user))
      localStorage.setItem('cf_menus', JSON.stringify(this.menus))
    },
    logout() {
      this.token = ''; this.user = null; this.menus = []
      localStorage.removeItem('cf_token')
      localStorage.removeItem('cf_user')
      localStorage.removeItem('cf_menus')
    }
  }
})
