import { screen, waitFor, within } from '@testing-library/dom';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderMain } from '../../src/pages/mainPage';
import { seedMetadata, seedSession } from '../helpers';
import { server, testVideos } from '../msw/server';

const RUTUBE_ID = '722cef65c5efdefd10d20ced8175dacb';
const VK_ID = '-22822305_456239017';

async function addUrl(url) {
    const user = userEvent.setup();
    await renderMain();

    await user.click(screen.getByRole('button', { name: 'Добавить видео' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('Ссылка на видео'), url);
    await user.click(within(dialog).getByRole('button', { name: 'Добавить' }));

    await waitFor(() => {
        expect(screen.queryByRole('dialog')).toBeNull();
    });
}

function setupVideos() {
    let videos = [...testVideos];

    server.use(
        http.get('http://localhost/api/videos/me', () => HttpResponse.json(videos)),
        http.post('http://localhost/api/videos', async ({ request }) => {
            const body = await request.json();
            const created = { id: 3, url: body.url, tags: [] };
            videos = [created, ...videos];
            return HttpResponse.json(created, { status: 201 });
        })
    );
}

describe('Russian video providers in add flow', () => {
    it('добавляет RUTUBE-видео', async () => {
        setupVideos();
        server.use(
            http.get('https://rutube.ru/api/oembed/*', () =>
                HttpResponse.json({
                    type: 'video',
                    title: 'RUTUBE видео',
                    provider_name: 'rutube',
                })
            )
        );

        seedSession();
        seedMetadata();
        await addUrl(`https://rutube.ru/video/${RUTUBE_ID}/`);

        expect(await screen.findByText('RUTUBE видео')).not.toBeNull();
        expect(document.querySelectorAll('.video-card')).toHaveLength(3);
    });

    it('добавляет VK Video с fallback-метаданными', async () => {
        setupVideos();

        seedSession();
        seedMetadata();
        await addUrl(`https://vk.com/video${VK_ID}`);

        expect(await screen.findByText('VK Video')).not.toBeNull();
        expect(document.querySelectorAll('.video-card')).toHaveLength(3);
    });
});
