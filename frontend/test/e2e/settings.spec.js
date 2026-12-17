import { test, expect } from '@playwright/test';
import { mockApi, testUser } from './helpers';

async function openSettings(page) {
    await mockApi(page);
    await page.goto('/settings');
    await expect(page.getByText('Tester')).toBeVisible();
}

test.describe('settings', () => {
    test('переключает вкладки, меняет пароль и удаляет теги', async ({ page }) => {
        await openSettings(page);

        await page.getByRole('tab', { name: 'Управление тэгами' }).click();
        await expect(page.getByRole('button', { name: 'Удалить' })).toBeVisible();

        await page.getByRole('tab', { name: 'Профиль' }).click();
        await page.getByRole('button', { name: 'Сменить пароль' }).click();
        await expect(page.getByText('Инструкции отправлены')).toBeVisible();

        page.once('dialog', (dialog) => dialog.accept());
        await page.getByRole('tab', { name: 'Управление тэгами' }).click();
        await page.locator('#place-tags-settings label.tag-item', { hasText: 'Категория' }).click();
        await page.getByRole('button', { name: 'Удалить' }).click();

        await expect(page.getByRole('checkbox', { name: /Категория/ })).toHaveCount(0);
    });

    test('создаёт тег в настройках', async ({ page }) => {
        await openSettings(page);
        await page.getByRole('tab', { name: 'Управление тэгами' }).click();

        await page.getByRole('button', { name: /Добавить тэг/ }).click();
        await page.getByLabel('Новый тэг').fill('Новый тег');
        await page.getByRole('button', { name: 'Сохранить тэг' }).click();

        await expect(page.getByText('Новый тег')).toBeVisible();
    });

    test('подтверждает уже привязанный email', async ({ page }) => {
        await openSettings(page);

        await page.getByRole('button', { name: 'Подтвердить почту' }).click();

        await expect(page.getByText(/Письмо для подтверждения отправлено/)).toBeVisible();
        await expect(page.getByLabel('Email')).toHaveCount(0);
    });

    test('привязывает email через профиль', async ({ page }) => {
        await mockApi(page);
        await page.route('**/api/users/me', (route) => route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({ ...testUser, email: null, emailVerified: false }),
        }));
        await page.goto('/settings');
        await expect(page.getByText('Tester')).toBeVisible();

        await page.getByRole('button', { name: 'Привязать почту' }).click();
        await page.getByLabel('Email').fill('new@example.com');
        await page.getByRole('button', { name: 'Отправить письмо' }).click();

        await expect(page.getByText(/Письмо для подтверждения отправлено на new@example.com/))
            .toBeVisible();
        await expect(page.locator('.profile-email')).toHaveText('new@example.com');
    });

    test('показывает ошибку смены пароля', async ({ page }) => {
        await mockApi(page);
        await page.route('**/api/auth/forgot-password', (route) => route.fulfill({
            status: 500,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'Почта недоступна' }),
        }));
        await page.goto('/settings');
        await page.getByRole('button', { name: 'Сменить пароль' }).click();

        await expect(page.getByText('Почта недоступна')).toBeVisible();
    });

    test('частично удаляет теги при ошибке', async ({ page }) => {
        await mockApi(page);
        await page.route(/\/api\/tags\/\d+$/, (route) => {
            const id = Number(new URL(route.request().url()).pathname.split('/').pop());
            return route.fulfill({
                status: id === 1 ? 204 : 500,
                contentType: 'application/json',
                body: id === 1 ? '' : JSON.stringify({ message: 'Не удалось' }),
            });
        });

        page.once('dialog', (dialog) => dialog.accept());
        await page.goto('/settings');
        await page.getByRole('tab', { name: 'Управление тэгами' }).click();
        await page.locator('#place-tags-settings label.tag-item', { hasText: 'Категория' }).click();
        await page.locator('#place-tags-settings label.tag-item', { hasText: 'Фильтр' }).click();
        await page.getByRole('button', { name: 'Удалить' }).click();

        await expect(page.getByText('Не удалось удалить тэгов: 1')).toBeVisible();
        await expect(page.getByRole('checkbox', { name: /Категория/ })).toHaveCount(0);
        await expect(page.getByRole('checkbox', { name: /Фильтр/ })).toBeVisible();
    });
});
