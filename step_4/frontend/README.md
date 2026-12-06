# Горный прокат — фронтенд (этап 4)

Одностраничное приложение (SPA) для ИС проката горнолыжного и сноубордического
инвентаря «Горный прокат». Уровень представления этапа 4.

## Стек

| Компонент | Версия |
|---|---|
| Node.js | 22.23.5 |
| npm | 10.9.1 |
| Angular CLI / core | 21.2.32 / 21.2.27 |
| PrimeNG / `@primeng/themes` | 21.1.10 / 21.0.4 |
| TypeScript | 5.9.3 |
| Тесты | Vitest 4.1.12 + jsdom 28.0.0 (`@angular/build:unit-test`) |

Приложение zoneless (без `zone.js`), standalone-компоненты, состояние на signals.

## Установка и запуск

```powershell
cd step_4/frontend

# воспроизводимая установка строго по package-lock.json
npm ci

# dev-сервер: http://localhost:4200 (порт 4200)
npm start
```

Требуется Node.js **22.23.5** и npm **10.9.1**. Другие версии Node не гарантируются.

## Runtime-конфигурация

Адрес API не зашит в бандл: приложение читает `assets/config.json`
(исходник — `public/assets/config.json`), поэтому смена адреса не требует пересборки.

```json
{
  "apiBaseUrl": "http://localhost:28190/api",
  "notificationPollMs": 45000
}
```

Локально бэкенд ожидается на `http://localhost:28190/api`.

## Сборка

```powershell
npm run build        # ng build -> dist/frontend
npm run build:prod   # production-сборка + enforced-проверка размера бандла
npm run size:report  # таблица initial/lazy JS; падает при initial > 600 kB или lazy > 250 kB
```

Артефакт сборки — `dist/frontend/` (`browser/index.html` и хэшированные бандлы).
Развёртывание и reverse-proxy описаны в `step_4/deploy/README.md`.

## Тесты и качество

```powershell
npm test           # ng test --watch=false (Vitest + jsdom)
npm run test:watch # локальная разработка
npm run test:coverage
npm run lint       # ESLint (angular-eslint)
npm run format     # Prettier
```

## Структура

- `src/app/core` — конфигурация, auth, HTTP-слой, state, i18n, сервисы;
- `src/app/models` — чистые TypeScript-типы и enum;
- `src/app/api` — типизированные доменные API-сервисы;
- `src/app/shared` — переиспользуемые UI-примитивы и pipes;
- `src/app/layout` — публичный и служебный shell;
- `src/app/features` — страницы и feature-хранилища.

Псевдонимы импортов: `@core/*`, `@models/*`, `@api/*`, `@shared/*`, `@features/*`, `@env/*`.