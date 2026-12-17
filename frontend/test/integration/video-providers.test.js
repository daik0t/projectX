import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { fetchVideoMetadata, parseVideoUrl } from '../../src/services/video-storage';
import { findProviderAdapter } from '../../src/providers';
import { server } from '../msw/server';

const RUTUBE_ID = '722cef65c5efdefd10d20ced8175dacb';
const VK_ID = '-22822305_456239017';

describe('built-in provider adapters', () => {
    it('нормализует YouTube', () => {
        expect(parseVideoUrl('https://youtu.be/aaaaaaaaaaa')).toEqual({
            platform: 'youtube',
            id: 'aaaaaaaaaaa',
            canonical: 'https://www.youtube.com/watch?v=aaaaaaaaaaa',
        });
        expect(parseVideoUrl('https://www.youtube.com/shorts/aaaaaaaaaaa').platform).toBe('youtube');
        expect(parseVideoUrl('https://www.youtube.com/embed/aaaaaaaaaaa').platform).toBe('youtube');
    });

    it('нормализует Vimeo и TikTok', () => {
        expect(parseVideoUrl('https://player.vimeo.com/video/76979871')).toEqual({
            platform: 'vimeo',
            id: '76979871',
            canonical: 'https://vimeo.com/76979871',
        });

        const tiktok = parseVideoUrl('https://www.tiktok.com/@user/video/123456789');
        expect(tiktok.platform).toBe('tiktok');
        expect(tiktok.canonical).toBe('https://www.tiktok.com/@user/video/123456789');
    });

    it('не распознаёт ссылки без видео-ID', () => {
        expect(parseVideoUrl('https://www.youtube.com/playlist?list=abc').platform).toBe('unknown');
        expect(parseVideoUrl('https://vimeo.com/channels/staffpicks').platform).toBe('unknown');
    });
});

describe('RUTUBE adapter', () => {    it('распознаёт обычное видео, shorts и private-ссылку', () => {
        expect(parseVideoUrl(`https://rutube.ru/video/${RUTUBE_ID}/`)).toEqual({
            platform: 'rutube',
            id: RUTUBE_ID,
            canonical: `https://rutube.ru/video/${RUTUBE_ID}/`,
        });

        expect(parseVideoUrl(`https://rutube.ru/shorts/${RUTUBE_ID}/`)).toEqual({
            platform: 'rutube',
            id: RUTUBE_ID,
            canonical: `https://rutube.ru/shorts/${RUTUBE_ID}/`,
        });

        const privateUrl = parseVideoUrl(`https://rutube.ru/video/private/${RUTUBE_ID}/?p=secret`);
        expect(privateUrl.platform).toBe('rutube');
        expect(privateUrl.canonical).toContain('?p=secret');
    });

    it('загружает метаданные через RUTUBE oEmbed', async () => {
        server.use(
            http.get('https://rutube.ru/api/oembed/*', () =>
                HttpResponse.json({
                    type: 'video',
                    version: '1.0',
                    title: 'RUTUBE видео',
                    provider_name: 'rutube',
                    thumbnail_url: 'https://example.com/rutube.jpg',
                })
            )
        );

        const result = await fetchVideoMetadata(`https://rutube.ru/video/${RUTUBE_ID}/`);

        expect(result.meta.title).toBe('RUTUBE видео');
        expect(result.meta.provider_name).toBe('rutube');
        expect(result.parsed.platform).toBe('rutube');
    });
});

describe('VK Video adapter', () => {
    it('распознаёт vk.com, vkvideo.ru и query-формат', () => {
        expect(parseVideoUrl(`https://vk.com/video${VK_ID}`)).toEqual({
            platform: 'vk',
            id: VK_ID,
            canonical: `https://vk.com/video${VK_ID}`,
        });

        expect(parseVideoUrl(`https://vk.com/video?z=video${VK_ID}`).platform).toBe('vk');
        expect(parseVideoUrl(`https://vkvideo.ru/video${VK_ID}`).platform).toBe('vk');
        expect(parseVideoUrl(`https://vk.com/clip${VK_ID}`).canonical)
            .toBe(`https://vk.com/clip${VK_ID}`);
    });

    it('возвращает fallback-метаданные без VK-прокси', async () => {
        const result = await fetchVideoMetadata(`https://vk.com/video${VK_ID}`);

        expect(result.meta).toMatchObject({
            type: 'video',
            provider_name: 'VK Video',
            title: 'VK Video',
            url: `https://vk.com/video${VK_ID}`,
        });
        expect(result.parsed.platform).toBe('vk');
    });

    it('не распознаёт чужие ссылки', () => {
        expect(findProviderAdapter('https://example.com/video/1')).toBeNull();
        expect(parseVideoUrl('https://example.com/video/1').platform).toBe('unknown');
    });
});
