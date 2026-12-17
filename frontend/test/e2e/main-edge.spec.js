import { test, expect } from '@playwright/test';
import { mockApi, waitForMain } from './helpers';

test.describe('main page states and errors', () => {
    test('пустой список видео', async ({ page }) => {
        await mockApi(page);
        await page.route('**/api/videos/me', (route) => route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: '[]',
        }));
        await page.goto('/');

        await expect(page.getByText('У вас пока нет видео.')).toBeVisible();
        await expect(page.locator('#tags-list .video-tag')).toHaveCount(1);
        await expect(page.locator('#tags-list')).toContainText('все');
    });

    test('фильтр без результатов и сброс', async ({ page }) => {
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);

        await page.locator('#btn-filter').click();
        await page.locator('#place-tags-filter label.tag-item', { hasText: 'Неиспользуемый' }).click();
        await page.getByRole('button', { name: 'Применить' }).click();

        await expect(page.getByText('По выбранным тегам видео не найдены.')).toBeVisible();
        await expect(page.locator('#raw-path')).toHaveValue('Tester>видео>Неиспользуемый');

        await page.getByRole('button', { name: 'Сбросить' }).click();

        await expect(page.getByText('По выбранным тегам видео не найдены.')).toHaveCount(0);
        await expect(page.locator('#raw-path')).toHaveValue('Tester>видео');
        await waitForMain(page);
    });

    test('несколько фильтров и категория', async ({ page }) => {
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);

        await page.locator('#btn-filter').click();
        await page.locator('#place-tags-filter label.tag-item', { hasText: 'Фильтр' }).click();
        await page.locator('#place-tags-filter label.tag-item', { hasText: 'Неиспользуемый' }).click();
        await page.getByRole('button', { name: 'Применить' }).click();

        await expect(page.locator('#raw-path')).toHaveValue('Tester>видео>Фильтр_Неиспользуемый');
        await expect(page.getByText('Видео 2')).toHaveCount(0);

        await page.keyboard.press('Escape');
        await page.locator('#tags-list .video-tag[data-tag-id="1"]').click();

        await expect(page.locator('#raw-path')).toHaveValue('Tester>видео>Категория>Фильтр_Неиспользуемый');
        await expect(page.locator('#tags-list .video-tag[data-tag-id="1"]')).toHaveAttribute('aria-pressed', 'true');
    });

    test('свойства видео', async ({ page }) => {
        await mockApi(page);
        await page.goto('/');
        await waitForMain(page);

        await page.locator('.video-card').first().click({ button: 'right' });
        await page.locator('#btn-properties').click();

        const dialog = page.locator('#properties-window');
        await expect(dialog).toHaveClass(/show/);
        await expect(dialog).toContainText('Видео 1');
        await expect(dialog).toContainText('Категория, Фильтр');
        await expect(dialog).toContainText('https://youtu.be/aaaaaaaaaaa');
    });

    test('ошибка добавления оставляет модалку открытой', async ({ page }) => {
        await mockApi(page);
        await page.route('**/api/videos', (route) => route.fulfill({
            status: 500,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'Не удалось создать видео' }),
        }));
        await page.goto('/');
        await waitForMain(page);

        await page.locator('#btn-add').click();
        await page.locator('#input-link').fill('https://youtu.be/ccccccccccc');
        await page.locator('#add-window #btn-apply').click();

        await expect(page.getByText(/Ошибка при добавлении/)).toBeVisible();
        await expect(page.locator('#add-window')).toHaveClass(/show/);
    });

    test('500 при загрузке списка и повтор', async ({ page }) => {
        let fail = true;
        await mockApi(page);
        await page.route('**/api/videos/me', (route) => (
            fail
                ? route.fulfill({
                    status: 500,
                    contentType: 'application/json',
                    body: JSON.stringify({ message: 'Сервер видео упал' }),
                })
                : route.fulfill({
                    status: 200,
                    contentType: 'application/json',
                    body: JSON.stringify([
                        { id: 1, url: 'https://youtu.be/aaaaaaaaaaa', tags: [] },
                    ]),
                })
        ));
        await page.goto('/');

        await expect(page.getByRole('alert')).toBeVisible();
        fail = false;
        await page.getByRole('button', { name: 'Повторить' }).click();

        await expect(page.locator('.video-card')).toHaveCount(1);
    });

    test('401 на списке перенаправляет на логин', async ({ page }) => {
        await mockApi(page);
        await page.route('**/api/videos/me', (route) => route.fulfill({
            status: 401,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'Unauthorized' }),
        }));
        await page.goto('/');

        await expect(page).toHaveURL(/\/login$/);
        await expect(page.locator('.auth-widget-title')).toHaveText('Авторизация');
    });

    test('ошибка oEmbed не убирает добавленную карточку', async ({ page }) => {
        await mockApi(page);
        await page.route(/youtube\.com\/oembed/, (route) => route.fulfill({
            status: 500,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'oEmbed unavailable' }),
        }));
        await page.goto('/');
        await waitForMain(page);

        await page.locator('#btn-add').click();
        await page.locator('#input-link').fill('https://youtu.be/ccccccccccc');
        await page.locator('#add-window #btn-apply').click();

        await expect(page.locator('#add-window')).not.toHaveClass(/show/);
        await expect(page.locator('.video-card')).toHaveCount(3);
        await expect(page.getByText('Без названия')).toBeVisible();
    });

    test('добавляет видео через провайдера из официального oEmbed-реестра', async ({ page }) => {
        await mockApi(page);
        await page.route(/coub\.com\/api\/oembed/, (route) => route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
                type: 'video',
                title: 'Crocodile Tears',
                author_name: 'Denis Kryukov',
                provider_name: 'Coub',
            }),
        }));
        await page.goto('/');
        await waitForMain(page);

        await page.locator('#btn-add').click();
        await page.locator('#input-link').fill('https://coub.com/view/kgq9gae');
        await page.locator('#add-window #btn-apply').click();

        await expect(page.locator('#add-window')).not.toHaveClass(/show/);
        await expect(page.locator('.video-card')).toHaveCount(3);
        await expect(page.getByText('Crocodile Tears')).toBeVisible();
    });

    test('не добавляет аудио-сервис из реестра', async ({ page }) => {
        await mockApi(page);
        await page.route(/soundcloud\.com\/oembed/, (route) => route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
                type: 'rich',
                title: 'SoundCloud трек',
                provider_name: 'SoundCloud',
            }),
        }));
        await page.goto('/');
        await waitForMain(page);

        await page.locator('#btn-add').click();
        await page.locator('#input-link').fill('https://soundcloud.com/artist/track');
        await page.locator('#add-window #btn-apply').click();

        await expect(page.getByText('Можно добавлять только видео.')).toBeVisible();
        await expect(page.locator('.video-card')).toHaveCount(2);
        await expect(page.locator('#add-window')).toHaveClass(/show/);
    });
});
