import { defineConfig, mergeConfig } from 'vitest/config'
import base from './vite.config'
export default defineConfig(env => mergeConfig((base as any)(env), defineConfig({
  test: { environment: 'jsdom', environmentOptions: { jsdom: { url: 'http://localhost/' } }, globals: true, setupFiles: ['./tests/setup.ts'], css: false, testTimeout: 15000 } })))
