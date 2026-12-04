import { screen, waitFor, within } from '@testing-library/dom';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderMain } from '../../src/pages/mainPage';
import { seedMetadata, seedSession } from '../helpers';
import { server, testVideos } from '../msw/server';

describe('oEmbed providers in add flow', () => {
    it('добавляет видео через Coub из официального реестра', async () => {
        let videos = [...testVideos];

        server.use(
            http.get('http://localhost/api/videos/me', () => HttpResponse.json(videos)),
            http.post('http://localhost/api/videos', async ({ request }) => {
                const body = await request.json();
                const created = { id: 3, url: body.url, tags: [] };
                videos = [created, ...videos];
                return HttpResponse.json(created, { status: 201 });
            }),
            http.get('http://coub.com/api/oembed.json*', () =>
                HttpResponse.json({
                    type: 'video',
                    title: 'Crocodile Tears',
                    author_name: 'Denis Kryukov',
                    provider_name: 'Coub',
                })
            )
        );

        seedSession();
        seedMetadata();

        const user = userEvent.setup();
        await renderMain();

        await user.click(screen.getByRole('button', { name: 'Добавить видео' }));
        const dialog = await screen.findByRole('dialog');
        await user.type(
            within(dialog).getByLabelText('Ссылка на видео'),
            'https://coub.com/view/kgq9gae'
        );
        await user.click(within(dialog).getByRole('button', { name: 'Добавить' }));

        await waitFor(() => {
            expect(screen.queryByRole('dialog')).toBeNull();
        });
        expect(await screen.findByText('Crocodile Tears')).not.toBeNull();
        expect(document.querySelectorAll('.video-card')).toHaveLength(3);
    });

    it('не добавляет аудио-сервис из реестра', async () => {
        let createCalled = false;

        server.use(
            http.get('http://localhost/api/videos/me', () => HttpResponse.json(testVideos)),
            http.post('http://localhost/api/videos', () => {
                createCalled = true;
                return HttpResponse.json({ id: 3, url: 'https://soundcloud.com/artist/track', tags: [] }, { status: 201 });
            }),
            http.get('https://soundcloud.com/oembed*', () =>
                HttpResponse.json({
                    type: 'rich',
                    title: 'SoundCloud трек',
                    provider_name: 'SoundCloud',
                })
            )
        );

        seedSession();
        seedMetadata();

        const user = userEvent.setup();
        await renderMain();

        await user.click(screen.getByRole('button', { name: 'Добавить видео' }));
        const dialog = await screen.findByRole('dialog');
        await user.type(
            within(dialog).getByLabelText('Ссылка на видео'),
            'https://soundcloud.com/artist/track'
        );
        await user.click(within(dialog).getByRole('button', { name: 'Добавить' }));

        expect(await screen.findByText('Можно добавлять только видео.')).not.toBeNull();
        expect(screen.getByRole('dialog')).not.toBeNull();
        expect(createCalled).toBe(false);
        expect(document.querySelectorAll('.video-card')).toHaveLength(2);
    });
});
