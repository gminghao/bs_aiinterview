import { fileURLToPath, URL } from 'node:url';
import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
// 开发期经 Vite 代理访问后端：后端无 CORS 配置（WebMvcConfig 只注册了
// LoginInterceptor），禁止假设后端已放行跨域。生产部署时由 Nginx/同域反代 /api。
export default defineConfig({
    plugins: [vue()],
    resolve: {
        alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
    },
    server: {
        port: 5173,
        host: '0.0.0.0',
        proxy: {
            '/api': {
                target: 'http://localhost:8123',
                changeOrigin: true
            }
        }
    }
});
