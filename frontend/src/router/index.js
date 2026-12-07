import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../store/auth'
import { ElMessage } from 'element-plus'
import { role, roleName } from '../utils/perm'

const routes = [
  // 登录前的公开门户首页：展示系统定位、五端职责与核心功能
  { path: '/', component: () => import('../views/Landing.vue'), meta: { public: true } },
  { path: '/login', component: () => import('../views/Login.vue'), meta: { public: true } },
  { path: '/register', component: () => import('../views/Register.vue'), meta: { public: true } },
  {
    path: '/app', component: () => import('../layouts/MainLayout.vue'), redirect: '/home',
    // 子路由全部写绝对路径，保证业务 URL（/home、/score/flow 等）与原来一致
    children: [
      { path: '/home', component: () => import('../views/Home.vue') },
      { path: '/base/account', component: () => import('../views/BaseAccount.vue'), meta: { roles: ['SCHOOL'] } },
      { path: '/base/season', component: () => import('../views/BaseSeason.vue'), meta: { roles: ['SCHOOL'] } },
      { path: '/reg/apply', component: () => import('../views/RegApply.vue'), meta: { roles: ['SCHOOL','COLLEGE','STUDENT'] } },
      { path: '/schedule/arrange', component: () => import('../views/SchArrange.vue'), meta: { roles: ['SCHOOL'] } },
      { path: '/ref/task', component: () => import('../views/RefTask.vue'), meta: { roles: ['REFEREE'] } },
      { path: '/score/flow', component: () => import('../views/ScoreFlow.vue'), meta: { roles: ['SCHOOL','COLLEGE'] } },
      { path: '/disc/card', component: () => import('../views/DiscCard.vue'), meta: { roles: ['SCHOOL','STUDENT'] } },
      { path: '/train/plan', component: () => import('../views/TrainPlan.vue'), meta: { roles: ['COACH'] } },
      { path: '/venue/approve', component: () => import('../views/VenueApprove.vue'), meta: { roles: ['SCHOOL'] } },
      { path: '/college/coord', component: () => import('../views/CollegeCoord.vue'), meta: { roles: ['COLLEGE'] } },
      { path: '/stu/attend', component: () => import('../views/StuAttend.vue'), meta: { roles: ['STUDENT'] } },
      { path: '/my/profile', component: () => import('../views/MyProfile.vue') },
      { path: '/query/schedule', component: () => import('../views/QuerySchedule.vue') },
      { path: '/dashboard', component: () => import('../views/Dashboard.vue'), meta: { roles: ['SCHOOL','COLLEGE','REFEREE','COACH','STUDENT'] } },
      { path: '/report', component: () => import('../views/ReportCenter.vue'), meta: { roles: ['SCHOOL'] } },
      { path: '/notice/list', component: () => import('../views/NoticeList.vue') },
      { path: '/message/list', component: () => import('../views/MessageList.vue') },
      { path: '/sys/support', component: () => import('../views/SysSupport.vue'), meta: { roles: ['SCHOOL'] } },
      { path: '/data/:table', component: () => import('../views/DataTable.vue'), meta: { roles: ['SCHOOL','COLLEGE','REFEREE','COACH','STUDENT'] } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({ history: createWebHistory(), routes })
router.beforeEach((to, from, next) => {
  const auth = useAuthStore()
  if (to.meta.public) return next()
  if (!auth.logged) return next('/login')
  if (to.meta.roles && !to.meta.roles.includes(role())) {
    ElMessage.warning('这个页面是' + roleName() + '用的，已带你回首页')
    return next('/home')
  }
  next()
})
export default router
