import axios from 'axios'
const base = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'
const mock = import.meta.env.VITE_USE_MOCK !== 'false'
if (import.meta.env.PROD && !mock && !base.startsWith('https://') && !base.startsWith('/')) throw new Error('Production builds require an HTTPS API URL.')
export const SESSION_EXPIRED = 'dbu:session-expired'
// Session = HttpOnly cookie set by the backend; the frontend never sees or stores a token.
// CSRF = double-submit: Axios copies the XSRF-TOKEN cookie into the X-XSRF-TOKEN header (backend must validate it).
export const api = axios.create({ baseURL: base, withCredentials: true, timeout: 20000, xsrfCookieName: 'XSRF-TOKEN', xsrfHeaderName: 'X-XSRF-TOKEN', withXSRFToken: true })
api.interceptors.response.use(r => r, e => {
  const url: string = e.config?.url ?? ''
  if (e.response?.status === 401 && !url.startsWith('/auth/') && !url.startsWith('/staff/') && !url.startsWith('/admin/') && url !== '/students/me') window.dispatchEvent(new Event(SESSION_EXPIRED))
  return Promise.reject(e)
})

