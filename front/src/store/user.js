import { defineStore } from 'pinia'
import { ref } from 'vue'

const safeParse = (key) => {
  try {
    return JSON.parse(localStorage.getItem(key) || '{}')
  } catch {
    localStorage.removeItem(key)
    return {}
  }
}

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('yx.v2.token') || '')
  const userInfo = ref(safeParse('yx.v2.userInfo'))
  const adminToken = ref(localStorage.getItem('yx.v2.adminToken') || '')
  const adminInfo = ref(safeParse('yx.v2.adminInfo'))

  // 登录注册弹窗状态
  const showLoginDialog = ref(false)
  const showRegisterDialog = ref(false)

  const setToken = (newToken) => {
    token.value = newToken
    localStorage.setItem('yx.v2.token', newToken)
  }

  const setUserInfo = (info) => {
    userInfo.value = info
    localStorage.setItem('yx.v2.userInfo', JSON.stringify(info))
  }

  const setAdminToken = (newToken) => {
    adminToken.value = newToken
    localStorage.setItem('yx.v2.adminToken', newToken)
  }

  const setAdminInfo = (info) => {
    adminInfo.value = info
    localStorage.setItem('yx.v2.adminInfo', JSON.stringify(info))
  }

  const clearToken = () => {
    token.value = ''
    userInfo.value = {}
    localStorage.removeItem('yx.v2.token')
    localStorage.removeItem('yx.v2.userInfo')
  }

  const clearAdminToken = () => {
    adminToken.value = ''
    adminInfo.value = {}
    localStorage.removeItem('yx.v2.adminToken')
    localStorage.removeItem('yx.v2.adminInfo')
  }

  return {
    token,
    userInfo,
    adminToken,
    adminInfo,
    showLoginDialog,
    showRegisterDialog,
    setToken,
    setUserInfo,
    setAdminToken,
    setAdminInfo,
    clearToken,
    clearAdminToken
  }
})
