import { defineConfig } from 'vitest/config';

export default defineConfig({
    test: {
        include: ['tests/unit/**/*.test.js'],
        testTimeout: 30_000,
        // Two workers keep CPU and memory in check when several projects test at once; VITEST_MAX_WORKERS overrides it.
        maxWorkers: 2
    }
});
