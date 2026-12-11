import { test, expect } from '@playwright/test';
import { mockApi, waitForMain } from './helpers';

test.describe('auth and account recovery', () => {
    test('логин открывает главную и сохраняет сессию', async ({ page }) => {
        await mockApi(page, { auth: false });

        await page.getByLabel('Email').fill('test@example.com');
        await page.getByLabel('Пароль').fill('password123');
        await page.getByRole('button', { name: 'Подтвердить' }).click();

        await expect(page).toHaveURL(/\/$/);
        await waitForMain(page);
        expect(await page.evaluate(() => localStorage.getItem('user'))).not.toBeNull();
        expect(await page.evaluate(() => localStorage.getItem('accessToken'))).toBeNull();
    });

    test('ошибка логина показывается на форме', async ({ page }) => {
        await mockApi(page, { auth: false });
        await page.route('**/api/auth/session/login', (route) => route.fulfill({
            status: 401,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'Неверный пароль' }),
        }));

        await page.getByLabel('Email').fill('test@example.com');
        await page.getByLabel('Пароль').fill('wrong');
        await page.getByRole('button', { name: 'Подтвердить' }).click();

        await expect(page.getByText('Неверный пароль')).toBeVisible();
    });

    test('валидация регистрации', async ({ page }) => {
        await mockApi(page, { auth: false });
        await page.goto('/register');
        await page.locator('#auth-widget-form').evaluate((form) => { form.noValidate = true; });

        await page.getByLabel('Имя пользователя').fill('x');
        await page.getByLabel('Email').fill('new@example.com');
        await page.getByLabel('Пароль').fill('password123');
        await page.getByRole('button', { name: 'Подтвердить' }).click();

        await expect(page.getByText(/Имя: 3–30 символов/)).toBeVisible();
    });

    test('регистрация переводит на логин', async ({ page }) => {
        await mockApi(page, { auth: false });
        await page.goto('/register');

        await page.getByLabel('Имя пользователя').fill('New_User');
        await page.getByLabel('Email').fill('new@example.com');
        await page.getByLabel('Пароль').fill('password123');
        await page.getByRole('button', { name: 'Подтвердить' }).click();

        await expect(page).toHaveURL(/\/login$/);
    });

    test('восстановление пароля: успех и ошибка', async ({ page }) => {
        await mockApi(page, { auth: false });
        await page.goto('/forgot-password');

        await page.getByLabel('Email').fill('test@example.com');
        await page.getByRole('button', { name: 'Отправить' }).click();
        await expect(page.getByText('Инструкции отправлены')).toBeVisible();

        await page.route('**/api/auth/forgot-password', (route) => route.fulfill({
            status: 500,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'Почта недоступна' }),
        }));
        await page.goto('/forgot-password');
        await page.getByLabel('Email').fill('test@example.com');
        await page.getByRole('button', { name: 'Отправить' }).click();

        await expect(page.getByText('Почта недоступна')).toBeVisible();
    });

    test('reset password: отсутствие токена и несовпадение', async ({ page }) => {
        await mockApi(page, { auth: false });

        await page.goto('/reset-password');
        await expect(page.getByText(/Ссылка недействительна/)).toBeVisible();

        await page.goto('/reset-password?token=reset-token');
        await page.getByLabel('Новый пароль', { exact: true }).fill('password123');
        await page.getByLabel('Повторите новый пароль').fill('different123');
        await page.getByRole('button', { name: 'Сохранить пароль' }).click();

        await expect(page.getByText('Пароли не совпадают')).toBeVisible();
    });

    test('reset password: успешный сброс', async ({ page }) => {
        await mockApi(page, { auth: false });
        await page.goto('/reset-password?token=reset-token');

        await page.getByLabel('Новый пароль', { exact: true }).fill('password123');
        await page.getByLabel('Повторите новый пароль').fill('password123');
        await page.getByRole('button', { name: 'Сохранить пароль' }).click();

        await expect(page.getByText('Пароль изменён')).toBeVisible();
        await expect(page).toHaveURL(/\/login$/, { timeout: 4000 });
    });

    test('просроченная сессия ведёт на логин', async ({ page }) => {
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);

        await page.evaluate(() => {
            localStorage.setItem('tokenExpiresAt', String(Date.now() - 60_000));
        });
        await page.goto('/settings');

        await expect(page).toHaveURL(/\/login$/);
        await expect(page.locator('.auth-widget-title')).toHaveText('Авторизация');
        expect(await page.evaluate(() => localStorage.getItem('user'))).toBeNull();
    });
});
