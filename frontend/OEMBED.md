# oEmbed providers

## Официальный реестр

Для общих сервисов используется официальный реестр
[oembed.com/providers.json](https://oembed.com/providers.json).
JSON поставляется npm-пакетом `oembed-providers` и загружается
лениво отдельным чанком.

Приложение принимает только видео: ответ oEmbed должен иметь
`type: "video"`. Аудио, фото и rich-ответы отклоняются.

## Адаптеры провайдеров

Все встроенные провайдеры вынесены в `src/providers`:

- `youtube.js`
- `vimeo.js`
- `tiktok.js`
- `rutube.js`
- `vk.js`
- `proxy.js` — общий oEmbed-прокси
- `index.js` — реестр адаптеров

`video-storage.js` больше не содержит platform-specific разбора:
он получает адаптер через `getProviderAdapter(platform)`.

Адаптеры RUTUBE и VK Video описаны ниже.

### RUTUBE

Поддерживаются ссылки:

```text
https://rutube.ru/video/<32-hex-id>/
https://rutube.ru/shorts/<32-hex-id>/
https://rutube.ru/play/embed/<32-hex-id>
https://rutube.ru/video/private/<32-hex-id>/?p=<key>
```

Metadata берётся из:

```text
https://rutube.ru/api/oembed/?url=<canonical>&format=json
```

Пример:

```text
https://rutube.ru/video/722cef65c5efdefd10d20ced8175dacb/
```

### VK Video

Поддерживаются ссылки:

```text
https://vk.com/video-123456_789
https://vk.com/video?z=video-123456_789
https://vk.com/clip-123456_789
https://vkvideo.ru/video-123456_789
https://vk.com/video_ext.php?oid=-123456&id=789
```

У VK нет публичного oEmbed. Без прокси создаётся карточка с
провайдером `VK Video` и заголовком `VK Video`, но без реального
названия и обложки.

Для настоящих метаданных можно указать прокси, который возвращает
oEmbed JSON:

```env
VITE_VK_OEMBED_PROXY=https://your-proxy.example/vk-oembed
```

Прокси получает параметр `url`:

```text
GET /vk-oembed?url=https://vk.com/video-123456_789
```

Ответ должен содержать:

```json
{
  "type": "video",
  "title": "Название видео",
  "thumbnail_url": "https://...",
  "provider_name": "VK Video"
}
```

## CORS

Для RUTUBE и других внешних oEmbed-сервисов можно использовать
общий прокси:

```env
VITE_OEMBED_PROXY=https://your-proxy.example/oembed
```

Прокси получает параметр `url` с канонической ссылкой.

## Проверки

```bash
npm run test:integration
```

Тесты:

- `test/integration/video-providers.test.js`;
- `test/integration/main-video-providers.test.js`;
- `test/integration/oembed-registry.test.js`.
