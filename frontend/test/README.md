# Frontend tests

## Integration tests

```bash
npm run test:integration
```

Vitest + jsdom + MSW. Покрывают страницы, формы, фильтры, действия с видео, настройки, роутер и обработку ошибок.

Текущий набор: **63 интеграционных теста в 17 файлах**.

## Cross-browser E2E

Текущий набор: **38 E2E-сценариев**, которые запускаются в трёх проектах — всего **114 проверок**.

Установить браузеры:

```bash
npm run test:e2e:install
```

Запустить все три движка:

```bash
npm run test:e2e
```

Отдельно:

```bash
npm run test:e2e:chromium
npm run test:e2e:firefox
npm run test:e2e:webkit
```

Проверить список без запуска:

```bash
npx playwright test --list
```

Проекты Playwright:

- `chromium` — Chromium/Chrome;
- `firefox` — Firefox;
- `webkit` — WebKit/Safari-движок.

По умолчанию используется Chromium из Playwright. Если нужен установленный Chrome:

```powershell
$env:PLAYWRIGHT_CHANNEL="chrome"
npm run test:e2e:chromium
```

## Lighthouse performance

Текущий набор: **9 performance-тестов** — 5 Lighthouse-аудитов, 2 бюджета размера и 2 браузерных замера.

Собрать production-версию и прогнать все performance-тесты:

```bash
npm run test:performance
```

Команда:

1. запускает `vite build`;
2. поднимает `vite preview` на `127.0.0.1:4173`;
3. запускает Chromium с persistent-контекстом;
4. авторизует пользователя и подменяет API;
5. выполняет Lighthouse-аудиты и браузерные замеры;
6. сохраняет Lighthouse-отчёты.

Набор:

| Проверка | Порог |
|---|---|
| Lighthouse desktop `/` | Performance ≥ 85 |
| Lighthouse desktop `/settings` | Performance ≥ 80 |
| Lighthouse desktop `/login` | Performance ≥ 85 |
| Lighthouse mobile `/` | Performance ≥ 70 |
| Lighthouse mobile `/login` | Performance ≥ 75 |
| JS gzip | < 120 KiB |
| CSS gzip | < 30 KiB |
| HTML gzip | < 5 KiB |
| DCL | < 3000 ms |
| Load | < 5000 ms |
| Применение фильтра | < 2000 ms |

Desktop-аудиты дополнительно проверяют:

- FCP < 2500 ms;
- LCP < 4000 ms;
- TBT < 300 ms;
- CLS < 0.1;
- Speed Index < 4000 ms.

Mobile-аудиты:

- FCP < 4000 ms;
- LCP < 5000 ms;
- TBT < 600 ms;
- CLS < 0.1;
- Speed Index < 6000 ms.

Lighthouse работает только в Chromium — это ограничение самого Lighthouse.

## Artifacts

- `lighthouse-report/` — HTML и JSON-отчёты Lighthouse;
- `test-results/` — trace, скриншоты и видео упавших тестов.

Trace можно открыть через:

```bash
npx playwright show-trace <trace.zip>
```
