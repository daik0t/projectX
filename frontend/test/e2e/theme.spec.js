import { test, expect } from '@playwright/test';
import { mockApi, waitForMain } from './helpers';

test.describe('theme', () => {
    test('переключает тему и сохраняет выбор после перезагрузки', async ({ page }) => {
        await page.emulateMedia({ colorScheme: 'light' });
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);

        await page.locator('#btn-home').click();
        await page.locator('#btn-theme').click();

        await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
        expect(await page.evaluate(() => localStorage.getItem('theme'))).toBe('dark');
        expect(await page.evaluate(() => (
            getComputedStyle(document.documentElement).getPropertyValue('--surface').trim()
        ))).toBe('#18181b');

        await page.reload();
        await waitForMain(page);
        await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');

        await page.locator('#btn-home').click();
        await expect(page.locator('#btn-theme')).toHaveText('Включить светлую тему');
        await page.locator('#btn-theme').click();

        await expect(page.locator('html')).toHaveAttribute('data-theme', 'light');
        expect(await page.evaluate(() => localStorage.getItem('theme'))).toBe('light');
    });
});
