# HttpOnly-аутентификация

JWT не хранится в `localStorage` и не доступен JavaScript.
Spring API сам устанавливает httpOnly cookie.

## Как это работает

1. SPA вызывает `POST /api/auth/session/login`.
2. Backend проверяет credentials и устанавливает cookie:

```text
access_token
  HttpOnly
  SameSite=Lax
  Path=/
  Max-Age=86400
```

3. В ответе frontend получает только:

```json
{
  "user": { "...": "..." },
  "expiresIn": 86400
}
```

4. Все последующие запросы идут с `credentials: "include"`.
5. `JWTAuthenticationFilter` читает JWT из cookie.
6. `POST /api/auth/session/logout` удаляет cookie.

Старый `POST /api/auth/login` с `accessToken` оставлен для API-клиентов,
но SPA его больше не использует.

## Настройки

В `projectx/.env`:

```env
AUTH_COOKIE_SECURE=false
```

Для production:

```env
AUTH_COOKIE_SECURE=true
```

Cookie должна быть `Secure` при HTTPS. Для frontend и backend на разных
сайтах потребуется `SameSite=None`, HTTPS и корректная CORS-конфигурация.

## OAuth

После успешного OAuth backend устанавливает cookie и редиректит на `/`.
Frontend при старте вызывает `/api/users/me` и восстанавливает
несекретные данные пользователя по cookie.

## Что осталось в localStorage

Только:

- `user` — несекретные данные;
- `tokenExpiresAt` — время истечения сессии.

Сам JWT там отсутствует.

## Проверка

```bash
cd frontend
npm run test:integration
```

Backend:

```text
SessionAuthControllerTest
```

## Важно

Cookie-аутентификация включает CSRF-риски. Сейчас используется
`SameSite=Lax`; для production стоит добавить CSRF-token.
