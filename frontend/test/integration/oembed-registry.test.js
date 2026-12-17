import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { findOEmbedProvider, getOEmbedRegistryRules } from '../../src/lib/oembed-registry';
import { fetchVideoMetadata } from '../../src/services/video-storage';
import { server } from '../msw/server';

describe('official oEmbed registry', () => {
    it('содержит зарегистрированные сервисы', async () => {
        const rules = await getOEmbedRegistryRules();

        expect(rules.length).toBeGreaterThan(300);
        expect(rules.some((rule) => rule.providerName === 'SoundCloud')).toBe(true);
        expect(rules.some((rule) => rule.providerName === 'Spotify')).toBe(true);
    });

    it('находит SoundCloud и строит JSON endpoint', async () => {
        const provider = await findOEmbedProvider('https://soundcloud.com/artist/track');

        expect(provider).not.toBeNull();
        expect(provider.providerName).toBe('SoundCloud');
        expect(provider.platform).toBe('soundcloud');
        expect(provider.endpoint).toBe(
            'https://soundcloud.com/oembed?url=https%3A%2F%2Fsoundcloud.com%2Fartist%2Ftrack&format=json'
        );
    });

    it('находит Spotify и Dailymotion', async () => {
        const spotify = await findOEmbedProvider('https://open.spotify.com/track/abc');
        const dailymotion = await findOEmbedProvider('https://www.dailymotion.com/video/x123');

        expect(spotify.providerName).toBe('Spotify');
        expect(spotify.endpoint).toContain('https://open.spotify.com/oembed?');
        expect(dailymotion.providerName).toBe('Dailymotion');
        expect(dailymotion.endpoint).toContain('https://www.dailymotion.com/services/oembed?');
    });

    it('находит Coub по HTTP-схеме реестра', async () => {
        const coub = await findOEmbedProvider('https://coub.com/view/kgq9gae');

        expect(coub.providerName).toBe('Coub');
        expect(coub.endpoint).toContain('http://coub.com/api/oembed.json?');
        expect(coub.endpoint).toContain('url=https%3A%2F%2Fcoub.com%2Fview%2Fkgq9gae');
    });

    it('возвращает null для незарегистрированного сервиса', async () => {
        expect(await findOEmbedProvider('https://unknown-provider.invalid/watch/1')).toBeNull();
    });

    it('загружает метаданные через новый видео-провайдер', async () => {
        server.use(
            http.get('http://coub.com/api/oembed.json*', () =>
                HttpResponse.json({
                    type: 'video',
                    title: 'Crocodile Tears',
                    author_name: 'Denis Kryukov',
                    provider_name: 'Coub',
                })
            )
        );

        const result = await fetchVideoMetadata('https://coub.com/view/kgq9gae');

        expect(result.meta.title).toBe('Crocodile Tears');
        expect(result.meta.provider_name).toBe('Coub');
        expect(result.parsed.canonical).toBe('https://coub.com/view/kgq9gae');
    });

    it('отклоняет не-видео ответы реестра', async () => {
        server.use(
            http.get('https://soundcloud.com/oembed*', () =>
                HttpResponse.json({
                    type: 'rich',
                    title: 'SoundCloud трек',
                    provider_name: 'SoundCloud',
                })
            )
        );

        const result = await fetchVideoMetadata('https://soundcloud.com/artist/track');

        expect(result.meta).toBeNull();
        expect(result.reason).toBe('not-video:rich');
    });

    it('оставляет встроенную поддержку YouTube', async () => {
        server.use(
            http.get('https://www.youtube.com/oembed*', () =>
                HttpResponse.json({
                    type: 'video',
                    title: 'YouTube видео',
                    provider_name: 'YouTube',
                })
            )
        );

        const result = await fetchVideoMetadata('https://youtu.be/aaaaaaaaaaa');

        expect(result.meta.title).toBe('YouTube видео');
        expect(result.parsed.platform).toBe('youtube');
    });
});
