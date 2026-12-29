import axios from 'axios'

const TOKEN_STORAGE_KEY = 'mailmind_auth_token'
const USER_STORAGE_KEY = 'mailmind_auth_user'

export const tokenStorage = {
  getToken: () => {
    try {
      return localStorage.getItem(TOKEN_STORAGE_KEY)
    } catch {
      return null
    }
  },
  getUser: () => {
    try {
      const raw = localStorage.getItem(USER_STORAGE_KEY)
      return raw ? JSON.parse(raw) : null
    } catch {
      return null
    }
  },
  setSession: (token, user) => {
    try {
      localStorage.setItem(TOKEN_STORAGE_KEY, token)
      localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(user))
    } catch {
      // Ignore storage quota errors
    }
  },
  clear: () => {
    try {
      localStorage.removeItem(TOKEN_STORAGE_KEY)
      localStorage.removeItem(USER_STORAGE_KEY)
    } catch {
      // Ignore storage errors
    }
  },
}

let unauthorizedHandler = null
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api',
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 12000,
})

api.interceptors.request.use((config) => {
  const token = tokenStorage.getToken()
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status
    const requestUrl = error?.config?.url || ''
    const message = error?.response?.data?.message || ''
    const isAuthAttempt = requestUrl.includes('/auth/login') || requestUrl.includes('/auth/register')
    const isThirdPartyOAuthError =
      /gmail|google oauth/i.test(message) ||
      status === 424

    // Only log the user out on genuine MailMind JWT 401 failures, never on Gmail OAuth errors
    if (status === 401 && !isAuthAttempt && !isThirdPartyOAuthError && tokenStorage.getToken()) {
      tokenStorage.clear()
      if (typeof unauthorizedHandler === 'function') {
        unauthorizedHandler(message || 'Your session expired. Please sign in again.')
      }
    }
    return Promise.reject(error)
  }
)

export const healthApi = {
  check: () => api.get('/health').then((res) => res.data),
}

export const authApi = {
  register: (payload) => api.post('/auth/register', payload).then((res) => res.data),
  login: (payload) => api.post('/auth/login', payload).then((res) => res.data),
  me: () => api.get('/auth/me').then((res) => res.data),
  logout: () => api.post('/auth/logout').then((res) => res.data),
  deleteAccount: (password) =>
    api.delete('/auth/account', { data: { password } }).then((res) => res.data),
}

export const emailApi = {
  getAll: (params = {}) => api.get('/emails', { params }).then((res) => res.data),
  getImportant: () => api.get('/emails/important').then((res) => res.data),
  search: (query) =>
    api.get('/emails/search', { params: { q: query } }).then((res) => res.data),
  getById: (id) => api.get(`/emails/${id}`).then((res) => res.data),
  create: (payload) => api.post('/emails', payload).then((res) => res.data),
  send: (payload) => api.post('/emails/send', payload, { timeout: 25000 }).then((res) => res.data),
  toggleImportant: (id, value) =>
    api
      .patch(`/emails/${id}/important`, null, {
        params: value !== undefined ? { value } : {},
      })
      .then((res) => res.data),
  markAsRead: (id, value = true) =>
    api
      .patch(`/emails/${id}/read`, null, { params: { value } })
      .then((res) => res.data),
  remove: (id) => api.delete(`/emails/${id}`),
}

export const taskApi = {
  getAll: (completed) =>
    api
      .get('/tasks', {
        params: completed !== undefined ? { completed } : {},
      })
      .then((res) => res.data),
  create: (payload) => api.post('/tasks', payload).then((res) => res.data),
  update: (id, payload) => api.put(`/tasks/${id}`, payload).then((res) => res.data),
  toggleComplete: (id, value) =>
    api
      .patch(`/tasks/${id}/complete`, null, {
        params: value !== undefined ? { value } : {},
      })
      .then((res) => res.data),
  remove: (id) => api.delete(`/tasks/${id}`),
}

export const dashboardApi = {
  getStats: () => api.get('/dashboard/stats').then((res) => res.data),
}

export const aiApi = {
  getStatus: () => api.get('/ai/status').then((res) => res.data),
  analyzeEmail: (emailId) =>
    api.post(`/ai/emails/${emailId}/analyze`, null, { timeout: 35000 }).then((res) => res.data),
}

export const emailAccountApi = {
  list: () => api.get('/email-accounts').then((res) => res.data),
  getGoogleAuthorizeUrl: () =>
    api.get('/email-accounts/google/authorize-url').then((res) => res.data),
  disconnect: (id) => api.delete(`/email-accounts/${id}`).then((res) => res.data),
}

export function extractApiError(error, fallback = 'Something went wrong. Please try again.') {
  if (error?.response?.data?.message) {
    return error.response.data.message
  }
  if (error?.code === 'ERR_NETWORK') {
    return 'Cannot connect to the MailMind backend server. Please verify the API is running.'
  }
  return fallback
}

export default api
