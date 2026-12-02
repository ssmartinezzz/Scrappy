import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

const immutableAssets = {
  name: 'immutable-assets',
  configurePreviewServer(server) {
    server.middlewares.use((req, res, next) => {
      if (req.url.startsWith('/assets/')) {
        res.setHeader('Cache-Control', 'public, max-age=31536000, immutable');
      }
      next();
    });
  },
};

export default defineConfig(({ command, mode }) => {
  if (command === 'build' && mode !== 'development' && !process.env.VITE_API_BASE_URL) {
    throw new Error(
      'VITE_API_BASE_URL is required for a production build (vite build) — ' +
      'unset only, `vite dev` keeps using the local proxy to localhost:3000. ' +
      'Set it to the backend service origin (see frontend/.env.example) before building.'
    );
  }

  return {
  plugins: [react(), immutableAssets],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  build: {
    outDir:     'dist',
    emptyOutDir: true,
    sourcemap:  false,
    rollupOptions: {
      output: {
        chunkFileNames:  'assets/[name]-[hash].js',
        entryFileNames:  'assets/[name]-[hash].js',
        assetFileNames:  'assets/[name]-[hash].[ext]',
        codeSplitting: {
          groups: [{ name: 'vendor', test: /node_modules.*\.m?js$/, tags: ['$initial'] }],
        },
      }
    }
  },
  server: {
    proxy: {
      '/api': 'http://localhost:3000'
    }
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/test/setup.js',
    css: false,
    include: ['src/**/*.test.{js,jsx}'],
    coverage: {
      provider: 'v8',
      reporter: ['text', 'html'],
      exclude: ['src/main.jsx', 'src/components/ui/**', 'src/test/**'],
    },
  }
  };
});
