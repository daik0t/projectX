import { test, expect } from '@playwright/test';
import { chromium } from 'playwright';
import { playAudit } from 'playwright-lighthouse';
import desktopConfig from 'lighthouse/core/config/lr-desktop-config.js';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createServer } from 'node:net';
import { mockApi, waitForMain } from '../e2e/helpers';

const DESKTOP_METRICS = {
    fcp: 2500,
    lcp: 4000,
    tbt: 300,
    cls: 0.1,
    si: 4000,
};

const MOBILE_METRICS = {
    fcp: 4000,
    lcp: 5000,
    tbt: 600,
    cls: 0.1,
    si: 6000,
};

function freePort() {
    return new Promise((resolve, reject) => {
        const server = createServer();
        server.once('error', reject);
        server.listen(0, '127.0.0.1', () => {
            const { port } = server.address();
            server.close(() => resolve(port));
        });
    });
}

async function auditPage({
    path,
    name,
    threshold,
    auth = true,
    config = desktopConfig,
    metrics = DESKTOP_METRICS,
    ready,
}) {
    const port = await freePort();
    const userDataDir = await mkdtemp(join(tmpdir(), 'frontup-lighthouse-'));
    const context = await chromium.launchPersistentContext(userDataDir, {
        headless: true,
        baseURL: 'http://127.0.0.1:4173',
        viewport: { width: 1280, height: 720 },
        args: [
            `--remote-debugging-port=${port}`,
            '--no-sandbox',
            '--disable-gpu',
        ],
    });

    try {
        const page = context.pages()[0] ?? await context.newPage();

        // Маршруты и localStorage должны быть общими для страницы,
        // которую Lighthouse откроет в том же persistent-контексте.
        await mockApi(page, { auth, contextRoute: true });
        await page.goto(path);
        await ready(page);

        const audit = {
            page,
            port,
            thresholds: {
                performance: threshold,
            },
            opts: {
                disableStorageReset: true,
            },
            reports: {
                formats: { json: true, html: true },
                name,
                directory: './lighthouse-report',
            },
        };
        if (config) audit.config = config;

        const { lhr } = await playAudit(audit);

        expect(lhr.categories.performance.score).toBeGreaterThanOrEqual(threshold / 100);
        expect(lhr.audits['first-contentful-paint'].numericValue).toBeLessThan(metrics.fcp);
        expect(lhr.audits['largest-contentful-paint'].numericValue).toBeLessThan(metrics.lcp);
        expect(lhr.audits['total-blocking-time'].numericValue).toBeLessThan(metrics.tbt);
        expect(lhr.audits['cumulative-layout-shift'].numericValue).toBeLessThan(metrics.cls);
        expect(lhr.audits['speed-index'].numericValue).toBeLessThan(metrics.si);
    } finally {
        await context.close();
        await rm(userDataDir, { recursive: true, force: true });
    }
}

test('Lighthouse desktop: главная страница', async () => {
    await auditPage({
        path: '/',
        name: 'main-desktop',
        threshold: 85,
        ready: waitForMain,
    });
});

test('Lighthouse desktop: настройки', async () => {
    await auditPage({
        path: '/settings',
        name: 'settings-desktop',
        threshold: 80,
        ready: async (page) => {
            await expect(page.getByText('Настройки')).toBeVisible();
        },
    });
});

test('Lighthouse desktop: логин', async () => {
    await auditPage({
        path: '/login',
        name: 'login-desktop',
        threshold: 85,
        auth: false,
        ready: async (page) => {
            await expect(page.locator('.auth-widget-title')).toHaveText('Авторизация');
        },
    });
});

test('Lighthouse mobile: главная страница', async () => {
    await auditPage({
        path: '/',
        name: 'main-mobile',
        threshold: 70,
        config: null,
        metrics: MOBILE_METRICS,
        ready: waitForMain,
    });
});

test('Lighthouse mobile: логин', async () => {
    await auditPage({
        path: '/login',
        name: 'login-mobile',
        threshold: 75,
        auth: false,
        config: null,
        metrics: MOBILE_METRICS,
        ready: async (page) => {
            await expect(page.locator('.auth-widget-title')).toHaveText('Авторизация');
        },
    });
});
