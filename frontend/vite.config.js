import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  // No desenvolvimento, a tela roda na porta 5173 e repassa /api para o Spring
  server: { proxy: { '/api': 'http://127.0.0.1:8080' } },
  // No build, vai para dentro do Spring, que serve tela e API juntos
  build: { outDir: '../backend/src/main/resources/static', emptyOutDir: true },
});
