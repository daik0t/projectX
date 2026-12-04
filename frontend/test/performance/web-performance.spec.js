import { test, expect } from '@playwright/test';
import { mockApi, waitForMain } from '../e2e/helpers';

test.describe('web performance', () => {
    test('начальная загрузка укладывается в бюджет', async ({ page }) => {
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);
        await page.waitForLoadState('load');

        const metrics = await page.evaluate(() => {
            const nav = performance.getEntriesByType('navigation')[0];
            return {
                domContentLoaded: nav.domContentLoadedEventEnd - nav.startTime,
                load: nav.loadEventEnd - nav.startTime,
                resources: performance.getEntriesByType('resource').length,
            };
        });

        expect(metrics.domContentLoaded).toBeLessThan(3000);
        expect(metrics.load).toBeLessThan(5000);
        expect(metrics.resources).toBeLessThan(30);
    });

    test('применение фильтра укладывается в бюджет', async ({ page }) => {
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);

        const started = Date.now();
        await page.locator('#btn-filter').click();
        await page.locator('#place-tags-filter label.tag-item', { hasText: 'Фильтр' }).click();
        await page.getByRole('button', { name: 'Применить' }).click();
        await expect(page.locator('#raw-path')).toHaveValue('Tester>видео>Фильтр');

        expect(Date.now() - started).toBeLessThan(2000);
    });
});
