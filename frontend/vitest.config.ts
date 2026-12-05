import { defineConfig } from 'vitest/config';

export default defineConfig({
  test: {
    globals: true,
    // Avoid starting a separate Node process for each Angular/jsdom suite on Windows.
    pool: 'threads',
    maxWorkers: 1,
    environment: 'jsdom',
    setupFiles: ['src/test-setup.ts'],
    include: ['src/**/*.spec.ts'],
    testTimeout: 15000,
    hookTimeout: 15000
  }
});

