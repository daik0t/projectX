# Frontend tests

## Integration tests

```bash
npm run test:integration
```

Vitest + jsdom + MSW. Покрывают страницы, формы, фильтры, действия с видео, настройки, роутер и обработку ошибок.

Текущий набор: **43 интеграционных теста в 13 файлах**.

## Cross-browser E2E

Текущий набор: **36 E2E-сценариев**, которые запускаются в трёх проектах — всего **108 проверок**.

## Cross-browser E2E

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

## Artifacts

При падении сохраняются:

- `test-results/` — trace, скриншоты, видео;
- отчёт можно открыть через `npx playwright show-trace <trace.zip>`.
