import { test, expect } from '@playwright/test';
import { mockApi, waitForMain } from './helpers';

test.describe('router', () => {
    test('404 для неизвестного маршрута', async ({ page }) => {
        await mockApi(page);
        await page.goto('/unknown-route');

        await expect(page.getByText(/404/)).toBeVisible();
    });

    test('авторизованный пользователь с /login попадает на главную', async ({ page }) => {
        await mockApi(page);
        await page.goto('/login');

        await expect(page).toHaveURL(/\/$/);
        await waitForMain(page);
    });

    test('просроченный токен очищает сессию', async ({ page }) => {
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);

        await page.evaluate(() => {
            localStorage.setItem('tokenExpiresAt', String(Date.now() - 60_000));
        });
        await page.goto('/settings');

        await expect(page).toHaveURL(/\/login$/);
        expect(await page.evaluate(() => localStorage.getItem('accessToken'))).toBeNull();
    });
});
