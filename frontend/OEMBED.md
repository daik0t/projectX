# oEmbed providers

Поддержка oEmbed построена на официальном реестре
[oembed.com/providers.json](https://oembed.com/providers.json).
JSON поставляется npm-пакетом `oembed-providers`, поэтому реестр
не нужно обновлять вручную.

## Как выбирается провайдер

1. Для YouTube, Vimeo и TikTok используются встроенные правила:
   они нормализуют ссылку и канонический URL.
2. Для остальных ссылок лениво загружается реестр.
3. URL сопоставляется со всеми `schemes` провайдеров.
   Поддерживаются wildcard-схемы вида `https://soundcloud.com/*`.
4. Выбирается наиболее конкретное совпадение.
5. Из `endpoints[].url` собирается JSON-endpoint:

```text
https://soundcloud.com/oembed?url=<canonical>&format=json
```

Если в шаблоне есть `{format}`, он заменяется на `json`.

## Примеры

```text
https://soundcloud.com/artist/track  -> SoundCloud
https://open.spotify.com/track/...   -> Spotify
https://www.dailymotion.com/video/.. -> Dailymotion
https://twitter.com/user/status/...  -> Twitter
```

## Только видео

В реестре oEmbed нет поля `type`: тип контента сообщает сам
oEmbed-эндпоинт. Поэтому приложение принимает метаданные только
с `type: "video"`; ответы `rich`, `photo`, `link` и аудио
считаются неподдерживаемыми.

Для провайдера из реестра перед созданием видео выполняется
preflight-запрос. Если сервис вернул не-видео, карточка не
создаётся, а пользователь видит сообщение
«Можно добавлять только видео.». Для YouTube/Vimeo/TikTok
preflight не нужен — они заведомо видео.

## Примеры для проверки

Ссылки, которые можно вставить в форму «Добавить видео»:

| Сервис | URL | Ожидаемый провайдер |
|---|---|---|
| YouTube | `https://www.youtube.com/watch?v=dQw4w9WgXcQ` | YouTube |
| Vimeo | `https://vimeo.com/76979871` | Vimeo |
| Coub | `https://coub.com/view/kgq9gae` | Coub |

`Vimeo` и `Coub` проверены через их oEmbed-эндпоинты. Для Coub
используется HTTP-схема из реестра; при HTTPS-странице приложение
автоматически заменяет endpoint на HTTPS.

В России также популярны VK Video, Rutube и OK.ru, но их нет
в официальном реестре oEmbed, поэтому текущая реализация их
не распознаёт. Для них нужен отдельный provider-адаптер.

## Ограничения

- Некоторые провайдеры отдают только XML — они пропускаются.
- Некоторые endpoint'ы требуют API-ключ или не разрешают CORS.
  Для такого стенда можно задать `VITE_OEMBED_PROXY`.
- Провайдеры без `schemes` не могут быть сопоставлены по URL
  и требуют отдельного oEmbed discovery.

## Проверки

```bash
npm run test:integration
```

Тесты реестра находятся в
`frontend/test/integration/oembed-registry.test.js`.
