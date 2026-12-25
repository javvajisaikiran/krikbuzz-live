import axios from 'axios';

const API_BASE = import.meta.env.VITE_API_BASE_URL || '';

const api = axios.create({
  baseURL: API_BASE,
  headers: { 'Content-Type': 'application/json' },
  timeout: 15000,
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('kb_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 && localStorage.getItem('kb_token')) {
      const path = error.config?.url || '';
      if (!path.includes('/api/auth/login') && !path.includes('/api/auth/signup')) {
        localStorage.removeItem('kb_token');
        localStorage.removeItem('kb_user');
        window.dispatchEvent(new Event('kb:auth-expired'));
      }
    }
    return Promise.reject(error);
  }
);

export function getWsBaseUrl() {
  const explicit = import.meta.env.VITE_WS_BASE_URL;
  if (explicit) return explicit.replace(/\/+$/, '');
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}`;
}

export function extractErrorMessage(err, fallback = 'Something went wrong') {
  return err?.response?.data?.message || err?.response?.data?.error || err?.message || fallback;
}

export default api;
