// 本地开发可由 .env.local 指定后端；生产构建默认交给同源 Nginx 代理。
export const apiBase = (import.meta.env.VITE_API_BASE_URL || (import.meta.env.DEV ? 'http://localhost:8080' : window.location.origin)).replace(/\/+$/, '')
