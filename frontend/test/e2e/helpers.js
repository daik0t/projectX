import { expect } from '@playwright/test';

export const testUser = {
    id: 1,
    displayName: 'Tester',
    email: 'test@example.com',
    emailVerified: false,
    createdAt: '2025-01-01T00:00:00Z',
};

export const testTags = [
    { id: 1, name: 'Категория' },
    { id: 2, name: 'Фильтр' },
    { id: 3, name: 'Неиспользуемый' },
];

export const initialVideos = [
    {
        id: 1,
        url: 'https://youtu.be/aaaaaaaaaaa',
        tags: [{ id: 1, name: 'Категория' }, { id: 2, name: 'Фильтр' }],
    },
    {
        id: 2,
        url: 'https://youtu.be/bbbbbbbbbbb',
        tags: [{ id: 1, name: 'Категория' }],
    },
];

function metadataFor(videos) {
    return Object.fromEntries(videos.map((video, index) => [
        video.id,
        {
            id: video.id,
            title: `Видео ${index + 1}`,
            url: video.url,
            thumbnail_url: '',
            tags: video.tags,
            savedAt: Date.now(),
        },
    ]));
}

function json(route, data, status = 200) {
    return route.fulfill({
        status,
        contentType: 'application/json',
        body: JSON.stringify(data),
    });
}

export async function mockApi(page, { auth = true, contextRoute = false, sessionValid = auth } = {}) {
    let videos = [...initialVideos];
    let authenticated = sessionValid;
    const routeTarget = contextRoute ? page.context() : page;

    await routeTarget.route((url) => url.pathname.startsWith('/api/'), async (route) => {
        const request = route.request();
        const url = new URL(request.url());
        const method = request.method();

        if (url.pathname === '/api/users/me') {
            if (!authenticated) {
                return json(route, { message: 'Unauthorized' }, 401);
            }
            return json(route, testUser);
        }
        if (url.pathname === '/api/tags' && method === 'GET') {
            return json(route, testTags);
        }
        if (url.pathname.startsWith('/api/tags/') && method === 'DELETE') {
            return route.fulfill({ status: 204, body: '' });
        }
        if (url.pathname === '/api/videos/me') {
            return json(route, videos);
        }
        if (url.pathname === '/api/auth/session/login' && method === 'POST') {
            authenticated = true;
            return json(route, {
                user: testUser,
                expiresIn: 3600,
            });
        }
        if (url.pathname === '/api/auth/session/logout' && method === 'POST') {
            authenticated = false;
            return route.fulfill({ status: 204, body: '' });
        }
        if (url.pathname === '/api/auth/login' && method === 'POST') {
            return json(route, {
                accessToken: 'test-token',
                tokenType: 'Bearer',
                expiresIn: 3600,
                user: testUser,
            });
        }
        if (url.pathname === '/api/auth/register' && method === 'POST') {
            return json(route, { message: 'Зарегистрировано' }, 201);
        }
        if (url.pathname === '/api/auth/forgot-password' && method === 'POST') {
            return json(route, { message: 'Инструкции отправлены' });
        }
        if (url.pathname === '/api/auth/reset-password' && method === 'POST') {
            return json(route, { message: 'Пароль изменён' });
        }
        if (url.pathname === '/api/auth/send-verification' && method === 'POST') {
            return json(route, { message: 'Письмо для подтверждения отправлено' });
        }
        if (url.pathname === '/api/auth/verify-email' && method === 'POST') {
            const body = request.postDataJSON();
            if (!body.token || body.token === 'invalid-token') {
                return json(route, { message: 'Недействительная ссылка' }, 400);
            }
            return json(route, { message: 'Email успешно подтвержден' });
        }
        if (url.pathname === '/api/users/me/email' && method === 'POST') {
            const body = request.postDataJSON();
            return json(route, {
                message: `Письмо для подтверждения отправлено на ${body.email}`,
            });
        }
        if (url.pathname === '/api/tags' && method === 'POST') {
            const body = request.postDataJSON();
            return json(route, { id: 4, name: body.name }, 201);
        }
        if (url.pathname.startsWith('/api/videos/') && url.pathname.endsWith('/tags') && method === 'PUT') {
            const id = Number(url.pathname.split('/')[3]);
            const body = request.postDataJSON();
            const video = videos.find((item) => item.id === id);
            if (!video) return route.fulfill({ status: 404, body: 'not found' });
            video.tags = body.tagIds
                .map((tagId) => testTags.find((tag) => tag.id === tagId))
                .filter(Boolean);
            return json(route, video);
        }
        if (url.pathname.startsWith('/api/videos/') && method === 'DELETE') {
            const id = Number(url.pathname.split('/').pop());
            videos = videos.filter((video) => video.id !== id);
            return route.fulfill({ status: 204, body: '' });
        }
        if (url.pathname === '/api/videos' && method === 'POST') {
            const body = request.postDataJSON();
            const created = { id: 3, url: body.url, tags: [] };
            videos = [created, ...videos];
            return json(route, created, 201);
        }

        return route.fulfill({ status: 404, body: 'not found' });
    });

    await routeTarget.route(/youtube\.com\/oembed/, (route) => route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
            title: 'Новое видео',
            thumbnail_url: 'https://example.com/thumb.jpg',
            author_name: 'Author',
            provider_name: 'YouTube',
        }),
    }));

    const metadata = metadataFor(initialVideos);

    // addInitScript с localStorage ненадёжен на about:blank, поэтому
    // сначала открываем origin, затем заполняем хранилище.
    await page.goto('/login');
    await page.evaluate(({ user, cache, withAuth }) => {
        if (withAuth) {
            localStorage.setItem('user', JSON.stringify(user));
            localStorage.setItem('tokenExpiresAt', String(Date.now() + 60 * 60 * 1000));
        }
        localStorage.setItem('yt_metadata:1', JSON.stringify(cache));
    }, { user: testUser, cache: metadata, withAuth: auth });
}

export async function waitForMain(page) {
    await expect(page.locator('.video-card')).toHaveCount(2);
    await expect(page.getByText('Видео 1')).toBeVisible();
}
