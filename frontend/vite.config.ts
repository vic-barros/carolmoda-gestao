import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

// Em desenvolvimento (npm run dev), as telas abrem em http://localhost:5173 e as chamadas a /api vão para o
// Spring Boot em http://localhost:8080. Para o .jar, o build vai para dentro do Spring (target/classes/static),
// e telas e API ficam no mesmo endereço.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  build: {
    outDir: '../target/classes/static',
    emptyOutDir: true,
  },
});
