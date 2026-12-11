import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vitest/config';

// The page imports the shared sign-in and API modules of the web app from the site root; tests find them in the checkout.
// Only those two files are mapped: Vite also names the admin's own files `/js/...`, so a wider alias would capture them.
const shared = name => fileURLToPath(new URL(`../webapp/src/js/${name}`, import.meta.url));

export default defineConfig({
    resolve: {
        alias: [
            { find: /^\/js\/api\.js$/u, replacement: shared('api.js') },
            { find: /^\/js\/auth\.js$/u, replacement: shared('auth.js') }
        ]
    },
    test: {
        include: ['tests/unit/**/*.test.js'],
        testTimeout: 30_000,
        // Two workers keep CPU and memory in check when several projects test at once; VITEST_MAX_WORKERS overrides it.
        maxWorkers: 2
    }
});
