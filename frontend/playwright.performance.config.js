import { defineConfig } from '@playwright/test';

export default defineConfig({
    testDir: './test/performance',
    fullyParallel: false,
    workers: 1,
    timeout: 180_000,
    reporter: [['list']],
    outputDir: './test-results/performance',
    use: {
        baseURL: 'http://127.0.0.1:4173',
        headless: true,
    },
    webServer: {
        command: 'npm run preview -- --host 127.0.0.1 --port 4173',
        url: 'http://127.0.0.1:4173',
        reuseExistingServer: false,
        timeout: 120_000,
    },
});
