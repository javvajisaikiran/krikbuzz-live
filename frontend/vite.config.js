import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '..', '');
  const backendUrl = (env.BACKEND_URL || `http://localhost:${env.BACKEND_PORT || 5000}`).replace(/\/+$/, '');

  return {
    envDir: '..',
    plugins: [react()],
    server: {
      host: 'localhost',
      port: Number(env.FRONTEND_PORT) || 5173,
      strictPort: true,
      proxy: {
        '/api': { target: backendUrl, changeOrigin: true },
        '/ws': { target: backendUrl.replace(/^http/, 'ws'), ws: true },
      },
    },
    test: {
      environment: 'jsdom',
      globals: true,
      setupFiles: './tests/setup.js',
    },
  };
});
