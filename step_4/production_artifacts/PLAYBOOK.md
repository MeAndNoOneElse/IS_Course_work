# PLAYBOOK — этап 4: Angular-фронтенд «Горный прокат»

Документ является контрактным планом реализации (`architect` → `engineer` / `test-designer`).
Источники истины: `step_4/production_artifacts/Requirements.md`, `UI_GUIDELINES.md`, `STATUS.md`,
`step_3/docs/openapi.yaml`, `step_3/docs/API_CONTRACT.md`, `step_3/docs/ARCHITECTURE.md`, `step_3/docs/DEMO.md`.
При конфликте приоритет: **openapi.yaml → API_CONTRACT.md → step_3 Requirements → step_4 Requirements/UI_GUIDELINES**.
Любое расхождение с `openapi.yaml` фиксируется как gap/assumption, endpoint не изобретается.

---

## 0. Метаданные и проверенное окружение

### 0.1. Паспорт

| Параметр | Значение |
|---|---|
| Продукт | SPA «Горный прокат» (ИС проката горнолыжного/сноубордического инвентаря) |
| Этап | 4 — уровень представления |
| Корень фронтенда | `step_4/frontend` |
| Деплой | `step_4/deploy` |
| Стек | Angular **21.2.32 CLI / 21.2.27 core**, PrimeNG **21.1.10**, `@primeng/themes` **21.0.4**, TypeScript **5.9.3**, Node **22.23.5**, npm **10.9.1**, Chart.js **4.6.2**, PrimeNG Icons **8.1.0** |
| UI | полностью русский, бело-синяя гамма, окна `0px`, кнопки `4px`, поля `2px`, без эмодзи |
| Состояние | signals + сервисы, **без NgRx**, standalone-компоненты, функциональные guards/interceptors |
| API | только `step_3/docs/openapi.yaml`, база `http://localhost:28190/api` (runtime-конфиг) |
| Тесты | Vitest + jsdom через `@angular/build:unit-test`, без реального бэкенда |
| Статус документа | READY для `engineer`/`test-designer` |

### 0.2. Выполненные проверки (факты, а не предположения)

Проверки выполнялись в `C:\Users\PC\AppData\Local\Temp` (вне репозитория); в проект ничего не устанавливалось.

| Проверка | Команда | Результат |
|---|---|---|
| Версии | `node -v`, `npm -v`, `npx --yes @angular/cli@21.2.32 version` | Node `v22.23.5`, npm `10.9.1`, CLI `21.2.32`, npm `10.9.1`, win32 x64 |
| Флаги `ng new` | `npx --yes @angular/cli@21.2.32 new --help` | есть `--routing`, `--style` (`scss`), `--standalone` (default `true`), `--strict` (default `true`), `--ssr` (boolean), `--skip-git`, `--package-manager` (`npm`), `--zoneless` (boolean), `--test-runner` (`karma`/`vitest`, default **`vitest`**) |
| Генерация workspace | `ng new gp-probe --routing --style=scss --ssr=false --skip-git --package-manager=npm --skip-install --defaults --interactive=false` | создан `angular.json` с `@angular/build:application`, `test` → `@angular/build:unit-test`; `package.json` → `"test": "ng test"`; devDeps `@angular/build`, `vitest`, `jsdom`; `tsconfig.spec.json` → `"types": ["vitest/globals"]` |
| Zoneless по умолчанию | осмотр сгенерированных `src/main.ts`, `src/app/app.config.ts`, `angular.json` | `zone.js` не подключён, `provideZoneChangeDetection` отсутствует, `polyfills` не заданы → Angular 21 генерирует **zoneless**-приложение; флаг `--zoneless` существует, передаём его явно |
| Запуск тестов | `npm install --legacy-peer-deps`; `npx ng test --watch=false` | сборка 2.5 с; **1 test file passed, 2 tests passed**; runner **Vitest 4.1.12**; `--watch=false` поддерживается |
| `ng test` опции | `npx ng test --help` | `--watch`, `--coverage`, `--coverage-include`, `--coverage-thresholds` (через schema), `--browsers`, `--runner` (default `vitest`), `--setup-files`, `--providers-file` |
| PrimeNG peer deps | распаковка `primeng@21.1.10.tgz` | peer: `@angular/cdk ^21.0.0`, `@angular/common ^21.0.0`, `@angular/core ^21.0.7`, `@angular/forms`, `@angular/router`, `@angular/platform-browser`, `rxjs`; **`@angular/animations` в peer нет**, импортов `@angular/animations` в `fesm2022` нет |
| PrimeNG theming | распаковка `primeng@21.1.10` и `@primeng/themes@21.0.4` | `providePrimeNG` экспортируется из **`primeng/config`**; `definePreset` экспортируется из **`@primeng/themes`**; `Aura` — default из **`@primeng/themes/aura`**; `primeng-chart` импортирует `chart.js/auto` |
| Версии пакетов | `npm view` | `primeicons@8.1.0`; `chart.js` latest `4.6.3`, но по фиксированному стеку используем **`4.6.2`**; `@angular/cdk` latest 21 — `21.2.14` |
| Chrome | `Test-Path "C:\Program Files\Google\Chrome\Application\chrome.exe"` | `True` (Chrome 158); для Vitest/jsdom **не требуется**, `CHROME_BIN` не нужен |
| Бэкенд-jar | `step_3/build/libs/is-0.0.1-SNAPSHOT.jar` | существует, 82 716 337 байт |
| Docker | `docker --version` | Docker 29.9.1 |
| Локальный baseline | данные пользователя (см. §0.4) | PostgreSQL 16 `gp-pg-dev` на **5433**, БД `is_course`, бэкенд PID 22376 на `:28190`, health 200 |

### 0.3. Принятые технические решения

| Решение | Значение | Обоснование |
|---|---|---|
| Change detection | **zoneless** (без `zone.js`) | Angular 21 `ng new` по умолчанию zoneless; PrimeNG 21 не требует `@angular/animations`; компоненты PrimeNG 21 построены на signals/standalone. Явно передаём `--zoneless`, чтобы поведение не зависело от версии CLI |
| Тестовый runner | **Vitest + jsdom** через `@angular/build:unit-test` | Дефолт Angular 21.2.32; не требует Karma/Chrome/`CHROME_BIN`; `ng test --watch=false` проверен |
| PrimeNG preset | `definePreset(Aura, {...})`, `providePrimeNG({ theme: { preset, options } })` | Проверенные импорты: `definePreset` из `@primeng/themes`, `Aura` из `@primeng/themes/aura`, `providePrimeNG` из `primeng/config` |
| Анимации | **не устанавливаем** `@angular/animations`; не вызываем `provideAnimationsAsync`/`provideNoopAnimations` | В peer deps PrimeNG 21 анимаций нет, импортов нет; PrimeNG использует `@primeuix/motion` |
| Графики | `ChartModule` из `primeng/chart`, `chart.js@4.6.2` | `primeng-chart` сам импортирует `chart.js/auto`, ручная регистрация не нужна |
| Иконки | `primeicons@8.1.0`, CSS подключается в `angular.json` | Требование UI_GUIDELINES: только PrimeIcons 16/20 px |
| Сборщик | `@angular/build:application` (не `@angular-devkit/build-angular`) | Стандарт Angular 21; `@angular/build@21.2.32` соответствует CLI |
| Runtime-конфиг | `public/assets/config.json` → URL `/assets/config.json` | Angular 21 отдаёт `public/**` в корень; пересборка при смене API не нужна |
| Локальная БД | PostgreSQL 16, контейнер `gp-pg-dev`, порт **5433** | Порт 5432 занят SSH-туннелем на helios; 5433 — локальный Docker |
| Схема локально | `public` | `00_setup.sql` без `DB_SCHEMA` использует `search_path`; локально задаём `DB_SCHEMA=public` |

### 0.4. Проверенный локальный baseline (не перезапускать без необходимости)

| Компонент | Фактическое состояние |
|---|---|
| PostgreSQL | Docker-контейнер `gp-pg-dev`, host port **5433** → container 5432; БД `is_course`, пользователь `postgres`, пароль `gp_local_pass`, схема `public` |
| Seed | выполнен `step_3/db/00_setup.sql` (read-only mount репозитория); counts: client **3**, inventory **5**, employee **3**, booking **2** |
| Бэкенд | запущен, PID **22376**, `http://localhost:28190/api`, health **200**, version `0.0.1-SNAPSHOT` |
| Env бэкенда | `DB_URL=jdbc:postgresql://localhost:5433/is_course`, `DB_USER=postgres`, `DB_PASSWORD=gp_local_pass`, `DB_SCHEMA=public`, `JWT_SECRET=local-dev-secret-please-change-32chars`, `CORS_ALLOWED_ORIGINS=http://localhost:4200`, `PORT=28190` |
| CORS | preflight с `http://localhost:4200` проверен; `GET /api/inventory` без токена → `401`; demo login работает |
| Runtime frontend | `public/assets/config.json` → `http://localhost:28190/api` |
| Порты | 4200 (dev frontend), 28190 (backend), 5433 (local Postgres); 5432 — **не занимать** (SSH-туннель helios) |

### 0.5. Отклонения от промпта и источников (зафиксировать в `STATUS.md`)

| ID | Отклонение/уточнение | Причина |
|---|---|---|
| PB-D01 | Локальный PostgreSQL — порт **5433**, не 5432 | 5432 занят SSH-туннелем helios; все локальные команды/доки используют 5433 |
| PB-D02 | Тестовый runner — **Vitest/jsdom**, не Karma/Jasmine | Проверенный дефолт Angular 21.2.32; Karma не устанавливаем |
| PB-D03 | Приложение **zoneless** | Дефолт Angular 21; PrimeNG 21 совместим, `@angular/animations` не требуется |
| PB-D04 | `@angular/cdk@21.2.14` устанавливается явно | Обязательный peer PrimeNG 21 |
| PB-D05 | `primeicons@8.1.0`, `chart.js@4.6.2` (при latest 4.6.3) | Фиксированный стек/воспроизводимость |
| PB-D06 | `definePreset` импортируется из `@primeng/themes` | Проверено по exports пакета 21.0.4 (README темы этого не документирует) |
| PB-D07 | В `Requirements.md` перечислено **84** FR-UI: 72 предметных + 12 `FR-UI-UISYS-*` (в `STATUS.md` указано «72 FR-UI») | Все 84 включены в трассировку §13; расхождение счётчика не влияет на объём |
| PB-D08 | Локальная схема — `public`; prod-схема задаётся `DB_SCHEMA` | Локальный Docker; helios-схема не хардкодится |
| PB-D09 | Бэкенд уже запущен (PID 22376); перезапуск не требуется | Пользователь подтвердил рабочее окружение |
| PB-D10 | Lazy-бюджет 250 kB проверяется **enforced**-скриптом `report-bundle-size.mjs` | `build:prod` падает при initial >750 kB или lazy >250 kB; «report only» больше не действует |
| PB-D11 | **UI-DEVIATION / accepted:** NFR-UI-04 initial 600 kB недостижим с обязательным PrimeNG shell-стеком. Замерено **694,99 kB**, реалистичный floor ~650–670 kB; пользователь утвердил **700 kB warning / 750 kB error** | accepted; избегаем рефакторинга/удаления PrimeNG; `initial` + `report-bundle-size.mjs` — фактический gate |

---

## 1. Архитектура и поток данных

### 1.1. Слои и правила зависимостей

```text
src/app/
├── models/      чистые TypeScript-типы/enum; не зависят ни от чего, кроме TS
├── api/         domain API-сервисы; зависят от models + core/http/ApiClient
├── core/        config, auth, http, state, i18n, errors, services; зависит от models/api
├── shared/      standalone UI-примитивы, pipes, layout-независимые компоненты; зависит от core/models/api
├── layout/      PublicShell, StaffShell, NotificationBell; зависит от shared/core
└── features/    страницы/диалоги/feature-хранилища; зависит от api/core/shared/layout
```

Жёсткие правила:

1. **Компоненты никогда не инжектят `HttpClient`.** Только `ApiClient` (внутри `core/http`) инжектит `HttpClient`. Компоненты/страницы используют domain API-сервисы и feature-хранилища.
2. `models/` не импортирует Angular (кроме типов, если необходимо) и не содержит логики.
3. `api/` не содержит UI-логики, навигации и тостов; только типизированные HTTP-вызовы.
4. `core/` не импортирует `features/` и `layout/`.
5. `shared/` не импортирует `features/` и `layout/`; может зависеть от `core`, `models` и **domain API-сервисов** (например, `BookingDialog` → `BookingApi`), но не от feature-хранилищ.
6. `features/` не импортирует другие `features/`; общие элементы — только через `shared/`/`core/`/`api/`.
7. Никаких barrel-файлов, реэкспортирующих PrimeNG-модули: каждый компонент импортирует нужные PrimeNG-модули напрямую (контроль initial bundle).
8. Никаких NgModule-архитектур; только standalone + `loadComponent`.
9. Никакого NgRx; состояние — signals в сервисах/feature-хранилищах.
10. Все переходы — `Router`; `window.location.reload()`/`href` внутри SPA запрещены.

### 1.2. Почему одно SPA с двумя layout

Один backend, один JWT, одна сессия и один дизайн-система. Две отдельные SPA дублировали бы auth/refresh, HTTP-слой, DTO, PrimeNG-пресет и тесты. Поэтому:

- `PublicShell` — гость + `CLIENT` (публичный каталог, поиск, «Мои брони/аренды», профиль).
- `StaffShell` — `EMPLOYEE`/`MANAGER` (сайдбар, точка, уведомления, служебные разделы).
- Роль определяется **только** `user.role` из `TokenResponse`/`/auth/me`; `position` — только подпись.
- Меню/кнопки скрываются по роли, но это defense-in-depth; окончательное решение — backend (`403`).

### 1.3. Состояние, ошибки, загрузка

- Каждый список: `items`, `total`, `loading`, `error`, `query` (signals). Каждая карточка: `item`, `loading`, `error`.
- `loading` — skeleton/спиннер **внутри панели**, не глобальный оверлей; глобальный оверлей — только первичный restore сессии.
- `error` — `ApiProblem | null`; UI показывает «понятное действие → detail → код мелким текстом».
- Пустое состояние — отдельное от ошибки; CTA по контексту.
- Ошибка одного блока лендинга/дашборда не блокирует остальные.
- После мутации — локальный refetch (страница/карточка/список), тост, без reload.
- Фильтры/пагинация/сортировка — в query params; смена фильтра сбрасывает `page=0`.
- `null`/`undefined` в DTO → «—»; действия, требующие значения, скрыты/disabled с пояснением.
- Никаких `window.confirm/alert/prompt`; только `p-confirmDialog`.

### 1.4. Жизненный цикл запроса/данных

```text
bootstrap
  → RuntimeConfigService.load() (assets/config.json, fallback environment)
  → SessionService.restore() (refresh → me, single-flight)
  → Router (guards ждут restore)
      → PageComponent
          → FeatureStore.load(query)
              → DomainApi.method()
                  → ApiClient (baseUrl + HttpParams)
                      → authInterceptor (Bearer, 401 refresh queue)
                      → errorInterceptor (problem+json → ApiProblem)
              → signals: loading/items/total/error
          → template: skeleton | empty | error | data
```

401-поток:

```text
401 TOKEN_EXPIRED
  → RefreshCoordinator.refresh() [single-flight]
      → success: обновить пару, повторить исходный запрос один раз
      → failure: SessionService.clear(), NotificationPollingService.stop(),
                 Router /login?returnUrl=<текущий>, тост «Сессия истекла»
```

Cross-tab policy (зафиксировано):

- `refreshToken` — единственный persisted-ключ `gp.refreshToken` в `localStorage`.
- `accessToken` — только память; другие вкладки его не видят.
- При удалении `gp.refreshToken` в другой вкладке `TokenStorage` очищает access в памяти; следующая навигация/guard отправит на `/login`.
- Автоматического «общего» refresh между вкладками нет; гонка вкладок разрешается тем, что backend ротирует refresh и последняя успешная запись побеждает; вкладка с устаревшим refresh получит `401` и очистит сессию.
- Секреты не логируются; тела запросов с паролями не логируются.

---

## 2. Структура workspace (точные пути)

Все пути ниже — от `step_4/frontend/`, если не указано иное.

### 2.1. Корень и конфигурация

```text
step_4/frontend/
├── angular.json
├── package.json
├── package-lock.json
├── tsconfig.json
├── tsconfig.app.json
├── tsconfig.spec.json
├── eslint.config.js
├── .prettierrc
├── .editorconfig
├── .gitignore
├── README.md
├── scripts/
│   └── report-bundle-size.mjs
├── public/
│   ├── favicon.svg
│   └── assets/
│       └── config.json
└── src/
    ├── index.html
    ├── main.ts
    ├── styles.scss
    ├── styles/
    │   ├── _layers.scss
    │   ├── _tokens.scss
    │   ├── _base.scss
    │   ├── _typography.scss
    │   ├── _layout.scss
    │   └── _prime-overrides.scss
    ├── environments/
    │   ├── environment.ts
    │   └── environment.production.ts
    └── app/
        ├── app.ts
        ├── app.html
        ├── app.scss
        ├── app.config.ts
        ├── app.routes.ts
        ├── app.title-strategy.ts
        ├── core/
        │   ├── config/
        │   │   ├── runtime-config.model.ts
        │   │   ├── runtime-config.service.ts
        │   │   └── api-base-url.token.ts
        │   ├── auth/
        │   │   ├── token-storage.service.ts
        │   │   ├── session.service.ts
        │   │   ├── auth.service.ts
        │   │   ├── refresh-coordinator.service.ts
        │   │   ├── return-url.ts
        │   │   ├── auth.guard.ts
        │   │   ├── role.guard.ts
        │   │   └── guest.guard.ts
        │   ├── http/
        │   │   ├── api-client.ts
        │   │   ├── problem-parser.ts
        │   │   ├── auth.interceptor.ts
        │   │   ├── error.interceptor.ts
        │   │   └── download.service.ts
        │   ├── errors/
        │   │   └── error-mapper.ts
        │   ├── services/
        │   │   ├── dictionary.service.ts
        │   │   ├── data-invalidation.service.ts
        │   │   ├── notification-polling.service.ts
        │   │   ├── toast.service.ts
        │   │   ├── confirm.service.ts
        │   │   ├── format.service.ts
        │   │   └── page-title.service.ts
        │   ├── state/
        │   │   └── list-state.ts
        │   ├── util/
        │   │   ├── query.util.ts
        │   │   ├── date.util.ts
        │   │   └── text.util.ts
        │   └── i18n/
        │       ├── ru.ts
        │       ├── enum-labels.ts
        │       └── prime-ru.ts
        ├── models/
        │   ├── api.model.ts
        │   ├── enums.ts
        │   ├── query.model.ts
        │   ├── auth.model.ts
        │   ├── catalog.model.ts
        │   ├── employee.model.ts
        │   ├── inventory.model.ts
        │   ├── booking.model.ts
        │   ├── rent.model.ts
        │   ├── repair.model.ts
        │   ├── transfer.model.ts
        │   ├── notification.model.ts
        │   └── analytics.model.ts
        ├── api/
        │   ├── auth.api.ts
        │   ├── catalog.api.ts
        │   ├── employee.api.ts
        │   ├── inventory.api.ts
        │   ├── booking.api.ts
        │   ├── rent.api.ts
        │   ├── repair.api.ts
        │   ├── transfer.api.ts
        │   ├── notification.api.ts
        │   └── analytics.api.ts
        ├── shared/
        │   ├── theme/
        │   │   └── gp-preset.ts
        │   ├── pipes/
        │   │   ├── money.pipe.ts
        │   │   ├── ru-date.pipe.ts
        │   │   ├── duration.pipe.ts
        │   │   └── enum-label.pipe.ts
        │   ├── ui/
        │   │   ├── page-header/
        │   │   │   ├── page-header.ts
        │   │   │   ├── page-header.html
        │   │   │   └── page-header.scss
        │   │   ├── status-badge/
        │   │   │   ├── status-badge.ts
        │   │   │   ├── status-badge.html
        │   │   │   └── status-badge.scss
        │   │   ├── empty-state/
        │   │   │   ├── empty-state.ts
        │   │   │   ├── empty-state.html
        │   │   │   └── empty-state.scss
        │   │   ├── error-panel/
        │   │   │   ├── error-panel.ts
        │   │   │   ├── error-panel.html
        │   │   │   └── error-panel.scss
        │   │   ├── loading-skeleton/
        │   │   │   ├── loading-skeleton.ts
        │   │   │   ├── loading-skeleton.html
        │   │   │   └── loading-skeleton.scss
        │   │   ├── brand-logo/
        │   │   │   ├── brand-logo.ts
        │   │   │   ├── brand-logo.html
        │   │   │   └── brand-logo.scss
        │   │   ├── search-input/
        │   │   │   ├── search-input.ts
        │   │   │   ├── search-input.html
        │   │   │   └── search-input.scss
        │   │   ├── data-table/
        │   │   │   ├── data-table.ts
        │   │   │   ├── data-table.html
        │   │   │   └── data-table.scss
        │   │   ├── chart-card/
        │   │   │   ├── chart-card.ts
        │   │   │   ├── chart-card.html
        │   │   │   └── chart-card.scss
        │   │   ├── booking-dialog/
        │   │   │   ├── booking-dialog.ts
        │   │   │   ├── booking-dialog.html
        │   │   │   └── booking-dialog.scss
        │   │   └── dialog-shell/
        │   │       ├── dialog-shell.ts
        │   │       ├── dialog-shell.html
        │   │       └── dialog-shell.scss
        │   └── pages/
        │       ├── forbidden-page/
        │       │   ├── forbidden-page.ts
        │       │   ├── forbidden-page.html
        │       │   └── forbidden-page.scss
        │       └── not-found-page/
        │           ├── not-found-page.ts
        │           ├── not-found-page.html
        │           └── not-found-page.scss
        ├── layout/
        │   ├── public-shell/
        │   │   ├── public-shell.ts
        │   │   ├── public-shell.html
        │   │   └── public-shell.scss
        │   └── staff-shell/
        │       ├── staff-shell.ts
        │       ├── staff-shell.html
        │       ├── staff-shell.scss
        │       └── notification-bell/
        │           ├── notification-bell.ts
        │           ├── notification-bell.html
        │           └── notification-bell.scss
        └── features/
            ├── shell/
            │   ├── home-placeholder/
            │   │   ├── home-placeholder.ts
            │   │   ├── home-placeholder.html
            │   │   └── home-placeholder.scss
            │   └── overview-placeholder/
            │       ├── overview-placeholder.ts
            │       ├── overview-placeholder.html
            │       └── overview-placeholder.scss
            ├── auth/
            │   ├── login-page/
            │   │   ├── login-page.ts
            │   │   ├── login-page.html
            │   │   └── login-page.scss
            │   ├── register-page/
            │   │   ├── register-page.ts
            │   │   ├── register-page.html
            │   │   └── register-page.scss
            │   └── profile/
            │       ├── profile-page.ts
            │       ├── profile-page.html
            │       └── profile-page.scss
            ├── public/
            │   ├── landing/
            │   │   ├── landing-page.ts
            │   │   ├── landing-page.html
            │   │   └── landing-page.scss
            │   ├── spots/
            │   │   ├── spot-list-page.ts
            │   │   ├── spot-list-page.html
            │   │   ├── spot-list-page.scss
            │   │   ├── spot-detail-page.ts
            │   │   ├── spot-detail-page.html
            │   │   └── spot-detail-page.scss
            │   ├── types/
            │   │   ├── type-list-page.ts
            │   │   ├── type-list-page.html
            │   │   └── type-list-page.scss
            │   ├── catalog.store.ts
            │   └── search/
            │       ├── search-page.ts
            │       ├── search-page.html
            │       ├── search-page.scss
            │       ├── search.store.ts
            │       ├── search-form/
            │       │   ├── search-form.ts
            │       │   ├── search-form.html
            │       │   └── search-form.scss
            │       └── search-results/
            │           ├── search-results.ts
            │           ├── search-results.html
            │           └── search-results.scss
            ├── client/
            │   ├── bookings/
            │   │   ├── my-bookings-page.ts
            │   │   ├── my-bookings-page.html
            │   │   ├── my-bookings-page.scss
            │   │   ├── my-booking-detail-page.ts
            │   │   ├── my-booking-detail-page.html
            │   │   ├── my-booking-detail-page.scss
            │   │   └── bookings.store.ts
            │   └── rents/
            │       ├── my-rents-page.ts
            │       ├── my-rents-page.html
            │       ├── my-rents-page.scss
            │       ├── my-rent-detail-page.ts
            │       ├── my-rent-detail-page.html
            │       ├── my-rent-detail-page.scss
            │       └── rents.store.ts
            └── staff/
                ├── overview/
                │   ├── overview-page.ts
                │   ├── overview-page.html
                │   ├── overview-page.scss
                │   └── overview.store.ts
                ├── bookings/
                │   ├── staff-bookings-page.ts
                │   ├── staff-bookings-page.html
                │   ├── staff-bookings-page.scss
                │   ├── staff-booking-detail-page.ts
                │   ├── staff-booking-detail-page.html
                │   ├── staff-booking-detail-page.scss
                │   ├── staff-bookings.store.ts
                │   └── issue-rent-dialog/
                │       ├── issue-rent-dialog.ts
                │       ├── issue-rent-dialog.html
                │       └── issue-rent-dialog.scss
                ├── rents/
                │   ├── staff-rents-page.ts
                │   ├── staff-rents-page.html
                │   ├── staff-rents-page.scss
                │   ├── staff-rent-detail-page.ts
                │   ├── staff-rent-detail-page.html
                │   ├── staff-rent-detail-page.scss
                │   ├── staff-rents.store.ts
                │   └── return-dialog/
                │       ├── return-dialog.ts
                │       ├── return-dialog.html
                │       └── return-dialog.scss
                ├── inventory/
                │   ├── inventory-list-page.ts
                │   ├── inventory-list-page.html
                │   ├── inventory-list-page.scss
                │   ├── inventory-detail-page.ts
                │   ├── inventory-detail-page.html
                │   ├── inventory-detail-page.scss
                │   ├── inventory-attention-page.ts
                │   ├── inventory-attention-page.html
                │   ├── inventory-attention-page.scss
                │   ├── inventory.store.ts
                │   ├── inventory-detail.store.ts
                │   ├── attention.store.ts
                │   ├── recommendation-card/
                │   │   ├── recommendation-card.ts
                │   │   ├── recommendation-card.html
                │   │   └── recommendation-card.scss
                │   ├── damage-dialog/
                │   │   ├── damage-dialog.ts
                │   │   ├── damage-dialog.html
                │   │   └── damage-dialog.scss
                │   ├── pricing-dialog/
                │   │   ├── pricing-dialog.ts
                │   │   ├── pricing-dialog.html
                │   │   └── pricing-dialog.scss
                │   ├── write-off-dialog/
                │   │   ├── write-off-dialog.ts
                │   │   ├── write-off-dialog.html
                │   │   └── write-off-dialog.scss
                │   └── purchase-dialog/
                │       ├── purchase-dialog.ts
                │       ├── purchase-dialog.html
                │       └── purchase-dialog.scss
                ├── repairs/
                │   ├── repairs-list-page.ts
                │   ├── repairs-list-page.html
                │   ├── repairs-list-page.scss
                │   ├── repair-detail-page.ts
                │   ├── repair-detail-page.html
                │   ├── repair-detail-page.scss
                │   ├── repairs.store.ts
                │   ├── repair-detail.store.ts
                │   ├── repair-update-form/
                │   │   ├── repair-update-form.ts
                │   │   ├── repair-update-form.html
                │   │   └── repair-update-form.scss
                │   └── complete-repair-dialog/
                │       ├── complete-repair-dialog.ts
                │       ├── complete-repair-dialog.html
                │       └── complete-repair-dialog.scss
                ├── transfers/
                │   ├── transfers-list-page.ts
                │   ├── transfers-list-page.html
                │   ├── transfers-list-page.scss
                │   ├── transfer-detail-page.ts
                │   ├── transfer-detail-page.html
                │   ├── transfer-detail-page.scss
                │   ├── transfer-create-page.ts
                │   ├── transfer-create-page.html
                │   ├── transfer-create-page.scss
                │   ├── transfers.store.ts
                │   ├── transfer-detail.store.ts
                │   ├── transfer-create-form/
                │   │   ├── transfer-create-form.ts
                │   │   ├── transfer-create-form.html
                │   │   └── transfer-create-form.scss
                │   └── add-transfer-items-dialog/
                │       ├── add-transfer-items-dialog.ts
                │       ├── add-transfer-items-dialog.html
                │       └── add-transfer-items-dialog.scss
                ├── notifications/
                │   ├── notifications-page.ts
                │   ├── notifications-page.html
                │   ├── notifications-page.scss
                │   ├── notifications.store.ts
                │   └── notification-create-dialog/
                │       ├── notification-create-dialog.ts
                │       ├── notification-create-dialog.html
                │       └── notification-create-dialog.scss
                ├── analytics/
                │   ├── analytics-dashboard-page.ts
                │   ├── analytics-dashboard-page.html
                │   ├── analytics-dashboard-page.scss
                │   ├── reports-page.ts
                │   ├── reports-page.html
                │   ├── reports-page.scss
                │   ├── forecast-page.ts
                │   ├── forecast-page.html
                │   ├── forecast-page.scss
                │   ├── transfer-advice-page.ts
                │   ├── transfer-advice-page.html
                │   ├── transfer-advice-page.scss
                │   ├── analytics.store.ts
                │   ├── reports.store.ts
                │   ├── forecast.store.ts
                │   └── transfer-advice.store.ts
                └── admin/
                    ├── employees-page.ts
                    ├── employees-page.html
                    ├── employees-page.scss
                    ├── spots-page.ts
                    ├── spots-page.html
                    ├── spots-page.scss
                    ├── types-page.ts
                    ├── types-page.html
                    ├── types-page.scss
                    ├── repair-centers-page.ts
                    ├── repair-centers-page.html
                    ├── repair-centers-page.scss
                    ├── employees.store.ts
                    ├── spots.store.ts
                    ├── inventory-types.store.ts
                    ├── repair-centers.store.ts
                    ├── employee-create-dialog/
                    │   ├── employee-create-dialog.ts
                    │   ├── employee-create-dialog.html
                    │   └── employee-create-dialog.scss
                    ├── employee-edit-dialog/
                    │   ├── employee-edit-dialog.ts
                    │   ├── employee-edit-dialog.html
                    │   └── employee-edit-dialog.scss
                    ├── reset-password-dialog/
                    │   ├── reset-password-dialog.ts
                    │   ├── reset-password-dialog.html
                    │   └── reset-password-dialog.scss
                    ├── spot-dialog/
                    │   ├── spot-dialog.ts
                    │   ├── spot-dialog.html
                    │   └── spot-dialog.scss
                    ├── inventory-type-dialog/
                    │   ├── inventory-type-dialog.ts
                    │   ├── inventory-type-dialog.html
                    │   └── inventory-type-dialog.scss
                    └── repair-center-dialog/
                        ├── repair-center-dialog.ts
                        ├── repair-center-dialog.html
                        └── repair-center-dialog.scss
```

### 2.2. Тестовая инфраструктура (владелец — `test-designer`)

```text
step_4/frontend/src/testing/
├── setup.ts
├── test-providers.ts
├── http-testing.ts
├── prime-harness.ts
├── router-harness.ts
└── fixtures.ts
```

Правило: для каждого сервиса/компонента/guard/pipe создаётся `X.spec.ts` рядом с `X.ts`.
Критические spec-файлы перечислены в модулях §8; полный набор обязан покрывать все
`core/**`, `api/**`, guards/interceptors, feature-хранилища и ключевые страницы/диалоги.

### 2.3. Деплой

```text
step_4/deploy/
├── README.md
├── server.mjs
├── frontend/
│   └── config.json
└── dev/
    ├── docker-compose.yml
    └── README.md
```

---

## 3. M0 — Bootstrap workspace (инфраструктурное исключение)

M0 выполняет **`engineer`**. `test-designer` начинает работу **после M0**: без workspace
spec-файлы не компилируются. В M0 **нет feature-тестов**; сгенерированный
`src/app/app.spec.ts` не заменяется и не дополняется — он остаётся smoke-тестом M0.

### 3.1. Точная команда создания

Из корня репозитория `D:\Projects\Study\IS\IS_Course_work`:

```powershell
npx --yes @angular/cli@21.2.32 new frontend `
  --directory step_4/frontend `
  --routing `
  --style=scss `
  --standalone `
  --strict `
  --ssr=false `
  --zoneless `
  --skip-git `
  --package-manager=npm `
  --test-runner=vitest `
  --defaults `
  --interactive=false
```

Одной строкой:

```powershell
npx --yes @angular/cli@21.2.32 new frontend --directory step_4/frontend --routing --style=scss --standalone --strict --ssr=false --zoneless --skip-git --package-manager=npm --test-runner=vitest --defaults --interactive=false
```

### 3.2. Точные установки (pinned)

```powershell
cd step_4/frontend

npm install --save-exact `
  @angular/core@21.2.27 `
  @angular/common@21.2.27 `
  @angular/compiler@21.2.27 `
  @angular/forms@21.2.27 `
  @angular/platform-browser@21.2.27 `
  @angular/router@21.2.27 `
  @angular/cdk@21.2.14 `
  rxjs@7.8.2 `
  tslib@2.8.1

npm install --save-exact `
  primeng@21.1.10 `
  @primeng/themes@21.0.4 `
  primeicons@8.1.0 `
  chart.js@4.6.2

npm install --save-dev --save-exact `
  @angular/build@21.2.32 `
  @angular/cli@21.2.32 `
  @angular/compiler-cli@21.2.27 `
  typescript@5.9.3 `
  vitest@4.1.12 `
  @vitest/coverage-v8@4.1.12 `
  jsdom@28.0.0 `
  prettier@3.10.2 `
  eslint@9.39.1 `
  typescript-eslint@8.74.0 `
  angular-eslint@21.4.0 `
  @angular-eslint/schematics@21.4.0

npx ng add @angular-eslint/schematics@21.4.0 --skip-confirmation
```

Не устанавливать: `@angular/animations`, `@angular-devkit/build-angular`, Karma, Jasmine,
`@ngrx/*`, `zone.js`.

### 3.3. `package.json` (контракт)

```json
{
  "name": "gorny-prokat-frontend",
  "version": "1.0.0",
  "private": true,
  "packageManager": "npm@10.9.1",
  "scripts": {
    "ng": "ng",
    "start": "ng serve --port 4200",
    "build": "ng build",
    "build:prod": "ng build --configuration production && npm run size:report",
    "watch": "ng build --watch --configuration development",
    "test": "ng test --watch=false",
    "test:watch": "ng test",
    "test:coverage": "ng test --watch=false --coverage",
    "lint": "ng lint",
    "size:report": "node scripts/report-bundle-size.mjs",
    "format": "prettier --write \"src/**/*.{ts,html,scss,json}\""
  }
}
```

`devDependencies` фиксируются точно: `@angular/build@21.2.32`, `@angular/cli@21.2.32`,
`@angular/compiler-cli@21.2.27`, `typescript@5.9.3`, `vitest@4.1.12`,
`@vitest/coverage-v8@4.1.12`, `jsdom@28.0.0`, `prettier@3.10.2`, `eslint@9.39.1`,
`typescript-eslint@8.74.0`, `angular-eslint@21.4.0`, `@angular-eslint/schematics@21.4.0`.
`npm run test:coverage` требует установленный `@vitest/coverage-v8`; пороги coverage
задаются в `angular.json` (`test.options.coverageThresholds`).

### 3.4. `angular.json` (ключевые настройки)

| Ключ | Значение |
|---|---|
| `projects.frontend.architect.build.builder` | `@angular/build:application` |
| `build.options.browser` | `src/main.ts` |
| `build.options.index` | `src/index.html` |
| `build.options.tsConfig` | `tsconfig.app.json` |
| `build.options.inlineStyleLanguage` | `scss` |
| `build.options.assets` | `[{ "glob": "**/*", "input": "public" }]` → `/assets/config.json` |
| `build.options.styles` | `["src/styles.scss", "node_modules/primeicons/primeicons.css"]` |
| `build.options.outputPath` | `dist/frontend` |
| `build.configurations.production.outputHashing` | `all` |
| `build.configurations.production.fileReplacements` | `src/environments/environment.ts` → `src/environments/environment.production.ts` |
| `build.configurations.production.budgets[0]` | `{ "type": "initial", "maximumWarning": "700kB", "maximumError": "750kB" }` |
| `build.configurations.production.budgets[1]` | `{ "type": "anyComponentStyle", "maximumWarning": "6kB", "maximumError": "10kB" }` |
| `build.configurations.production.budgets[2]` | `{ "type": "bundle", "name": "main", "maximumWarning": "550kB", "maximumError": "600kB" }` |
| `serve.builder` | `@angular/build:dev-server` |
| `serve.options.port` | `4200` |
| `test.builder` | `@angular/build:unit-test` |
| `test.options.tsConfig` | `tsconfig.spec.json` |
| `test.options.runner` | `vitest` |
| `test.options.setupFiles` | `["src/testing/setup.ts"]` |
| `test.options.coverageInclude` | `["src/app/core/**/*.ts", "src/app/api/**/*.ts"]` |
| `test.options.coverageExclude` | `["**/*.spec.ts", "**/*.model.ts", "src/app/core/i18n/**"]` |
| `test.options.coverageThresholds` | `{ "lines": 70, "statements": 70, "functions": 70, "branches": 60 }` |
| `lint.builder` | `@angular-eslint/builder:lint` (создаёт `ng add`) |

`initial`-бюджет — **единственный авторитетный** Angular-бюджет для размера приложения:
warning `700 kB`, error `750 kB`. `bundle main` (`budgets[2]`) оставлен как
дополнительная защитная проверка main-бандла (фактический main ≈382 kB); он не заменяет
`initial` и не отменяет enforced-проверку `report-bundle-size.mjs`. Если значения
расходятся, gate считается по `initial` + `report-bundle-size.mjs`.

`npm run test:coverage` использует `@vitest/coverage-v8@4.1.12`; пороги
(`lines/statements/functions 70`, `branches 60`) заданы в `test.options.coverageThresholds`.

**Бюджет проверяется скриптом, а не «отчётом».** `scripts/report-bundle-size.mjs`:

1. читает `dist/frontend/browser/index.html`;
2. собирает `src`/`href` всех `<script>` и `<link rel="modulepreload">`, оканчивающиеся
   на `.js` — это **initial** JS;
3. суммирует размеры initial-файлов; `> 700 kB` (raw) — предупреждение,
   `> 750 kB` — `process.exit(1)`;
4. все остальные `*.js` в `dist/frontend/browser` (кроме `*.map`) — **lazy**;
5. любой lazy-файл `> 250 kB` → `process.exit(1)`;
6. печатает таблицу `файл | initial/lazy | размер`; exit 0.

`npm run build:prod` = `ng build --configuration production && npm run size:report` —
именно эта команда является quality gate. `npm run build` остаётся обычной сборкой.
При превышении — разделить маршрут/вынести общий код, а не поднимать бюджет.

### 3.5. `tsconfig` (строгость)

`tsconfig.json` наследует сгенерированный strict-набор и добавляет:

```json
{
  "compilerOptions": {
    "baseUrl": ".",
    "paths": {
      "@core/*": ["src/app/core/*"],
      "@models/*": ["src/app/models/*"],
      "@api/*": ["src/app/api/*"],
      "@shared/*": ["src/app/shared/*"],
      "@features/*": ["src/app/features/*"],
      "@env/*": ["src/environments/*"]
    }
  }
}
```

Обязательны: `strict`, `noImplicitOverride`, `noImplicitReturns`,
`noFallthroughCasesInSwitch`, `strictTemplates`, `strictInjectionParameters`.
`tsconfig.spec.json`: `"types": ["vitest/globals"]`, `"include": ["src/**/*.d.ts", "src/**/*.spec.ts", "src/testing/**/*.ts"]`.

### 3.6. Lint

`ng add @angular-eslint/schematics@21.4.0` создаёт `eslint.config.js` и target `lint`.
Правила проекта:

- selector-префикс `gp`, тип `element` для компонентов, `attribute` для директив;
- `@typescript-eslint/no-explicit-any` — `warn` (DTO — только из models);
- `@angular-eslint/no-empty-lifecycle-method` — `error`;
- `no-console` — `warn`, кроме `src/app/core/config/runtime-config.service.ts` (dev-warning);
- `@angular-eslint/template/eqeqeq` — `error` (кроме `== null` допускается `=== null`).

### 3.7. M0: границы и первый build

**M0 — это сгенерированный минимальный workspace + установка/конфигурация, а не продуктовый
каркас.** В M0 **не заменяются** `src/app/app.ts`, `app.html`, `app.scss`, `app.config.ts`,
`app.routes.ts`, `app.spec.ts`, `src/index.html` на содержимое §5.3/M1. M0 не импортирует
`GpPreset`, `RuntimeConfigService`, `routes`, `GpTitleStrategy`; приложение остаётся
сгенерированным `App` с селектором `app-root`, `app.spec.ts` не трогается.

M0 добавляет/настраивает только инфраструктуру:

- `angular.json`: assets (`public`), styles (PrimeIcons), budgets, outputPath, test target,
  `setupFiles`, coverage;
- `tsconfig.json` paths, `tsconfig.spec.json` (`vitest/globals`);
- `public/assets/config.json` (`http://localhost:28190/api`);
- `public/favicon.svg` (сам файл; подключение — M1);
- `src/testing/setup.ts` — пустой no-op placeholder (чтобы `setupFiles` в M0 не падал);
  `test-designer` наполняет его с M1;
- `eslint.config.js` + `lint` target;
- `scripts/report-bundle-size.mjs`;
- `package.json` scripts/versions (§3.3), включая `@vitest/coverage-v8@4.1.12`;
- `README.md` (Node 22.23.5, `npm ci`, `npm start`, `config.json`).

M0 **не** создаёт `core/`, `models/`, `api/`, `shared/`, `layout/`, `features/`.
M0 build-green с generated `App`:

```text
npm ci       → 0 errors (включая @vitest/coverage-v8@4.1.12)
npm run build → dist/frontend/browser/index.html, main-*.js, styles-*.css; exit 0
npm test      → generated app.spec.ts, 2 tests passed (Vitest/jsdom)
npm run lint  → 0 errors
```

`npm run test:coverage` **не входит** в M0 acceptance: `core/`/`api/` ещё нет, покрывать
нечего. Пакет coverage установлен в M0; пороги из `angular.json` применяются с M1.

**M1** заменяет root атомарно: `app.ts` → класс `AppShell` с selector `gp-root`;
`app.html` → `<router-outlet />` + toast/confirm; `app.scss`; `app.config.ts` из §5.3;
`app.routes.ts` — минимальный skeleton (см. M1); `src/index.html` — `lang="ru"`,
`<gp-root></gp-root>`, `<link rel="icon" type="image/svg+xml" href="favicon.svg">`.
`app.spec.ts` обновляет **test-designer** (см. §9.1), а не engineer в M0.

`src/index.html` (после M1):

```html
<!doctype html>
<html lang="ru">
<head>
  <meta charset="utf-8">
  <title>Горный прокат</title>
  <base href="/">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="theme-color" content="#1565C0">
  <link rel="icon" type="image/svg+xml" href="favicon.svg">
</head>
<body>
  <gp-root></gp-root>
</body>
</html>
```

---

## 4. Контракты core-слоя

### 4.1. Runtime-конфиг и `API_BASE_URL`

`core/config/runtime-config.model.ts`:

```ts
export interface RuntimeConfig {
  apiBaseUrl: string;
  notificationPollMs?: number;
}
```

`core/config/runtime-config.service.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class RuntimeConfigService {
  readonly config: Signal<RuntimeConfig>;
  readonly apiBaseUrl: Signal<string>;
  load(): Promise<void>;
}
```

Правила:

- `load()` читает `/assets/config.json` через `fetch(..., { cache: 'no-store' })`,
  таймаут 3000 мс; при ошибке/пустом `apiBaseUrl` — fallback `environment.apiBaseUrl`,
  предупреждение в консоль **только в dev**; секретов в конфиге нет.
- `apiBaseUrl` нормализуется: trim, удаление trailing `/`.
- `notificationPollMs` зажимается в `[30_000, 60_000]`, default `45_000`.
- `provideAppInitializer(() => inject(RuntimeConfigService).load())` — до bootstrap.
- `API_BASE_URL` — `InjectionToken<string>('API_BASE_URL')`; провайдер:
  `{ provide: API_BASE_URL, useFactory: (c: RuntimeConfigService) => c.apiBaseUrl(), deps: [RuntimeConfigService] }`.

`public/assets/config.json` (локально):

```json
{
  "apiBaseUrl": "http://localhost:28190/api",
  "notificationPollMs": 45000
}
```

`src/environments/environment.ts`:

```ts
export const environment = {
  production: false,
  apiBaseUrl: 'http://localhost:28190/api'
};
```

`environment.production.ts` — `production: true`, тот же fallback; реальный адрес задаётся
`assets/config.json` без пересборки.

### 4.2. DTO, enum, `Page<T>`, `ApiProblem`

#### 4.2.1. Общие типы — `models/api.model.ts`

```ts
export interface FieldError {
  field: string;
  message: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ApiProblem {
  status: number;
  code: string;
  detail: string;
  title?: string;
  type?: string;
  instance?: string;
  errors: FieldError[];
  network: boolean;
}
```

`errors` всегда массив (пустой, если сервер не прислал). `network=true` — нет ответа/таймаут.
Не-JSON/HTML-ответ → `code: 'UNKNOWN'`, `detail` по HTTP-статусу, UI не падает.

#### 4.2.2. Enum — `models/enums.ts`

```ts
export const USER_TYPES = ['CLIENT', 'EMPLOYEE'] as const;
export type UserType = (typeof USER_TYPES)[number];

export const ROLES = ['CLIENT', 'EMPLOYEE', 'MANAGER'] as const;
export type Role = (typeof ROLES)[number];

export const EMPLOYEE_POSITIONS = ['MANAGER', 'CASHIER', 'TECHNICIAN'] as const;
export type EmployeePosition = (typeof EMPLOYEE_POSITIONS)[number];

export const INVENTORY_STATES = [
  'AVAILABLE', 'BOOKED', 'RENTED', 'NEEDS_REPAIR', 'IN_REPAIR', 'IN_TRANSFER', 'WRITTEN_OFF'
] as const;
export type InventoryState = (typeof INVENTORY_STATES)[number];

export const INVENTORY_CONDITIONS = ['GOOD', 'WORN', 'DAMAGED'] as const;
export type InventoryCondition = (typeof INVENTORY_CONDITIONS)[number];

export const RENT_STATES = ['ACTIVE', 'COMPLETED', 'OVERDUE'] as const;
export type RentState = (typeof RENT_STATES)[number];

export const REQUEST_STATUSES = ['PENDING', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'] as const;
export type RequestStatus = (typeof REQUEST_STATUSES)[number];

export const TRANSFER_STATUSES = ['CREATED', 'IN_TRANSIT', 'DELIVERED', 'CANCELLED'] as const;
export type TransferStatus = (typeof TRANSFER_STATUSES)[number];

export const WRITE_OFF_REASONS = [
  'OVER_WORN', 'BROKEN_BEYOND_REPAIR', 'LOST', 'EXPIRED'
] as const;
export type WriteOffReason = (typeof WRITE_OFF_REASONS)[number];

export const BOOKING_STATUSES = ['UPCOMING', 'ACTIVE', 'FINISHED'] as const;
export type BookingStatus = (typeof BOOKING_STATUSES)[number];

export const DEMAND_LEVELS = ['LOW', 'MEDIUM', 'HIGH', 'PEAK'] as const;
export type DemandLevel = (typeof DEMAND_LEVELS)[number];

export const REPAIR_ACTIONS = ['REPAIR', 'WRITE_OFF', 'DEFER'] as const;
export type RepairAction = (typeof REPAIR_ACTIONS)[number];

export const REPORT_TYPES = ['FINANCIAL', 'INVENTORY'] as const;
export type ReportType = (typeof REPORT_TYPES)[number];

export const EXPORT_FORMATS = ['CSV', 'XLSX'] as const;
export type ExportFormat = (typeof EXPORT_FORMATS)[number];

export type EnumGroup =
  | 'inventoryState' | 'inventoryCondition' | 'rentState' | 'bookingStatus'
  | 'requestStatus' | 'transferStatus' | 'writeOffReason' | 'repairAction'
  | 'demandLevel' | 'employeePosition' | 'role' | 'userType'
  | 'reportType' | 'exportFormat' | 'historyType';
```

#### 4.2.3. Auth DTO — `models/auth.model.ts`

```ts
export interface LoginRequest {
  email: string;
  password: string;
}

export interface ClientRegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface RefreshRequest {
  refreshToken: string;
}

export interface User {
  id: number;
  type: UserType;
  name: string;
  email: string;
  role: Role;
  position?: EmployeePosition | null;
  spotId?: number | null;
  spotAddress?: string | null;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}
```

#### 4.2.4. Каталог — `models/catalog.model.ts`

```ts
export interface Spot {
  id: number;
  address: string;
}

export interface SpotRequest {
  address: string;
}

export interface InventoryType {
  id: number;
  name: string;
  durabilityDays?: number | null;
}

export interface InventoryTypeRequest {
  name: string;
  durabilityDays?: number | null;
}

export interface RepairCenter {
  id: number;
  address: string;
}

export interface RepairCenterRequest {
  address: string;
}

export interface AvailabilityItem {
  inventoryId: number;
  condition: InventoryCondition;
  wearPercent: number;
  price?: number | null;
}

export interface StockSummaryItem {
  spotId: number;
  spotAddress: string;
  typeId: number;
  typeName: string;
  size: number;
  availableCount: number;
}
```

#### 4.2.5. Сотрудники — `models/employee.model.ts`

```ts
export interface Employee {
  id: number;
  name: string | null;
  email: string | null;
  position: EmployeePosition | null;
  spotId?: number | null;
  spotAddress?: string | null;
}

export interface EmployeeCreateRequest {
  name: string;
  email: string;
  password: string;
  position: EmployeePosition;
  spotId: number;
}

export interface EmployeeUpdateRequest {
  name?: string;
  email?: string;
  position?: EmployeePosition;
  spotId?: number | null;
}

export interface ResetPasswordRequest {
  newPassword: string;
}
```

#### 4.2.6. Инвентарь — `models/inventory.model.ts`

```ts
export interface InventoryItem {
  id: number;
  typeId: number;
  typeName: string;
  size: number;
  state: InventoryState;
  condition: InventoryCondition;
  wearPercent: number;
  spotId?: number | null;
  spotAddress?: string | null;
  price?: number | null;
}

export interface HistoryEntry {
  type: string;
  date: string;
  description?: string;
  amount?: number | null;
  referenceId?: number | null;
}

export interface PurchaseItem {
  typeId: number;
  size: number;
  bookingPercent: number;
  purchasePrice: number;
  source: string;
  spotId?: number | null;
  rentalPrice?: number | null;
}

export interface PurchaseRequest {
  items: PurchaseItem[];
}

export interface PurchaseResult {
  inventoryId: number;
  purchaseId: number;
}

export interface PurchaseResponse {
  items: PurchaseResult[];
}

export interface WriteOffRequest {
  reason: WriteOffReason;
  exploitationDays?: number | null;
}

export interface PricingRequest {
  spotId: number;
  price: number;
}

export interface DamageRequest {
  description: string;
  repairCenterId?: number | null;
}

export interface AttentionItem {
  inventoryId?: number;
  typeName?: string;
  size?: number;
  spotId?: number | null;
  spotAddress?: string | null;
  state?: InventoryState;
  condition?: InventoryCondition;
  wearPercent?: number;
  reason?: string;
}
```

#### 4.2.7. Ремонт — `models/repair.model.ts`

```ts
export interface RepairRequest {
  id: number;
  inventoryId: number;
  price: number;
  status: RequestStatus;
  createdAt: string;
  typeName?: string | null;
  size?: number | null;
  spotId?: number | null;
  repairCenterId?: number | null;
  repairCenterAddress?: string | null;
  description?: string | null;
  completedAt?: string | null;
}

export interface RepairUpdateRequest {
  repairCenterId?: number | null;
  price?: number | null;
  status?: RequestStatus;
}

export interface RepairRecommendation {
  inventoryId: number;
  recommendedAction: RepairAction;
  reasons: string[];
  repairCost?: number | null;
  newItemPrice?: number | null;
  remainingDurabilityDays?: number | null;
}
```

#### 4.2.8. Брони и аренды — `models/booking.model.ts`, `models/rent.model.ts`

```ts
export interface BookingCreateRequest {
  inventoryId: number;
  start: string;
  end: string;
}

export interface Booking {
  id: number;
  clientId: number;
  inventoryId: number;
  start: string;
  end: string;
  price: number;
  status: BookingStatus;
  clientName?: string | null;
  typeName?: string | null;
  size?: number | null;
  spotId?: number | null;
  spotAddress?: string | null;
}
```

```ts
export interface RentCreateRequest {
  clientId: number;
  inventoryId: number;
  spotId: number;
  durationHours: number;
}

export interface Rent {
  id: number;
  clientId: number;
  inventoryId: number;
  spotId: number;
  durationHours: number;
  state: RentState;
  startAt: string;
  dueAt: string;
  clientName?: string | null;
  typeName?: string | null;
  size?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  spotAddress?: string | null;
}

export interface ReturnRequest {
  damaged?: boolean;
  description?: string | null;
}

export interface ReturnResponse {
  id: number;
  state: RentState;
  inventoryState: InventoryState;
  repairRequestId?: number | null;
}
```

#### 4.2.9. Перевозки — `models/transfer.model.ts`

```ts
export interface TransferItem {
  inventoryId: number;
  typeName?: string | null;
  size?: number | null;
}

export interface Transfer {
  id: number;
  senderSpotId: number;
  recipientSpotId: number;
  price: number;
  status: TransferStatus;
  items: TransferItem[];
  senderAddress?: string | null;
  recipientAddress?: string | null;
}

export interface TransferCreateRequest {
  senderSpotId: number;
  recipientSpotId: number;
  price: number;
  inventoryIds?: number[] | null;
}

export interface TransferItemsRequest {
  inventoryIds: number[];
}
```

#### 4.2.10. Уведомления — `models/notification.model.ts`

```ts
export interface Notification {
  id: number;
  message: string;
  createdAt: string;
  isRead: boolean;
  readAt?: string | null;
}

export interface NotificationCreateRequest {
  employeeIds: number[];
  message: string;
}

export interface UnreadCount {
  count: number;
}
```

#### 4.2.11. Аналитика — `models/analytics.model.ts`

```ts
export interface Dashboard {
  from?: string;
  to?: string;
  spotId?: number | null;
  revenue?: number;
  expenses?: number;
  profit?: number;
  rentsCount?: number;
  bookingsCount?: number;
  returnsCount?: number;
  damagesCount?: number;
  writeOffsCount?: number;
  purchasesCount?: number;
  repairsCount?: number;
  transfersCount?: number;
  utilizationPercent?: number;
}

export interface FinancialRow {
  category?: string;
  amount?: number;
}

export interface FinancialReport {
  from?: string;
  to?: string;
  spotId?: number | null;
  rows?: FinancialRow[];
  income?: number;
  expenses?: number;
  profit?: number;
}

export interface InventoryReportRow {
  typeId?: number;
  typeName?: string;
  size?: number;
  total?: number;
  rented?: number;
  available?: number;
  needsRepair?: number;
  writtenOff?: number;
  utilizationPercent?: number;
}

export interface InventoryReport {
  from?: string;
  to?: string;
  spotId?: number | null;
  rows?: InventoryReportRow[];
}

export interface ReportResponse {
  type: ReportType;
  from: string;
  to: string;
  generatedAt: string;
  columns: string[];
  rows: Record<string, unknown>[];
  spotId?: number | null;
  totals?: Record<string, unknown>;
}

export interface ForecastItem {
  forecastDate: string;
  spotId: number;
  typeId: number;
  size: number;
  amount: number;
  demandLevel: DemandLevel;
  typeName?: string | null;
}

export interface TransferAdvice {
  senderSpotId: number;
  recipientSpotId: number;
  typeId: number;
  size: number;
  amount: number;
  profitable: boolean;
  typeName?: string | null;
  estimatedTransferCost?: number | null;
  expectedRevenue?: number | null;
  reason?: string | null;
}
```

#### 4.2.12. Query-модели — `models/query.model.ts`

```ts
export interface PageQuery {
  page: number;
  size: number;
}

export interface MyBookingQuery extends PageQuery {
  status?: BookingStatus;
}

export interface BookingQuery extends PageQuery {
  spotId?: number;
  dateFrom?: string;
  dateTo?: string;
  status?: BookingStatus;
}

export interface MyRentQuery extends PageQuery {
  state?: RentState;
}

export interface RentQuery extends PageQuery {
  spotId?: number;
  state?: RentState;
}

export interface InventoryQuery extends PageQuery {
  sort?: string;
  spotId?: number;
  typeId?: number;
  itemSize?: number;
  state?: InventoryState;
  condition?: InventoryCondition;
  search?: string;
}

export interface RepairQuery extends PageQuery {
  status?: RequestStatus;
  spotId?: number;
}

export interface TransferQuery extends PageQuery {
  status?: TransferStatus;
  senderSpotId?: number;
  recipientSpotId?: number;
}

export interface NotificationQuery extends PageQuery {
  unreadOnly?: boolean;
}

export interface EmployeeQuery extends PageQuery {
  position?: EmployeePosition;
  spotId?: number;
  search?: string;
}

export interface AvailabilityQuery {
  typeId: number;
  size: number;
  start: string;
  end: string;
}

export interface DateRangeQuery {
  from: string;
  to: string;
  spotId?: number;
}

export interface InventoryReportQuery extends DateRangeQuery {
  typeId?: number;
}

export interface ReportQuery extends DateRangeQuery {
  type: ReportType;
  typeId?: number;
}

export interface ExportReportQuery {
  type: ReportType;
  format: ExportFormat;
  from: string;
  to: string;
  spotId?: number;
}
```

### 4.3. `ApiClient` и domain API-сервисы

#### 4.3.1. `core/http/api-client.ts`

```ts
export type QueryValue = string | number | boolean | null | undefined;
export type QueryParams = Record<string, QueryValue>;

@Injectable({ providedIn: 'root' })
export class ApiClient {
  get<T>(path: string, query?: QueryParams): Observable<T>;
  post<T>(path: string, body?: unknown): Observable<T>;
  put<T>(path: string, body?: unknown): Observable<T>;
  patch<T>(path: string, body?: unknown): Observable<T>;
  delete<T>(path: string): Observable<T>;
  getBlob(path: string, query?: QueryParams): Observable<HttpResponse<Blob>>;
}
```

Правила:

- `path` начинается с `/`; итоговый URL = `API_BASE_URL + path`.
- `query`: `null`/`undefined`/`''` не отправляются; boolean → `true`/`false`; числа → строка.
- `getBlob` использует `observe: 'response'`, `responseType: 'blob'`.
- `ApiClient` — единственный класс, инжектящий `HttpClient`.
- Ошибки не глотаются; их нормализует `errorInterceptor` в `ApiProblem`.

#### 4.3.2. `AuthApi` — `api/auth.api.ts` (5)

| Метод | HTTP | Роль |
|---|---|---|
| `login(body: LoginRequest): Observable<TokenResponse>` | `POST /auth/login` | П |
| `registerClient(body: ClientRegisterRequest): Observable<TokenResponse>` | `POST /auth/client/register` | П |
| `refresh(body: RefreshRequest): Observable<TokenResponse>` | `POST /auth/refresh` | П |
| `logout(body: RefreshRequest): Observable<void>` | `POST /auth/logout` | auth |
| `me(): Observable<User>` | `GET /auth/me` | auth |

#### 4.3.3. `CatalogApi` — `api/catalog.api.ts` (16)

| Метод | HTTP | Роль |
|---|---|---|
| `listSpots(): Observable<Spot[]>` | `GET /spots` | П |
| `getSpot(id: number): Observable<Spot>` | `GET /spots/{id}` | П |
| `createSpot(body: SpotRequest): Observable<Spot>` | `POST /spots` | М |
| `updateSpot(id: number, body: SpotRequest): Observable<Spot>` | `PATCH /spots/{id}` | М |
| `deleteSpot(id: number): Observable<void>` | `DELETE /spots/{id}` | М |
| `listInventoryTypes(): Observable<InventoryType[]>` | `GET /inventory-types` | П |
| `createInventoryType(body: InventoryTypeRequest): Observable<InventoryType>` | `POST /inventory-types` | М |
| `updateInventoryType(id: number, body: InventoryTypeRequest): Observable<InventoryType>` | `PATCH /inventory-types/{id}` | М |
| `deleteInventoryType(id: number): Observable<void>` | `DELETE /inventory-types/{id}` | М |
| `listRepairCenters(): Observable<RepairCenter[]>` | `GET /repair-centers` | С |
| `createRepairCenter(body: RepairCenterRequest): Observable<RepairCenter>` | `POST /repair-centers` | М |
| `updateRepairCenter(id: number, body: RepairCenterRequest): Observable<RepairCenter>` | `PATCH /repair-centers/{id}` | М |
| `deleteRepairCenter(id: number): Observable<void>` | `DELETE /repair-centers/{id}` | М |
| `getStockSummary(spotId?: number): Observable<StockSummaryItem[]>` | `GET /stock-summary?spotId` | П |
| `getAvailability(spotId: number, query: AvailabilityQuery): Observable<AvailabilityItem[]>` | `GET /spots/{spotId}/availability` | П |
| `getSizes(spotId: number, typeId: number): Observable<number[]>` | `GET /spots/{spotId}/sizes?typeId` | П |

#### 4.3.4. `EmployeeApi` — `api/employee.api.ts` (6)

| Метод | HTTP | Роль |
|---|---|---|
| `list(query: EmployeeQuery): Observable<Page<Employee>>` | `GET /employees` | М |
| `get(id: number): Observable<Employee>` | `GET /employees/{id}` | М |
| `create(body: EmployeeCreateRequest): Observable<Employee>` | `POST /employees` | М |
| `update(id: number, body: EmployeeUpdateRequest): Observable<Employee>` | `PATCH /employees/{id}` | М |
| `delete(id: number): Observable<void>` | `DELETE /employees/{id}` | М |
| `resetPassword(id: number, body: ResetPasswordRequest): Observable<void>` | `POST /employees/{id}/reset-password` | М |

`sort` не отправляется (A-6).

#### 4.3.5. `InventoryApi` — `api/inventory.api.ts` (9)

| Метод | HTTP | Роль |
|---|---|---|
| `list(query: InventoryQuery): Observable<Page<InventoryItem>>` | `GET /inventory` | С |
| `get(id: number): Observable<InventoryItem>` | `GET /inventory/{id}` | С |
| `history(id: number): Observable<HistoryEntry[]>` | `GET /inventory/{id}/history` | С |
| `purchase(body: PurchaseRequest): Observable<PurchaseResponse>` | `POST /inventory/purchases` | М |
| `writeOff(id: number, body: WriteOffRequest): Observable<void>` | `POST /inventory/{id}/write-off` | М |
| `setPricing(id: number, body: PricingRequest): Observable<void>` | `PUT /inventory/{id}/pricing` | М |
| `reportDamage(id: number, body: DamageRequest): Observable<RepairRequest>` | `POST /inventory/{id}/damage` | С |
| `repairRecommendation(id: number): Observable<RepairRecommendation>` | `GET /inventory/{id}/repair-recommendation` | М |
| `attention(spotId?: number): Observable<AttentionItem[]>` | `GET /inventory/attention?spotId` | М |

#### 4.3.6. `BookingApi` — `api/booking.api.ts` (5)

| Метод | HTTP | Роль |
|---|---|---|
| `create(body: BookingCreateRequest): Observable<Booking>` | `POST /bookings` | К |
| `listMine(query: MyBookingQuery): Observable<Page<Booking>>` | `GET /bookings/my` | К |
| `list(query: BookingQuery): Observable<Page<Booking>>` | `GET /bookings` | С |
| `get(id: number): Observable<Booking>` | `GET /bookings/{id}` | К/С |
| `cancel(id: number): Observable<void>` | `DELETE /bookings/{id}` | К/С |

`clientId` в `GET /bookings` не отправляется; `spotId` — только MANAGER.

#### 4.3.7. `RentApi` — `api/rent.api.ts` (5)

| Метод | HTTP | Роль |
|---|---|---|
| `issue(body: RentCreateRequest): Observable<Rent>` | `POST /rents` | С |
| `list(query: RentQuery): Observable<Page<Rent>>` | `GET /rents` | С |
| `listMine(query: MyRentQuery): Observable<Page<Rent>>` | `GET /rents/my` | К |
| `get(id: number): Observable<Rent>` | `GET /rents/{id}` | К/С |
| `returnRent(id: number, body: ReturnRequest): Observable<ReturnResponse>` | `POST /rents/{id}/return` | С |

`clientId` не отправляется; `spotId` — только MANAGER.

#### 4.3.8. `RepairApi` — `api/repair.api.ts` (4)

| Метод | HTTP | Роль |
|---|---|---|
| `list(query: RepairQuery): Observable<Page<RepairRequest>>` | `GET /repair-requests` | С |
| `get(id: number): Observable<RepairRequest>` | `GET /repair-requests/{id}` | С |
| `update(id: number, body: RepairUpdateRequest): Observable<RepairRequest>` | `PATCH /repair-requests/{id}` | М/С |
| `complete(id: number): Observable<RepairRequest>` | `POST /repair-requests/{id}/complete` | С |

`sort` не отправляется; `spotId` — только MANAGER.

#### 4.3.9. `TransferApi` — `api/transfer.api.ts` (8)

| Метод | HTTP | Роль |
|---|---|---|
| `list(query: TransferQuery): Observable<Page<Transfer>>` | `GET /transfers` | С |
| `create(body: TransferCreateRequest): Observable<Transfer>` | `POST /transfers` | М |
| `get(id: number): Observable<Transfer>` | `GET /transfers/{id}` | С |
| `addItems(id: number, body: TransferItemsRequest): Observable<Transfer>` | `POST /transfers/{id}/inventory` | С |
| `removeItem(id: number, inventoryId: number): Observable<Transfer>` | `DELETE /transfers/{id}/inventory/{inventoryId}` | С |
| `ship(id: number): Observable<Transfer>` | `POST /transfers/{id}/ship` | С |
| `deliver(id: number): Observable<Transfer>` | `POST /transfers/{id}/deliver` | С |
| `cancel(id: number): Observable<Transfer>` | `POST /transfers/{id}/cancel` | М |

#### 4.3.10. `NotificationApi` — `api/notification.api.ts` (5)

| Метод | HTTP | Роль |
|---|---|---|
| `list(query: NotificationQuery): Observable<Page<Notification>>` | `GET /notifications` | С |
| `unreadCount(): Observable<UnreadCount>` | `GET /notifications/unread-count` | С |
| `markRead(id: number): Observable<void>` | `POST /notifications/{id}/read` | С |
| `markAllRead(): Observable<void>` | `POST /notifications/read-all` | С |
| `create(body: NotificationCreateRequest): Observable<Notification>` | `POST /notifications` | М |

#### 4.3.11. `AnalyticsApi` — `api/analytics.api.ts` (8)

| Метод | HTTP | Роль |
|---|---|---|
| `dashboard(query: DateRangeQuery): Observable<Dashboard>` | `GET /analytics/dashboard` | М |
| `financial(query: DateRangeQuery): Observable<FinancialReport>` | `GET /analytics/financial` | М |
| `inventory(query: InventoryReportQuery): Observable<InventoryReport>` | `GET /analytics/inventory` | М |
| `reports(query: ReportQuery): Observable<ReportResponse>` | `GET /analytics/reports` | М |
| `exportReport(query: ExportReportQuery): Observable<HttpResponse<Blob>>` | `GET /analytics/reports/export` | М |
| `forecast(query: DateRangeQuery): Observable<ForecastItem[]>` | `GET /analytics/forecast` | М |
| `refreshForecast(): Observable<void>` | `POST /analytics/forecast/refresh` | М |
| `transferAdvice(horizonDays: number): Observable<TransferAdvice[]>` | `GET /analytics/transfer-advice` | М |

### 4.4. Сессия: `TokenStorage`, `SessionService`, `AuthService`, `RefreshCoordinator`

#### 4.4.1. `TokenStorage` — `core/auth/token-storage.service.ts`

```ts
export const REFRESH_TOKEN_KEY = 'gp.refreshToken';

@Injectable({ providedIn: 'root' })
export class TokenStorage {
  readonly accessToken: Signal<string | null>;
  readRefreshToken(): string | null;
  writeRefreshToken(token: string): void;
  writeAccessToken(token: string | null): void;
  clear(): void;
}
```

- access — только сигнал в памяти; никогда не persist.
- refresh — `localStorage[REFRESH_TOKEN_KEY]`.
- `clear()` удаляет refresh и обнуляет access.
- `storage`-событие: удаление ключа другой вкладкой обнуляет access; refresh в память не возвращается.
- Токены не пишутся в console/URL/`document.title`.

#### 4.4.2. `SessionService` — `core/auth/session.service.ts`

```ts
export type SessionStatus = 'unknown' | 'restoring' | 'guest' | 'authenticated';

@Injectable({ providedIn: 'root' })
export class SessionService {
  readonly user: Signal<User | null>;
  readonly status: Signal<SessionStatus>;
  readonly initialized: Signal<boolean>;
  readonly isAuthenticated: Signal<boolean>;
  readonly role: Signal<Role | null>;
  readonly isStaff: Signal<boolean>;
  readonly isManager: Signal<boolean>;

  applyTokenResponse(response: TokenResponse): void;
  setUser(user: User): void;
  clear(): void;
  restore(): Promise<void>;
}
```

`restore()`:

- single-flight (`restorePromise`); повторные вызовы ждут тот же Promise;
- нет refresh → `status='guest'`, `user=null`;
- есть refresh → `POST /auth/refresh` → `applyTokenResponse` → `GET /auth/me` →
  `setUser`, `status='authenticated'`;
- `401`/ошибка → `clear()`, `status='guest'`, без навязчивого редиректа;
- сеть → `status='guest'` + приложение показывает плашку «Нет связи с сервером» при первом запросе;
- повторных refresh при старте нет.

`initialized = status ∈ {'guest','authenticated'}`.

#### 4.4.3. `AuthService` — `core/auth/auth.service.ts`

```ts
@Injectable({ providedIn: 'root' })
export class AuthService {
  login(request: LoginRequest): Observable<User>;
  registerClient(request: ClientRegisterRequest): Observable<User>;
  logout(): Observable<void>;
  refresh(): Observable<TokenResponse>;
  me(): Observable<User>;
  restoreSession(): Promise<void>;
  clearSession(): void;
  homeFor(role: Role | null): string;
}
```

- `login`/`registerClient` сохраняют пару и профиль через `SessionService.applyTokenResponse`;
  возвращают `User`; навигацию делает страница.
- `logout` вызывает `POST /auth/logout` с refresh; **всегда** очищает локально
  (`finalize`), ошибки не пробрасывает; останавливает polling.
- `homeFor`: `CLIENT → /search`, `EMPLOYEE|MANAGER → /app`, иначе `/`.
- `clearSession()`: `SessionService.clear()` + `TokenStorage.clear()` + `NotificationPollingService.stop()`.

#### 4.4.4. `RefreshCoordinator` — `core/auth/refresh-coordinator.service.ts`

```ts
@Injectable({ providedIn: 'root' })
export class RefreshCoordinator {
  refresh(): Observable<TokenResponse>;
}
```

- single-flight: параллельные 401 получают один и тот же Observable (`shareReplay({ bufferSize: 1, refCount: true })`);
- успех: обновляет `TokenStorage` + `SessionService.applyTokenResponse`;
- ошибка: очищает сессию и пробрасывает `ApiProblem`;
- после завершения (успех/ошибка) сбрасывает in-flight, чтобы следующий 401 мог инициировать новый refresh;
- не вызывает сам себя; максимум один refresh на цепочку.

### 4.5. Интерсепторы

Порядок в `provideHttpClient(withInterceptors([errorInterceptor, authInterceptor]))`:
**error — внешний, auth — внутренний.** Запрос идёт `error → auth → backend`; ответ —
`backend → auth → error`. `authInterceptor` обязан видеть сырой `HttpErrorResponse`
(особенно `401`/`TOKEN_EXPIRED`), иначе refresh невозможен. `errorInterceptor` нормализует
**финальную** ошибку после auth (включая неудачный refresh). `/auth/refresh` в
`authInterceptor` пропускается без повторного refresh — цикла нет; `AUTH_RETRY` допускает
один retry.

#### 4.5.1. `authInterceptor: HttpInterceptorFn`

- Публичные запросы без `Authorization`: `/auth/login`, `/auth/client/register`,
  `/auth/refresh`, `GET /spots*`, `GET /inventory-types`, `GET /stock-summary`,
  `GET /spots/{id}/availability`, `GET /spots/{id}/sizes`.
- Остальные — `Authorization: Bearer <accessToken>` (если токен есть).
- `401`:
  - `/auth/refresh`, `/auth/login`, `/auth/client/register` — проброс без refresh;
  - `code === 'TOKEN_EXPIRED'` и `!AUTH_RETRY` → `RefreshCoordinator.refresh()`, затем
    повтор исходного запроса один раз с новым токеном (`AUTH_RETRY=true`);
  - иначе (`UNAUTHORIZED`, `REFRESH_TOKEN_INVALID`) → `clearSession()`,
    `Router.navigate(['/login'], { queryParams: { returnUrl: router.url } })`,
    тост «Сессия истекла. Войдите снова.»;
  - `403` — без refresh, сразу в UI.
- `AUTH_RETRY` — `HttpContextToken<boolean>`; защита от циклов.
- Один запрос — максимум один повтор.

#### 4.5.2. `errorInterceptor: HttpInterceptorFn`

- Пробрасывает успешные ответы без изменений.
- Любую ошибку нормализует в `ApiProblem`:
  - `application/problem+json`/JSON → `{status,code,detail,title,type,instance,errors}`;
  - `Blob` при `responseType:'blob'` → `blob.text()` → JSON/текст → `ApiProblem`;
  - не-JSON/HTML → `code:'UNKNOWN'`, `detail` по статусу;
  - `status===0` → `code:'NETWORK'`, `network:true`, detail «Нет связи с сервером».
- Не показывает тосты сам (кроме глобальных 401/403-сценариев, если это делает authInterceptor);
  UI решает по `ErrorMapper`.
- Не логирует тела запросов/ответов с токенами; в production — без стектрейсов.

#### 4.5.3. `problem-parser.ts`

```ts
export function parseProblemBody(body: unknown, status: number): ApiProblem;
export function toApiProblem(error: HttpErrorResponse): Observable<ApiProblem>;
```

### 4.6. Guards и `returnUrl`

```ts
export const authGuard: CanActivateFn;
export const guestGuard: CanActivateFn;
export function roleGuard(roles: readonly Role[]): CanActivateFn;
export function sanitizeReturnUrl(raw: string | null | undefined, fallback: string): string;
```

- Все guards асинхронные: ждут `AuthService.restoreSession()` (общий Promise), без мигания.
- `authGuard`: не аутентифицирован → `login?returnUrl=<router.url>`; иначе `true`.
- `guestGuard`: аутентифицирован → `homeFor(role)`; иначе `true`.
- `roleGuard(roles)` — точный алгоритм:
  1. `await AuthService.restoreSession()`; если не аутентифицирован → `login?returnUrl=<router.url>`.
  2. Если `roles.includes(user.role)` → `true`.
  3. `const clientRoute = roles.includes('CLIENT')` (значит, маршрут клиентский).
  4. `clientRoute && user.role !== 'CLIENT'` (`EMPLOYEE`/`MANAGER`) → `/app`.
  5. `!clientRoute && user.role === 'CLIENT'` (staff-маршрут, клиент) → `/my/bookings`.
  6. Иначе (staff-маршрут, staff без нужной роли) → `/forbidden`.
  Примеры: `EMPLOYEE` на `/app/analytics` → `/forbidden`; `CLIENT` на `/my/bookings` → `true`;
  `CLIENT` на `/app` → `/my/bookings`; `EMPLOYEE` на `/my/bookings` → `/app`.
- `sanitizeReturnUrl`: только внутренний путь, начинается с `/`, не `//`, не `\`,
  не `/login`, не `/register`; иначе fallback. После логина недопустимый returnUrl игнорируется.
- Guards — defense-in-depth; backend всё равно проверяет.

### 4.7. `ErrorMapper`

```ts
export type ErrorAction = 'inline' | 'toast' | 'login' | 'forbidden' | 'notFound' | 'retry';

export interface ErrorPresentation {
  message: string;
  detail?: string;
  code?: string;
  action: ErrorAction;
  fieldErrors: Record<string, string>;
}

@Injectable({ providedIn: 'root' })
export class ErrorMapper {
  present(problem: ApiProblem): ErrorPresentation;
  fieldErrors(problem: ApiProblem): Record<string, string>;
}
```

Таблица `code → сообщение → действие`:

| code | HTTP | Сообщение | Действие |
|---|---|---|---|
| `VALIDATION_ERROR` | 400 | «Проверьте заполнение полей» | inline + `errors[]` |
| `INVALID_CREDENTIALS` | 401 | «Неверный email или пароль» | inline |
| `TOKEN_EXPIRED` | 401 | не показывается | refresh + retry |
| `REFRESH_TOKEN_INVALID` | 401 | «Сессия истекла. Войдите снова.» | login |
| `UNAUTHORIZED` | 401 | «Требуется вход» | login |
| `FORBIDDEN` | 403 | «Недостаточно прав» | forbidden/тост |
| `NOT_FOUND` | 404 | «Объект не найден» | notFound |
| `EMAIL_TAKEN` | 409 | «Этот email уже используется» | inline email |
| `BOOKING_CONFLICT` | 409 | «Конфликт брони» + `detail` | toast + refetch |
| `INVENTORY_NOT_AVAILABLE` | 409 | «Инвентарь недоступен для этой операции» | toast + refetch |
| `INVENTORY_NOT_ON_SPOT` | 409 | «Инвентарь не числится на выбранной точке» | toast + refetch |
| `RENT_ALREADY_CLOSED` | 409 | «Аренда уже завершена» | toast + refetch |
| `TRANSFER_INVALID_STATE` | 409 | «Недопустимый статус перевозки» | toast + refetch |
| `REPAIR_INVALID_STATE` | 409 | «Недопустимый статус заявки на ремонт» | toast + refetch |
| `ENTITY_IN_USE` (gap, A-7) | 409 | «Объект используется и не может быть удалён» | toast + refetch |
| `INTERNAL_ERROR`/неизвестный | 500+ | «Не удалось выполнить операцию. Попробуйте позже.» | toast + код |
| `NETWORK` | — | «Нет связи с сервером» | retry, форма сохраняется |

Правило: заголовок — из таблицы; `detail` — причина; `code` — мелким текстом.

### 4.8. Форматирование, справочники, polling, тосты, подтверждения

#### i18n: словарь `RU` — `core/i18n/ru.ts`

```ts
export const RU = {
  common: {
    yes: 'Да', no: 'Нет', cancel: 'Отмена', save: 'Сохранить', close: 'Закрыть',
    back: 'Назад', retry: 'Повторить', reset: 'Сбросить', search: 'Найти',
    loading: 'Загрузка…', noData: 'Пока нет данных', dash: '—'
  },
  actions: {
    login: 'Войти', register: 'Зарегистрироваться', logout: 'Выйти',
    create: 'Создать', edit: 'Изменить', delete: 'Удалить',
    book: 'Забронировать', cancelBooking: 'Отменить бронь', issue: 'Выдать',
    return: 'Принять возврат', completeRepair: 'Завершить ремонт'
  },
  messages: {
    sessionExpired: 'Сессия истекла. Войдите снова.',
    network: 'Нет связи с сервером',
    forbidden: 'Недостаточно прав',
    notFound: 'Объект не найден',
    loginSuccess: 'Вы вошли',
    logoutSuccess: 'Вы вышли',
    bookingCreated: 'Бронь создана',
    bookingCancelled: 'Бронь отменена',
    rentIssued: 'Инвентарь выдан',
    rentReturned: 'Инвентарь принят'
  }
} as const;
```

Правило NFR-UI-11: **все статические пользовательские строки** берутся из `RU` или
`ENUM_LABELS`; литералы допустимы только для серверных `detail`/`message`, пользовательского
текста и технического `code` в отладочной строке. `RU` расширяется по мере модулей;
к M12 все статические строки должны иметь ключ. `grep`-гейт §11 проверяет английские
подписи; ревью — отсутствие разбросанных русских литералов в шаблонах.

#### `FormatService` — `core/services/format.service.ts`

```ts
@Injectable({ providedIn: 'root' })
export class FormatService {
  money(value: number | null | undefined): string;
  date(value: string | null | undefined): string;
  dateTime(value: string | null | undefined): string;
  duration(hours: number | null | undefined): string;
  days(value: number | null | undefined): string;
  percent(value: number | null | undefined, digits?: number): string;
  size(value: number | null | undefined): string;
  enumLabel(group: EnumGroup, value: string | null | undefined): string;
}
```

- `money`: `1 500,00 ₽`, NBSP между разрядами и перед `₽`; `null/undefined` → «—».
- `date`: `dd.MM.yyyy`; `dateTime`: `dd.MM.yyyy, HH:mm`; **без конвертации таймзоны**.
- `duration`: `4 ч`, `1 д 4 ч`; `days`: `730 дн.`; `null` → «—».
- `percent`: `12,5 %`.
- `size`: целое без дробной части, иначе 1 знак.
- `enumLabel`: из `enum-labels.ts`; неизвестное → «Неизвестно» + dev-console.

Pipes (standalone, pure):

```ts
@Pipe({ name: 'money', standalone: true, pure: true })
export class MoneyPipe implements PipeTransform {
  transform(value: number | null | undefined): string;
}

@Pipe({ name: 'ruDate', standalone: true, pure: true })
export class RuDatePipe implements PipeTransform {
  transform(value: string | null | undefined, mode?: 'date' | 'datetime'): string;
}

@Pipe({ name: 'duration', standalone: true, pure: true })
export class DurationPipe implements PipeTransform {
  transform(value: number | null | undefined, unit?: 'hours' | 'days'): string;
}

@Pipe({ name: 'enumLabel', standalone: true, pure: true })
export class EnumLabelPipe implements PipeTransform {
  transform(value: string | null | undefined, group: EnumGroup): string;
}
```

#### 4.8.1. Русские подписи enum и severity (`core/i18n/enum-labels.ts`)

| Группа | Значения → подпись | Severity для `StatusBadge` |
|---|---|---|
| `inventoryState` | `AVAILABLE` «В наличии»; `BOOKED` «Забронировано»; `RENTED` «В аренде»; `NEEDS_REPAIR` «Требует ремонта»; `IN_REPAIR` «В ремонте»; `IN_TRANSFER` «В перевозке»; `WRITTEN_OFF` «Списано» | success / info / warning / danger / warning / info / muted |
| `inventoryCondition` | `GOOD` «Хорошее»; `WORN` «Изношено»; `DAMAGED` «Повреждено» | success / warning / danger |
| `rentState` | `ACTIVE` «Активна»; `COMPLETED` «Завершена»; `OVERDUE` «Просрочена» | success / muted / danger |
| `bookingStatus` | `UPCOMING` «Предстоит»; `ACTIVE` «Активна»; `FINISHED` «Завершена» | info / success / muted |
| `requestStatus` | `PENDING` «Ожидает»; `IN_PROGRESS` «В работе»; `COMPLETED` «Завершено»; `CANCELLED` «Отменено» | info / warning / success / muted |
| `transferStatus` | `CREATED` «Создана»; `IN_TRANSIT` «В пути»; `DELIVERED` «Доставлено»; `CANCELLED` «Отменено» | info / warning / success / muted |
| `writeOffReason` | `OVER_WORN` «Износ»; `BROKEN_BEYOND_REPAIR` «Не подлежит ремонту»; `LOST` «Утрата»; `EXPIRED` «Истёк срок эксплуатации» | danger / danger / warning / muted |
| `repairAction` | `REPAIR` «Ремонт»; `WRITE_OFF` «Списание»; `DEFER` «Отложить» | info / danger / muted |
| `demandLevel` | `LOW` «Низкий»; `MEDIUM` «Средний»; `HIGH` «Высокий»; `PEAK` «Пиковый» | muted / info / warning / danger |
| `employeePosition` | `MANAGER` «Менеджер»; `CASHIER` «Кассир»; `TECHNICIAN` «Техник» | info / muted / muted |
| `role` | `CLIENT` «Клиент»; `EMPLOYEE` «Сотрудник»; `MANAGER` «Менеджер» | info / info / info |
| `userType` | `CLIENT` «Клиент»; `EMPLOYEE` «Сотрудник» | info / info |
| `reportType` | `FINANCIAL` «Финансовый»; `INVENTORY` «По инвентарю» | info / info |
| `exportFormat` | `CSV` «CSV»; `XLSX` «XLSX» | info / info |
| `historyType` | `PURCHASE` «Закупка»; `RENT` «Аренда»; `REPAIR` «Ремонт»; `WRITE_OFF` «Списание»; иное — как есть | info / info / warning / muted |

Неизвестное значение: подпись «Неизвестно», severity `muted`, предупреждение в dev-консоль;
экран не падает. UPPERCASE-коды в UI не показываются (кроме кода ошибки мелким текстом).

```ts
export type BadgeSeverity = 'success' | 'info' | 'warning' | 'danger' | 'muted';
export const ENUM_LABELS: Record<EnumGroup, Record<string, string>>;
export const ENUM_SEVERITY: Record<EnumGroup, Record<string, BadgeSeverity>>;
```

#### `DictionaryService` — `core/services/dictionary.service.ts`

```ts
export type DictionaryKey = 'spots' | 'inventoryTypes' | 'repairCenters';

@Injectable({ providedIn: 'root' })
export class DictionaryService {
  spots(force?: boolean): Observable<Spot[]>;
  inventoryTypes(force?: boolean): Observable<InventoryType[]>;
  repairCenters(force?: boolean): Observable<RepairCenter[]>;
  invalidate(key?: DictionaryKey): void;
}
```

TTL 5 минут; `shareReplay(1)`; после CRUD в админке — `invalidate(key)`; зависимые экраны
перечитывают при следующем открытии. Ошибка справочника не кэшируется.

#### `DataInvalidationService` — `core/services/data-invalidation.service.ts`

```ts
export type InvalidationKey = 'bookings' | 'rents' | 'inventory' | 'repairs' | 'analytics';

@Injectable({ providedIn: 'root' })
export class DataInvalidationService {
  readonly versions: Signal<Readonly<Record<InvalidationKey, number>>>;
  invalidate(...keys: InvalidationKey[]): void;
  version(key: InvalidationKey): Signal<number>;
}
```

Используется для межмодульной инвалидации без импорта feature-хранилищ:
`StaffBookingsStore.issueRent` → `invalidate('bookings','rents')`;
`StaffRentsStore.returnRent` → `invalidate('rents','inventory')`;
`RepairDetailStore.update/complete` → `invalidate('repairs','inventory')`;
purchase/write-off → `invalidate('inventory','analytics')`;
transfer actions → `invalidate('inventory')` (список перевозок обновляется локально
`TransfersStore.invalidate()`/refetch). Feature-страницы/сторы
могут читать `version(key)` и делать refetch; прямые импорты `features/*` запрещены.

#### `NotificationPollingService` — `core/services/notification-polling.service.ts`

```ts
@Injectable({ providedIn: 'root' })
export class NotificationPollingService {
  readonly unreadCount: Signal<number>;
  start(): void;
  stop(): void;
  refreshNow(): void;
  setCount(value: number): void;
  decrement(): void;
}
```

- интервал из `RuntimeConfigService` (default 45 000, clamp 30 000–60 000);
- `start()` идемпотентен; запускается только в `StaffShell` для staff;
- пауза при `document.hidden`, немедленный `refreshNow()` при `visibilitychange`;
- ошибки polling не показываются тостами; счётчик сохраняет последнее значение;
- `read`/`read-all` обновляют счётчик локально (`decrement`/`setCount(0)`);
- `logout`/`401` — `stop()`.

#### `ToastService` — `core/services/toast.service.ts`

```ts
@Injectable({ providedIn: 'root' })
export class ToastService {
  success(summary: string, detail?: string): void;
  info(summary: string, detail?: string): void;
  warn(summary: string, detail?: string): void;
  error(summary: string, detail?: string, code?: string): void;
}
```

`p-toast` справа сверху, 4–6 с, крестик; `error` добавляет код мелким текстом;
один тост на ошибку API + inline при `errors[]`.

#### `ConfirmService` — `core/services/confirm.service.ts`

```ts
export interface ConfirmOptions {
  header: string;
  message: string;
  acceptLabel?: string;
  rejectLabel?: string;
  destructive?: boolean;
}

@Injectable({ providedIn: 'root' })
export class ConfirmService {
  confirm(options: ConfirmOptions): Promise<boolean>;
}
```

Использует `p-confirmDialog`; destructive — `acceptButtonStyleClass="p-button-danger"`.
`window.confirm/alert/prompt` запрещены.

#### `PageTitleService` — `core/services/page-title.service.ts`

```ts
@Injectable({ providedIn: 'root' })
export class PageTitleService {
  set(section: string): void;   // → "<section> — Горный прокат"
  reset(): void;
}
```

`GpTitleStrategy extends TitleStrategy` добавляет суффикс «— Горный прокат» к route title.
Детальные страницы вызывают `PageTitleService.set('Бронь №' + id)` после загрузки.

#### `DateUtil` — `core/util/date.util.ts`

```ts
export class DateUtil {
  static todayIso(): string;                          // yyyy-MM-dd
  static monthStartIso(): string;                     // yyyy-MM-01
  static toApiDate(value: Date | string | null | undefined): string | null;
  static toApiDateTime(value: Date | string | null | undefined): string | null; // без Z
  static parseApiDateTime(value: string | null | undefined): Date | null;
  static addDays(value: Date, days: number): Date;
  static ceilHours(startIso: string, endIso: string): number;
}
```

`ceilHours` = `max(1, ceil((end - start)/1h))` — для предзаполнения `durationHours` (A-4).
`LocalDateTime` не конвертируется UTC→local; `Z` не добавляется.

#### `query.util.ts`

```ts
export type QueryValue = string | number | boolean | null | undefined;

export function compactParams(source: Record<string, QueryValue>): Record<string, string>;
export function parsePage(value: string | null, fallback?: number): number;
export function parsePageSize(value: string | null): 10 | 20 | 50;
export function parseOptionalInt(value: string | null): number | undefined;
export function parseOptionalBool(value: string | null): boolean | undefined;
```

#### `DownloadService` — `core/http/download.service.ts`

```ts
@Injectable({ providedIn: 'root' })
export class DownloadService {
  filenameFromDisposition(header: string | null, fallback: string): string;
  save(response: HttpResponse<Blob>, fallbackName: string): void;
}
```

Приоритет имени: `filename*=UTF-8''...` → `filename` → fallback
`report_<type>_<yyyyMMdd>.<csv|xlsx>`; после скачивания `URL.revokeObjectURL`.
Ошибка blob (`application/problem+json`) читается как текст и показывается тостом;
пустой файл не сохраняется.

---

## 5. Дизайн-система

### 5.1. `_tokens.scss` — единственный источник цветов/радиусов/теней

```scss
:root {
  /* Blue */
  --gp-blue-950: #041E3D;
  --gp-blue-900: #062B5B;
  --gp-blue-800: #0A3D7A;
  --gp-blue-700: #0B4F9C;
  --gp-blue-600: #1565C0;
  --gp-blue-500: #2F80D6;
  --gp-blue-300: #8FBCE8;
  --gp-blue-100: #DCEAF8;
  --gp-blue-50:  #F2F7FD;

  /* Surface / text */
  --gp-white: #FFFFFF;
  --gp-bg: #F5F8FC;
  --gp-border: #D7E2EF;
  --gp-border-strong: #B7C9DD;
  --gp-text: #10243A;
  --gp-text-secondary: #5B6B7C;
  --gp-text-muted: #8A97A6;

  /* Semantic */
  --gp-success: #1E7D46;
  --gp-success-bg: #E7F5EC;
  --gp-warning: #A86400;
  --gp-warning-bg: #FFF4E0;
  --gp-danger: #B3261E;
  --gp-danger-bg: #FDECEA;
  --gp-info: #1565C0;
  --gp-info-bg: #E8F1FB;
  --gp-focus: #2F80D6;

  /* Radius */
  --gp-radius-window: 0px;
  --gp-radius-control: 2px;
  --gp-radius-button: 4px;
  --gp-radius-badge: 2px;

  /* Typography */
  --gp-font-xs: 12px;
  --gp-font-sm: 14px;
  --gp-font-md: 16px;
  --gp-font-lg: 20px;
  --gp-font-xl: 24px;
  --gp-font-2xl: 32px;
  --gp-font-family: Inter, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
  --gp-font-mono: "JetBrains Mono", Consolas, "Courier New", monospace;

  /* Layout */
  --gp-container: 1440px;
  --gp-header-public: 64px;
  --gp-header-staff: 64px;
  --gp-sidebar: 240px;
  --gp-sidebar-small: 220px;
  --gp-page-pad: 24px;
  --gp-page-pad-mobile: 16px;

  /* Elevation */
  --gp-shadow-menu: 0 4px 16px rgba(16, 36, 58, 0.12);
  --gp-shadow-modal: 0 12px 32px rgba(16, 36, 58, 0.18);

  /* Status backgrounds (алиасы для бейджей) */
  --gp-status-success-bg: var(--gp-success-bg);
  --gp-status-info-bg: var(--gp-info-bg);
  --gp-status-warning-bg: var(--gp-warning-bg);
  --gp-status-danger-bg: var(--gp-danger-bg);
  --gp-status-muted-bg: #EEF2F6;
}
```

Правила:

- В компонентных SCSS запрещены hex-цвета; только `var(--gp-*)`. Исключение — `_tokens.scss`
  и прозрачности/тени из UI_GUIDELINES.
- Статусы всегда дублируются текстом; цвет — не единственный носитель.
- Радиусы: окна/карточки/диалоги/таблицы — `0`, кнопки — `4px`, поля — `2px`, бейджи — `2px`.
- Никаких градиентов, glassmorphism, 3D, тяжёлых теней, `!important` по компонентам.

### 5.2. SCSS-структура

| Файл | Содержимое |
|---|---|
| `styles/_layers.scss` | `@layer primeng, app;` — порядок слоёв |
| `styles/_tokens.scss` | все `--gp-*` (см. §5.1) |
| `styles/_base.scss` | reset, `html/body`, фон `--gp-bg`, `box-sizing`, focus-visible, `.gp-container`, `.gp-page`, `.gp-panel`, `.gp-actions`, `.gp-form-grid`, `.gp-mobile-only`, `.gp-desktop-only` |
| `styles/_typography.scss` | font stack, размеры, начертания, заголовки, `overflow-wrap:anywhere` для длинных ID |
| `styles/_layout.scss` | breakpoint-mixins `gp-mobile` (`≤599px`), `gp-tablet` (`600–899px`), `gp-small-desktop` (`900–1279px`), `gp-desktop` (`≥1280px`); сетка и отступы |
| `styles/_prime-overrides.scss` | только глобальные точечные правки (focus-ring, `p-table` header, `p-dialog` radius) через токены; без `!important` |
| `styles.scss` | `@use` слоёв/токенов/base/typography/layout/overrides; импорт PrimeIcons — в `angular.json` |

`body` — `background: var(--gp-bg); color: var(--gp-text); font-family: var(--gp-font-family);`.
Скролл страницы вертикальный; горизонтальный скролл всей страницы запрещён.
Таблицы могут скроллиться внутри панели.

### 5.3. `gp-preset.ts` — PrimeNG preset

```ts
import { definePreset } from '@primeng/themes';
import Aura from '@primeng/themes/aura';

export const GpPreset = definePreset(Aura, {
  semantic: {
    primary: {
      50: '#F2F7FD',
      100: '#DCEAF8',
      200: '#C7DCF3',
      300: '#8FBCE8',
      400: '#5AA0E0',
      500: '#2F80D6',
      600: '#1565C0',
      700: '#0B4F9C',
      800: '#0A3D7A',
      900: '#062B5B',
      950: '#041E3D'
    },
    colorScheme: {
      light: {
        primary: {
          color: '{primary.600}',
          inverseColor: '#FFFFFF',
          hoverColor: '{primary.500}',
          activeColor: '{primary.700}'
        },
        highlight: {
          background: '{primary.50}',
          focusBackground: '{primary.100}',
          color: '{primary.700}',
          focusColor: '{primary.800}'
        },
        surface: {
          0: '#FFFFFF',
          50: '#F5F8FC',
          100: '#F2F7FD',
          200: '#D7E2EF',
          300: '#B7C9DD',
          400: '#8A97A6',
          500: '#5B6B7C',
          600: '#10243A'
        },
        text: {
          color: '#10243A',
          mutedColor: '#5B6B7C'
        },
        focusRing: {
          color: '#2F80D6',
          ringColor: 'rgba(47, 128, 214, 0.25)',
          ringWidth: '2px',
          ringOffset: '0px'
        },
        formField: {
          background: '#FFFFFF',
          borderColor: '#D7E2EF',
          hoverBorderColor: '#B7C9DD',
          focusBorderColor: '#1565C0',
          invalidBorderColor: '#B3261E',
          color: '#10243A',
          placeholderColor: '#8A97A6',
          paddingX: '0.75rem',
          paddingY: '0.5rem',
          borderRadius: '2px'
        }
      }
    }
  },
  components: {
    button: {
      root: {
        borderRadius: '4px',
        paddingX: '1rem',
        paddingY: '0.625rem',
        label: { fontWeight: '500' }
      }
    },
    dialog: {
      root: {
        borderRadius: '0px',
        shadow: '0 12px 32px rgba(16, 36, 58, 0.18)'
      },
      header: { padding: '1rem 1.25rem' },
      content: { padding: '1.25rem' },
      footer: { padding: '1rem 1.25rem' }
    },
    confirmdialog: {
      root: { borderRadius: '0px' }
    },
    datatable: {
      root: { borderRadius: '0px' },
      header: {
        background: '#F2F7FD',
        color: '#062B5B',
        borderColor: '#D7E2EF'
      },
      headerCell: {
        background: '#F2F7FD',
        color: '#062B5B',
        borderColor: '#D7E2EF'
      },
      bodyCell: { borderColor: '#D7E2EF' },
      row: {
        hoverBackground: '#F2F7FD',
        selectedBackground: '#DCEAF8'
      }
    },
    inputtext: { root: { borderRadius: '2px' } },
    textarea: { root: { borderRadius: '2px' } },
    select: { root: { borderRadius: '2px' } },
    inputnumber: { root: { borderRadius: '2px' } },
    datepicker: { root: { borderRadius: '2px' } },
    password: { root: { borderRadius: '2px' } },
    card: { root: { borderRadius: '0px' } },
    panel: { root: { borderRadius: '0px' } },
    badge: { root: { borderRadius: '2px' } },
    tag: { root: { borderRadius: '2px' } },
    toast: { root: { borderRadius: '0px' } }
  }
});
```

Проверено по `@primeuix/themes@2.0.2` types: `datatable.root` в 21.0.4 **не содержит**
`borderRadius` (только `transitionDuration`/`borderColor`). Поэтому `root.borderRadius: '0px'`
оставлен как defensive-токен, а фактический радиус таблицы задаётся в
`styles/_prime-overrides.scss`: `.p-datatable { border-radius: var(--gp-radius-window); }`
(без `!important`). `card.root`, `panel.root`, `badge.root`, `tag.root` поддерживают
`borderRadius` и переопределены в preset.

`providePrimeNG` (в `app.config.ts`):

```ts
providePrimeNG({
  theme: {
    preset: GpPreset,
    options: {
      darkModeSelector: false,
      cssLayer: { name: 'primeng', order: 'primeng app' }
    }
  },
  ripple: false,
  translation: PRIME_RU
})
```

Проверено по `primeng@21.1.10/types/primeng-config.d.ts`: `PrimeNGConfigType.translation?: Translation`
поддерживается; `providePrimeNG({ translation })` валиден. Fallback `PrimeNG.setTranslation`
не нужен.

Русская локализация PrimeNG — `core/i18n/prime-ru.ts`: `firstDayOfWeek: 1`,
`dateFormat: 'dd.mm.yy'`, русские `dayNames`, `monthNames`, `today: 'Сегодня'`,
`clear: 'Очистить'`, `weekHeader: 'Нед'`. Только светлая тема; dark mode отключён.

`app.config.ts` (полный набор провайдеров):

```ts
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes,
      withComponentInputBinding(),
      withInMemoryScrolling({ scrollPositionRestoration: 'top', anchorScrolling: 'enabled' }),
      withRouterConfig({ onSameUrlNavigation: 'ignore' })
    ),
    provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
    providePrimeNG({
      theme: {
        preset: GpPreset,
        options: { darkModeSelector: false, cssLayer: { name: 'primeng', order: 'primeng app' } }
      },
      ripple: false,
      translation: PRIME_RU
    }),
    provideAppInitializer(() => inject(RuntimeConfigService).load()),
    { provide: API_BASE_URL, useFactory: (c: RuntimeConfigService) => c.apiBaseUrl(), deps: [RuntimeConfigService] },
    { provide: LOCALE_ID, useValue: 'ru-RU' },
    MessageService,
    ConfirmationService,
    { provide: TitleStrategy, useClass: GpTitleStrategy }
  ]
};
```

`main.ts`: `registerLocaleData(localeRu); bootstrapApplication(AppShell, appConfig)`.
`provideAnimationsAsync`/`provideNoopAnimations` не добавляются.

### 5.4. Общие компоненты (`shared/ui`)

| Компонент | Публичный контракт | Поведение |
|---|---|---|
| `PageHeader` (`gp-page-header`) | `title = input.required<string>()`; `subtitle = input<string \| null>(null)`; `breadcrumbs = input<Breadcrumb[]>([])`; `Breadcrumb { label: string; routerLink?: string \| any[] }` | заголовок `24px/600`, крошки, слот действий (`ng-content`) |
| `StatusBadge` (`gp-status-badge`) | `value = input.required<string \| null \| undefined>()`; `group = input.required<EnumGroup>()` | русская подпись через `EnumLabelPipe`; класс severity по `ENUM_SEVERITY`; `null` → «—» |
| `EmptyState` (`gp-empty-state`) | `icon = input('pi-inbox')`; `title = input.required<string>()`; `description = input<string \| null>(null)`; `actionLabel = input<string \| null>(null)`; `action = output<void>()` | иконка 32 px, текст, CTA; по центру панели |
| `ErrorPanel` (`gp-error-panel`) | `problem = input.required<ApiProblem>()`; `retry = output<void>()`; `backLabel = input<string \| null>(null)`; `back = output<void>()` | сообщение + `detail` + код мелким текстом; «Повторить» |
| `LoadingSkeleton` (`gp-loading-skeleton`) | `rows = input(5)`; `variant = input<'table'\|'cards'\|'text'>('table')` | skeleton-строки/карточки, не пустой экран |
| `BrandLogo` (`gp-brand-logo`) | `size = input<'sm'\|'md'>('md')` | inline-SVG горы + текст «Горный прокат»; без фото |
| `SearchInput` (`gp-search-input`) | `value = input('')`; `placeholder = input('Поиск')`; `debounceMs = input(300)`; `searchChange = output<string>()` | debounce 300 мс; не отправляет запрос на каждый символ |
| `DataTable` (`gp-data-table`) | `value = input.required<readonly unknown[]>()`; `loading = input(false)`; `totalRecords = input(0)`; `rows = input(20)`; `first = input(0)`; `lazy = input(true)`; `emptyMessage = input('Пока нет данных')`; `pageChange = output<{page:number;size:number}>()`; `sortChange = output<{field:string;order:'asc'\|'desc'}>()`; `rowClick = output<unknown>()` | `p-table` lazy, пагинатор «Показано 1–20 из N», размеры 10/20/50, skeleton, empty; на mobile — карточки/скролл |
| `ChartCard` (`gp-chart-card`) | `title = input.required<string>()`; `type = input.required<'bar'\|'line'\|'pie'>()`; `data = input.required<ChartData>()`; `options = input<ChartOptions>()`; `columns = input<Array<{field:string;header:string}>>([])`; `rows = input<readonly Record<string, unknown>[]>([])` | `p-chart` 2D + обязательная текстовая таблица-дубль под графиком; палитра из UI_GUIDELINES |
| `BookingDialog` (`gp-booking-dialog`) | `inventoryId = input.required<number>()`; `start = input<string \| null>(null)`; `end = input<string \| null>(null)`; `visible = input(false)`; `visibleChange = output<boolean>()`; `created = output<Booking>()` | shared-диалог; инжектит только `BookingApi`, `SessionService`, `ToastService`, `ErrorMapper`; не импортирует feature-файлы; используется M3 `search-results` |
| `DialogShell` (`gp-dialog-shell`) | `header = input.required<string>()`; `visible = input.required<boolean>()`; `visibleChange = output<boolean>()`; `width = input('480px')`; `showFooter = input(true)` | обёртка `p-dialog`: `[style]="{ width: isMobile() ? '100%' : width(), maxWidth: isMobile() ? '100%' : 'calc(100vw - 32px)' }"`, `[breakpoints]="{ '599px': '100vw' }"`, `[position]="isMobile() ? 'bottom' : 'center'"`, `styleClass="gp-dialog"`; на `≤599px` — bottom sheet (`.gp-dialog` без радиусов, `inset-inline:0`, `bottom:0`) |

Все `p-dialog` в feature-файлах оборачиваются в `DialogShell`; прямые `p-dialog` в
компонентах-страницах запрещены. `DialogShell` использует `BreakpointObserver` (Angular CDK)
для переключения `position`/`style`; это единственное место, где задаётся ширина диалога.

`ListState`/`PagedListState` — `core/state/list-state.ts`:

```ts
export interface ListState<T> {
  readonly items: Signal<readonly T[]>;
  readonly total: Signal<number>;
  readonly loading: Signal<boolean>;
  readonly error: Signal<ApiProblem | null>;
}

export interface PagedListState<T, Q extends PageQuery> extends ListState<T> {
  readonly query: Signal<Q>;
  load(patch?: Partial<Q>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<Q>): void; // сбрасывает page=0
}

export function createPagedListState<T, Q extends PageQuery>(
  loader: (query: Q) => Observable<Page<T>>,
  initialQuery: Q
): PagedListState<T, Q>;
```

`createPagedListState` — единственный генератор list-состояния; feature-хранилища
оборачивают его и добавляют мутации. `load` игнорирует устаревшие ответы (request sequence),
`loading` false в `finalize`, `error` — `ApiProblem`.

### 5.5. Layouts

#### `PublicShell` — `layout/public-shell/*`

- Высота шапки 64 px; логотип-текст; навигация «Поиск», «Мои брони» (`CLIENT`),
  «Мои аренды» (`CLIENT`); справа «Войти»/«Зарегистрироваться» или имя + меню
  (профиль, выход). Для staff — дополнительно «В служебную часть» → `/app`.
- Mobile `≤899px`: гамбургер, выезжающее меню слева (`p-drawer`), те же пункты;
  закрытие по Escape/клику; активный пункт подсвечен.
- Контент — `.gp-container` max-width 1440, padding 24/16.
- Не содержит бизнес-логики; только `SessionService`/`AuthService`/`Router`.

#### `StaffShell` — `layout/staff-shell/*`

- Сайдбар 240 px (`900–1279` — 220 px; `≤899` — drawer): «Обзор», «Брони», «Аренды»,
  «Инвентарь», «Ремонт», «Перевозки», «Уведомления»; для `MANAGER` — «Аналитика»
  (дашборд, отчёты, прогноз, рекомендации) и «Справочники» (сотрудники, точки, типы,
  пункты ремонта).
- Активный пункт: фон `--gp-blue-100`, текст `--gp-blue-900`, левая полоса 3 px
  `--gp-blue-600`, без скруглений.
- Topbar 56–64 px: название раздела/крошки, `spotAddress` сотрудника, `NotificationBell`,
  меню пользователя.
- `NotificationBell` — `p-badge` с `unreadCount`; при `0` скрыт; `aria-label="Уведомления"`.
- `StaffShell.ngOnInit` → `NotificationPollingService.start()`; `ngOnDestroy` → `stop()`.
- `MANAGER` видит всё; `EMPLOYEE` не видит manager-only пунктов.
- Контент — `.gp-container`, панели/таблицы.

#### Root `AppShell` — `src/app/app.ts`

Класс `AppShell` (selector `gp-root`), standalone, импортирует `RouterOutlet`, `ToastModule`,
`ConfirmDialogModule`. Шаблон:

```html
@if (session.status() === 'restoring') {
  <div class="gp-boot-overlay" aria-live="polite">Загрузка…</div>
}
<p-toast position="top-right" />
<p-confirmDialog />
<router-outlet />
```

Глобальный оверлей — только restore; ошибки — в панелях.

---

## 6. Маршрутизация

### 6.1. Таблица маршрутов (точный порядок)

`app.routes.ts`:

```ts
export const routes: Routes = [
  {
    path: '',
    component: PublicShell,
    children: [
      { path: '', loadComponent: () => import('./features/public/landing/landing-page').then(m => m.LandingPage), title: 'Главная' },
      { path: 'spots', loadComponent: () => import('./features/public/spots/spot-list-page').then(m => m.SpotListPage), title: 'Точки проката' },
      { path: 'spots/:id', loadComponent: () => import('./features/public/spots/spot-detail-page').then(m => m.SpotDetailPage), title: 'Точка проката' },
      { path: 'types', loadComponent: () => import('./features/public/types/type-list-page').then(m => m.TypeListPage), title: 'Типы инвентаря' },
      { path: 'search', loadComponent: () => import('./features/public/search/search-page').then(m => m.SearchPage), title: 'Поиск инвентаря' },
      { path: 'login', canActivate: [guestGuard], loadComponent: () => import('./features/auth/login-page/login-page').then(m => m.LoginPage), title: 'Вход' },
      { path: 'register', canActivate: [guestGuard], loadComponent: () => import('./features/auth/register-page/register-page').then(m => m.RegisterPage), title: 'Регистрация' },
      { path: 'my/bookings', canActivate: [authGuard, roleGuard(['CLIENT'])], loadComponent: () => import('./features/client/bookings/my-bookings-page').then(m => m.MyBookingsPage), title: 'Мои брони' },
      { path: 'my/bookings/:id', canActivate: [authGuard, roleGuard(['CLIENT'])], loadComponent: () => import('./features/client/bookings/my-booking-detail-page').then(m => m.MyBookingDetailPage), title: 'Бронь' },
      { path: 'my/rents', canActivate: [authGuard, roleGuard(['CLIENT'])], loadComponent: () => import('./features/client/rents/my-rents-page').then(m => m.MyRentsPage), title: 'Мои аренды' },
      { path: 'my/rents/:id', canActivate: [authGuard, roleGuard(['CLIENT'])], loadComponent: () => import('./features/client/rents/my-rent-detail-page').then(m => m.MyRentDetailPage), title: 'Аренда' },
      { path: 'profile', canActivate: [authGuard], loadComponent: () => import('./features/auth/profile/profile-page').then(m => m.ProfilePage), title: 'Профиль' },
      { path: 'forbidden', loadComponent: () => import('./shared/pages/forbidden-page/forbidden-page').then(m => m.ForbiddenPage), title: 'Недостаточно прав' }
    ]
  },
  {
    path: 'app',
    component: StaffShell,
    canActivate: [authGuard, roleGuard(['EMPLOYEE', 'MANAGER'])],
    children: [
      { path: '', loadComponent: () => import('./features/staff/overview/overview-page').then(m => m.OverviewPage), title: 'Обзор' },
      { path: 'bookings', loadComponent: () => import('./features/staff/bookings/staff-bookings-page').then(m => m.StaffBookingsPage), title: 'Брони точки' },
      { path: 'bookings/:id', loadComponent: () => import('./features/staff/bookings/staff-booking-detail-page').then(m => m.StaffBookingDetailPage), title: 'Бронь' },
      { path: 'rents', loadComponent: () => import('./features/staff/rents/staff-rents-page').then(m => m.StaffRentsPage), title: 'Аренды точки' },
      { path: 'rents/:id', loadComponent: () => import('./features/staff/rents/staff-rent-detail-page').then(m => m.StaffRentDetailPage), title: 'Аренда' },
      { path: 'inventory', loadComponent: () => import('./features/staff/inventory/inventory-list-page').then(m => m.InventoryListPage), title: 'Инвентарь' },
      // ВАЖНО: статический сегмент ДО параметризованного
      { path: 'inventory/attention', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/inventory/inventory-attention-page').then(m => m.InventoryAttentionPage), title: 'Требует внимания' },
      { path: 'inventory/:id', loadComponent: () => import('./features/staff/inventory/inventory-detail-page').then(m => m.InventoryDetailPage), title: 'Инвентарь' },
      { path: 'repairs', loadComponent: () => import('./features/staff/repairs/repairs-list-page').then(m => m.RepairsListPage), title: 'Ремонт' },
      { path: 'repairs/:id', loadComponent: () => import('./features/staff/repairs/repair-detail-page').then(m => m.RepairDetailPage), title: 'Заявка на ремонт' },
      { path: 'transfers', loadComponent: () => import('./features/staff/transfers/transfers-list-page').then(m => m.TransfersListPage), title: 'Перевозки' },
      // ВАЖНО: статический сегмент ДО параметризованного
      { path: 'transfers/new', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/transfers/transfer-create-page').then(m => m.TransferCreatePage), title: 'Новая перевозка' },
      { path: 'transfers/:id', loadComponent: () => import('./features/staff/transfers/transfer-detail-page').then(m => m.TransferDetailPage), title: 'Перевозка' },
      { path: 'notifications', loadComponent: () => import('./features/staff/notifications/notifications-page').then(m => m.NotificationsPage), title: 'Уведомления' },
      { path: 'analytics', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/analytics/analytics-dashboard-page').then(m => m.AnalyticsDashboardPage), title: 'Аналитика' },
      { path: 'analytics/reports', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/analytics/reports-page').then(m => m.ReportsPage), title: 'Отчёты' },
      { path: 'analytics/forecast', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/analytics/forecast-page').then(m => m.ForecastPage), title: 'Прогноз спроса' },
      { path: 'analytics/transfers', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/analytics/transfer-advice-page').then(m => m.TransferAdvicePage), title: 'Рекомендации по перевозкам' },
      { path: 'admin/employees', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/admin/employees-page').then(m => m.EmployeesPage), title: 'Сотрудники' },
      { path: 'admin/spots', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/admin/spots-page').then(m => m.SpotsPage), title: 'Точки проката' },
      { path: 'admin/types', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/admin/types-page').then(m => m.TypesPage), title: 'Типы инвентаря' },
      { path: 'admin/repair-centers', canActivate: [roleGuard(['MANAGER'])], loadComponent: () => import('./features/staff/admin/repair-centers-page').then(m => m.RepairCentersPage), title: 'Пункты ремонта' },
      { path: '**', loadComponent: () => import('./shared/pages/not-found-page/not-found-page').then(m => m.NotFoundPage), title: 'Страница не найдена' }
    ]
  },
  { path: '**', loadComponent: () => import('./shared/pages/not-found-page/not-found-page').then(m => m.NotFoundPage), title: 'Страница не найдена' }
];
```

Критично: `/app/inventory/attention` объявлен **до** `/app/inventory/:id`;
`/app/transfers/new` — **до** `/app/transfers/:id`. Нарушение порядка = статический
маршрут перехватывается параметром. Это проверяется `app.routes.spec.ts`.

**Почему в `PublicShell` нет `**`.** Дочерний `path: '**'` внутри `PublicShell` матчит
любой URL, включая `/app/**`, и перехватывает его раньше маршрута `app` (Angular выбирает
первый подходящий маршрут, а `PublicShell` объявлен первым). Поэтому wildcard `**`
существует **ровно один** — на верхнем уровне, **после** маршрута `app`. Внутри
`StaffShell` допускается только `**` для неизвестных `/app/...`; публичного wildcard нет.
`/forbidden` — обычный дочерний маршрут `PublicShell`.

**§6.1 — финальная цель, а не deliverable одного модуля.** Маршруты добавляются
инкрементально; каждый модуль оставляет build-green только с существующими файлами.

| Маршрут | Кто добавляет/заменяет | Компонент к концу модуля |
|---|---|---|
| `/` | M1 placeholder → M3 | `HomePlaceholder` → `LandingPage` |
| `/spots`, `/spots/:id`, `/types`, `/search` | M3 | `SpotListPage`, `SpotDetailPage`, `TypeListPage`, `SearchPage` |
| `/login`, `/register`, `/profile` | M2 | `LoginPage`, `RegisterPage`, `ProfilePage` |
| `/my/bookings`, `/my/bookings/:id`, `/my/rents`, `/my/rents/:id` | M4 | `MyBookingsPage`, `MyBookingDetailPage`, `MyRentsPage`, `MyRentDetailPage` |
| `/app` | M1 placeholder → M5 | `OverviewPlaceholder` → `OverviewPage` |
| `/app/bookings`, `/app/bookings/:id`, `/app/rents`, `/app/rents/:id` | M5 | `StaffBookingsPage`, `StaffBookingDetailPage`, `StaffRentsPage`, `StaffRentDetailPage` |
| `/app/inventory`, `/app/inventory/attention`, `/app/inventory/:id` | M6 | `InventoryListPage`, `InventoryAttentionPage`, `InventoryDetailPage` |
| `/app/repairs`, `/app/repairs/:id` | M7 | `RepairsListPage`, `RepairDetailPage` |
| `/app/transfers`, `/app/transfers/new`, `/app/transfers/:id` | M8 | `TransfersListPage`, `TransferCreatePage`, `TransferDetailPage` |
| `/app/notifications` | M9 | `NotificationsPage` |
| `/app/analytics`, `/app/analytics/reports`, `/app/analytics/forecast`, `/app/analytics/transfers` | M10 | `AnalyticsDashboardPage`, `ReportsPage`, `ForecastPage`, `TransferAdvicePage` |
| `/app/admin/employees`, `/spots`, `/types`, `/repair-centers` | M11 | `EmployeesPage`, `SpotsPage`, `TypesPage`, `RepairCentersPage` |
| `/forbidden`, верхний `**` | M1 | `ForbiddenPage`, `NotFoundPage` |

`app.routes.spec.ts` (test-designer) обязан проверять:
- `/app` → `StaffShell`, **не** `NotFoundPage`;
- `/app/analytics` под `EMPLOYEE` → `ForbiddenPage` (или guard-redirect на `/forbidden`),
  **не** `NotFoundPage`;
- `/app/inventory/attention` матчится раньше `/app/inventory/:id`;
- `/app/transfers/new` матчится раньше `/app/transfers/:id`;
- верхний `**` отдаёт `NotFoundPage` для неизвестного URL.

### 6.2. Query-контракт (URL)

| Экран | Параметры | Примечание |
|---|---|---|
| `/search` | `spotId`, `typeId`, `size`, `start`, `end` | `start/end` — `yyyy-MM-ddTHH:mm:ss`; `size` — размер предмета |
| `/app/bookings` | `page`, `size`, `spotId`, `dateFrom`, `dateTo`, `status` | `spotId` — только MANAGER; `status` — `UPCOMING\|ACTIVE\|FINISHED` |
| `/app/rents` | `page`, `size`, `spotId`, `state` | `spotId` — только MANAGER; `state` — `ACTIVE\|COMPLETED\|OVERDUE` |
| `/app/inventory` | `page`, `size`, `sort`, `spotId`, `typeId`, `itemSize`, `state`, `condition`, `search` | `sort=field,asc\|desc`; `itemSize` — размер предмета |
| `/app/inventory/attention` | `spotId` | без пагинации |
| `/app/repairs` | `page`, `size`, `status`, `spotId` | `spotId` — только MANAGER |
| `/app/transfers` | `page`, `size`, `status`, `senderSpotId`, `recipientSpotId` | фильтры точек — MANAGER |
| `/app/notifications` | `page`, `size`, `unreadOnly` | `unreadOnly=true` |
| `/my/bookings` | `page`, `size`, `status` | |
| `/my/rents` | `page`, `size`, `state` | |
| `/app/admin/employees` | `page`, `size`, `position`, `spotId`, `search` | `sort` не отправляется |
| `/app/analytics*` | `from`, `to`, `spotId`; отчёты — `type`, `typeId`; экспорт — `format`; рекомендации — `horizonDays` | `from/to` — `yyyy-MM-dd`; `format` — `CSV\|XLSX`; `horizonDays` 1–30 |

Правила: параметры синхронизируются с URL (`replaceUrl: true` при фильтрах); ссылка
воспроизводима; изменение фильтра сбрасывает `page=0`; `size` — 10/20/50; пустые
значения в query не отправляются; `size` в `/search` — размер предмета, в списках — страница.

**Prefill перевозки.** `/app/transfers/new` принимает query-параметры
`senderSpotId`, `recipientSpotId`, optional `inventoryIds` (comma-separated, например
`inventoryIds=12,15`). `TransferCreatePage` читает их через `ActivatedRoute.snapshot.queryParamMap`
и валидирует (`inventoryIds` — только числа, дубликаты отбрасываются). Переход из
`/app/analytics/transfers` передаёт только две точки; `inventoryIds` не передаётся —
подбор предметов вручную. Router state как альтернатива не используется (ссылка должна
быть воспроизводима).

### 6.3. Заголовок, скролл, отсутствие reload

- `provideRouter(routes, withComponentInputBinding(), withInMemoryScrolling({ scrollPositionRestoration: 'top', anchorScrolling: 'enabled' }), withRouterConfig({ onSameUrlNavigation: 'ignore' }))`.
- `GpTitleStrategy` → `document.title = "<route title> — Горный прокат"`.
- Детальные страницы после загрузки: `PageTitleService.set('Бронь №' + id)`.
- Переходы только Router; `window.location.reload()`/`href` внутри SPA запрещены.
- 403/404 внутри раздела — на уровне страницы/панели; глобальный редирект — только
  для сценариев §3.3 Requirements.

---

## 7. Матрица использования API (71 endpoint)

Роли: **П** — публично, **К** — CLIENT, **С** — EMPLOYEE (включая MANAGER), **М** — MANAGER.
`—` в query/body — параметров нет.

### 7.1. Auth (5)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 1 | POST | `/auth/client/register` | П | `ClientRegisterRequest` | `201 TokenResponse` | `/register` |
| 2 | POST | `/auth/login` | П | `LoginRequest` | `200 TokenResponse` | `/login` |
| 3 | POST | `/auth/refresh` | П | `RefreshRequest` | `200 TokenResponse` | bootstrap, interceptor |
| 4 | POST | `/auth/logout` | auth | `RefreshRequest` | `204` | меню, `/profile` |
| 5 | GET | `/auth/me` | auth | — | `200 User` | bootstrap, `/profile` |

### 7.2. Справочники и каталог (16)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 6 | GET | `/spots` | П | — | `Spot[]` | `/`, `/spots`, формы |
| 7 | GET | `/spots/{id}` | П | — | `Spot` | `/spots/:id` |
| 8 | POST | `/spots` | М | `SpotRequest` | `201 Spot` | `/app/admin/spots` |
| 9 | PATCH | `/spots/{id}` | М | `SpotRequest` | `Spot` | `/app/admin/spots` |
| 10 | DELETE | `/spots/{id}` | М | — | `204` | `/app/admin/spots` |
| 11 | GET | `/inventory-types` | П | — | `InventoryType[]` | `/`, `/types`, формы |
| 12 | POST | `/inventory-types` | М | `InventoryTypeRequest` | `201 InventoryType` | `/app/admin/types` |
| 13 | PATCH | `/inventory-types/{id}` | М | `InventoryTypeRequest` | `InventoryType` | `/app/admin/types` |
| 14 | DELETE | `/inventory-types/{id}` | М | — | `204` | `/app/admin/types` |
| 15 | GET | `/repair-centers` | С | — | `RepairCenter[]` | `/app/admin/repair-centers`, форма повреждения |
| 16 | POST | `/repair-centers` | М | `RepairCenterRequest` | `201 RepairCenter` | `/app/admin/repair-centers` |
| 17 | PATCH | `/repair-centers/{id}` | М | `RepairCenterRequest` | `RepairCenter` | `/app/admin/repair-centers` |
| 18 | DELETE | `/repair-centers/{id}` | М | — | `204` | `/app/admin/repair-centers` |
| 19 | GET | `/stock-summary` | П | `spotId?` | `StockSummaryItem[]` | `/`, `/spots`, `/spots/:id` |
| 20 | GET | `/spots/{spotId}/availability` | П | `typeId,size,start,end` (required) | `AvailabilityItem[]` | `/search` |
| 21 | GET | `/spots/{spotId}/sizes` | П | `typeId` | `number[]` | `/search` |

### 7.3. Сотрудники (6)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 22 | GET | `/employees` | М | `page,size,position,spotId,search` | `Page<Employee>` | `/app/admin/employees`, уведомления |
| 23 | POST | `/employees` | М | `EmployeeCreateRequest` | `201 Employee` | `/app/admin/employees` |
| 24 | GET | `/employees/{id}` | М | — | `Employee` | карточка/диалог |
| 25 | PATCH | `/employees/{id}` | М | `EmployeeUpdateRequest` | `Employee` | `/app/admin/employees` |
| 26 | DELETE | `/employees/{id}` | М | — | `204` | `/app/admin/employees` |
| 27 | POST | `/employees/{id}/reset-password` | М | `ResetPasswordRequest` | `204` | `/app/admin/employees` |

`sort` не отправляется (A-6).

### 7.4. Инвентарь (9)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 28 | GET | `/inventory` | С | `page,size,sort,spotId,typeId,itemSize,state,condition,search` | `Page<InventoryItem>` | `/app/inventory`, выбор предметов |
| 29 | GET | `/inventory/{id}` | С | — | `InventoryItem` | `/app/inventory/:id` |
| 30 | GET | `/inventory/{id}/history` | С | — | `HistoryEntry[]` | `/app/inventory/:id` |
| 31 | POST | `/inventory/purchases` | М | `PurchaseRequest` | `201 PurchaseResponse` | `/app/inventory` (закупка) |
| 32 | POST | `/inventory/{id}/write-off` | М | `WriteOffRequest` | `204` | `/app/inventory/:id` |
| 33 | PUT | `/inventory/{id}/pricing` | М | `PricingRequest` | `204` | `/app/inventory/:id` |
| 34 | POST | `/inventory/{id}/damage` | С | `DamageRequest` | `201 RepairRequest` | `/app/inventory/:id` |
| 35 | GET | `/inventory/{id}/repair-recommendation` | М | — | `RepairRecommendation` | `/app/inventory/:id` |
| 36 | GET | `/inventory/attention` | М | `spotId?` | `AttentionItem[]` | `/app/inventory/attention` |

### 7.5. Брони (5)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 37 | POST | `/bookings` | К | `BookingCreateRequest` | `201 Booking` | `/search` (диалог) |
| 38 | GET | `/bookings` | С | `page,size,spotId,dateFrom,dateTo,status` | `Page<Booking>` | `/app/bookings`, `/app` |
| 39 | GET | `/bookings/my` | К | `page,size,status` | `Page<Booking>` | `/my/bookings` |
| 40 | GET | `/bookings/{id}` | К/С | — | `Booking` | `/my/bookings/:id`, `/app/bookings/:id` |
| 41 | DELETE | `/bookings/{id}` | К/С | — | `204` | карточки брони |

`clientId` не передаётся; `spotId` — только MANAGER.

### 7.6. Аренды (5)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 42 | POST | `/rents` | С | `RentCreateRequest` | `201 Rent` | `/app/bookings/:id` (диалог) |
| 43 | GET | `/rents` | С | `page,size,spotId,state` | `Page<Rent>` | `/app/rents`, `/app` |
| 44 | GET | `/rents/my` | К | `page,size,state` | `Page<Rent>` | `/my/rents` |
| 45 | GET | `/rents/{id}` | К/С | — | `Rent` | `/my/rents/:id`, `/app/rents/:id` |
| 46 | POST | `/rents/{id}/return` | С | `ReturnRequest` | `200 ReturnResponse` | `/app/rents/:id` |

`clientId` не передаётся; `spotId` — только MANAGER.

### 7.7. Ремонт (4)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 47 | GET | `/repair-requests` | С | `page,size,status,spotId` | `Page<RepairRequest>` | `/app/repairs`, `/app` |
| 48 | GET | `/repair-requests/{id}` | С | — | `RepairRequest` | `/app/repairs/:id` |
| 49 | PATCH | `/repair-requests/{id}` | М/С | `RepairUpdateRequest` | `RepairRequest` | `/app/repairs/:id` |
| 50 | POST | `/repair-requests/{id}/complete` | С | — | `RepairRequest` | `/app/repairs/:id` |

`sort` не отправляется; `spotId` — только MANAGER.

### 7.8. Перевозки (8)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 51 | GET | `/transfers` | С | `page,size,status,senderSpotId,recipientSpotId` | `Page<Transfer>` | `/app/transfers` |
| 52 | POST | `/transfers` | М | `TransferCreateRequest` | `201 Transfer` | `/app/transfers/new` |
| 53 | GET | `/transfers/{id}` | С | — | `Transfer` | `/app/transfers/:id` |
| 54 | POST | `/transfers/{id}/inventory` | С | `TransferItemsRequest` | `200 Transfer` | `/app/transfers/:id` |
| 55 | DELETE | `/transfers/{id}/inventory/{inventoryId}` | С | — | `200 Transfer` | `/app/transfers/:id` |
| 56 | POST | `/transfers/{id}/ship` | С | — | `200 Transfer` | `/app/transfers/:id` |
| 57 | POST | `/transfers/{id}/deliver` | С | — | `200 Transfer` | `/app/transfers/:id` |
| 58 | POST | `/transfers/{id}/cancel` | М | — | `200 Transfer` | `/app/transfers/:id` |

### 7.9. Аналитика (8)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 59 | GET | `/analytics/dashboard` | М | `from,to,spotId` | `Dashboard` | `/app/analytics` |
| 60 | GET | `/analytics/financial` | М | `from,to,spotId` | `FinancialReport` | `/app/analytics` (вкладка) |
| 61 | GET | `/analytics/inventory` | М | `from,to,spotId,typeId` | `InventoryReport` | `/app/analytics` (вкладка) |
| 62 | GET | `/analytics/reports` | М | `type,from,to,spotId,typeId` | `ReportResponse` | `/app/analytics/reports` |
| 63 | GET | `/analytics/reports/export` | М | `type,format,from,to,spotId` | `text/csv` / `xlsx` (blob) | `/app/analytics/reports` |
| 64 | GET | `/analytics/forecast` | М | `from,to,spotId` | `ForecastItem[]` | `/app/analytics/forecast` |
| 65 | POST | `/analytics/forecast/refresh` | М | — | `204` | `/app/analytics/forecast` |
| 66 | GET | `/analytics/transfer-advice` | М | `horizonDays` | `TransferAdvice[]` | `/app/analytics/transfers` |

### 7.10. Уведомления (5)

| # | Метод | Путь | Роль | Query/тело | Ответ | Экран |
|---|---|---|---|---|---|---|
| 67 | GET | `/notifications` | С | `page,size,unreadOnly` | `Page<Notification>` | `/app/notifications` |
| 68 | GET | `/notifications/unread-count` | С | — | `UnreadCount` | shell (badge) |
| 69 | POST | `/notifications/{id}/read` | С | — | `204` | `/app/notifications` |
| 70 | POST | `/notifications/read-all` | С | — | `204` | `/app/notifications` |
| 71 | POST | `/notifications` | М | `NotificationCreateRequest` | `201 Notification` | `/app/notifications` (диалог) |

### 7.11. Проверка покрытия FR → модуль

| FR | Модуль | FR | Модуль |
|---|---|---|---|
| AUTH-01…06 | M2 | INV-01…07 | M6 |
| SHELL-01,02,04 | M2 | INV-08,09 | M7 |
| SHELL-03 | M9 | REP-01…04 | M7 |
| CAT-01…05 | M3 | TRF-01…09 | M8 |
| SRCH-01…03 | M3 | NTF-01…03 | M9 |
| BKG-01 | M3 | BKG-02…04 | M4 |
| ANL-01…07 | M10 | — | — |
| CRNT-01,02 | M4 | ADM-01…08 | M11 |
| EBKG-01…04 | M5 | UISYS-01…04,09,10 | M1 |
| ERNT-01…04 | M5 | UISYS-05…08,11,12 | M12 (сквозная проверка) |

Полная таблица «FR → файлы → endpoints → тесты» — §13.1.

---

## 8. Модули реализации

Порядок: **M0 → M1 → M2 → M3 → M4 → M5 → M6 → M7 → M8 → M9 → M10 → M11 → M12**.
M3/M4 можно вести параллельно M5–M7 после стабилизации M2, но M3 должен быть завершён
до приёмки M4/M5 (shared `BookingDialog`/booking DTO), а M4 — до M5 (клиентские списки).
Каждый модуль оставляет `build`/`lint`/`test` зелёными.

### M1 — Foundation (core, DTO, HTTP, дизайн-система, минимальный каркас)

**Цель:** создать фундамент и минимальный каркас, который собирается **только с файлами M1**.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-UISYS-01…04`, `FR-UI-UISYS-09`, `FR-UI-UISYS-10`; инфраструктура для всех FR |
| Зависимости | M0 |
| Вне объёма | login/register/profile, публичный каталог, клиентские/служебные feature-страницы, реальные списки/мутации |

**Файлы (создать/заменить):**

- `src/app/app.ts` → `AppShell`, selector `gp-root`; `app.html`, `app.scss`
- `src/app/app.config.ts` (§5.3), `app.routes.ts` — **минимальный skeleton ниже**,
  `app.title-strategy.ts`
- `src/index.html` — `lang="ru"`, `<gp-root>`, favicon (§3.7)
- `src/app/core/config/*`, `core/auth/*`, `core/http/*`, `core/errors/*`, `core/services/*`,
  `core/state/list-state.ts`, `core/util/*`, `core/i18n/*`
- `src/app/models/*` (все DTO/enum/query)
- `src/app/api/*` (все 10 domain API, 71 метод)
- `src/app/shared/theme/gp-preset.ts`
- `src/app/shared/pipes/*`, `shared/ui/*` (включая `shared/ui/booking-dialog/*`),
  `shared/pages/forbidden-page/*`, `shared/pages/not-found-page/*`
- `src/app/layout/public-shell/*`, `layout/staff-shell/*` (каркас; меню/бейдж — заглушки)
- `src/app/features/shell/home-placeholder/*`, `features/shell/overview-placeholder/*`
- `src/styles.scss`, `src/styles/*`, `src/environments/*`, `public/assets/config.json`
- `src/testing/*` (инфраструктура; владелец — `test-designer`)
- `src/app/app.spec.ts` обновляет `test-designer`; M1 не оставляет сгенерированный `App`.

**Минимальный `app.routes.ts` M1 (только существующие файлы):**

```ts
export const routes: Routes = [
  {
    path: '',
    component: PublicShell,
    children: [
      { path: '', loadComponent: () => import('./features/shell/home-placeholder/home-placeholder').then(m => m.HomePlaceholder), title: 'Главная' },
      { path: 'forbidden', loadComponent: () => import('./shared/pages/forbidden-page/forbidden-page').then(m => m.ForbiddenPage), title: 'Недостаточно прав' }
    ]
  },
  {
    path: 'app',
    component: StaffShell,
    children: [
      { path: '', loadComponent: () => import('./features/shell/overview-placeholder/overview-placeholder').then(m => m.OverviewPlaceholder), title: 'Обзор' }
    ]
  },
  { path: '**', loadComponent: () => import('./shared/pages/not-found-page/not-found-page').then(m => m.NotFoundPage), title: 'Страница не найдена' }
];
```

Нет `features/auth`, `features/public`, `features/client`, `features/staff`; нет публичного
`**`. `/app` существует без guards; guards подключаются в M2.

**API/контракты:**

- все domain API из §4.3 (методы объявлены и типизированы; feature-модули их используют);
- `ApiClient`, `API_BASE_URL`, `RuntimeConfigService`, `SessionService`, `AuthService`,
  `RefreshCoordinator`, `TokenStorage`, guards, interceptors, `ErrorMapper`, `FormatService`,
  `DictionaryService`, `NotificationPollingService`, `ToastService`, `ConfirmService`,
  `PageTitleService`, `createPagedListState`, pipes.

**UI/поведение:**

- `AppShell` (`gp-root`) с `<p-toast>`, `<p-confirmDialog>`, `<router-outlet>`, overlay restore.
- `PublicShell`/`StaffShell` — статический каркас (64/240/220/drawer), активный пункт;
  меню-заглушки; реальные пункты — M2.
- `HomePlaceholder`/`OverviewPlaceholder` — простые панели «Раздел в разработке» (без API).
- `ForbiddenPage` («Недостаточно прав» + «На главную») и `NotFoundPage`.
- Все shared-компоненты — по контрактам §5.4; ни одного hex вне `_tokens.scss`.
- PrimeNG preset применяется; кнопки 4 px, окна 0, поля 2, header таблицы `--gp-blue-50`.

**Тесты (spec-файлы):**

`src/app/core/config/runtime-config.service.spec.ts`,
`core/auth/token-storage.service.spec.ts`, `session.service.spec.ts`, `auth.service.spec.ts`,
`refresh-coordinator.service.spec.ts`, `return-url.spec.ts`, `auth.guard.spec.ts`,
`role.guard.spec.ts`, `guest.guard.spec.ts`,
`core/http/api-client.spec.ts`, `auth.interceptor.spec.ts`, `error.interceptor.spec.ts`,
`problem-parser.spec.ts`, `core/errors/error-mapper.spec.ts`,
`core/services/dictionary.service.spec.ts`, `notification-polling.service.spec.ts`,
`format.service.spec.ts`, `toast.service.spec.ts`, `confirm.service.spec.ts`,
`core/state/list-state.spec.ts`,
`shared/pipes/money.pipe.spec.ts`, `ru-date.pipe.spec.ts`, `duration.pipe.spec.ts`,
`enum-label.pipe.spec.ts`,
`shared/ui/status-badge/status-badge.spec.ts`, `empty-state/empty-state.spec.ts`,
`error-panel/error-panel.spec.ts`, `data-table/data-table.spec.ts`, `chart-card/chart-card.spec.ts`,
`shared/ui/page-header/page-header.spec.ts`, `shared/theme/gp-preset.spec.ts`,
`layout/public-shell/public-shell.spec.ts`, `layout/staff-shell/staff-shell.spec.ts`,
`app.spec.ts` (AppShell), `app.routes.spec.ts` (начальная версия: `/app` → StaffShell,
верхний `**` → NotFoundPage, публичного wildcard нет).

**Приёмка:**

- `npm run build` зелёный **с файлами M1**; initial ≤750 kB (warning 700);
  `npm run build:prod` + `npm run size:report` exit 0.
- `npm test` зелёный; coverage core/api ≥70 %.
- `/` и `/app` открываются на placeholder; `/app` — `StaffShell`, не `NotFoundPage`.
- Runtime-конфиг читается из `/assets/config.json`; смена `apiBaseUrl` без пересборки
  меняет базовый URL (проверить в DevTools).
- `window.confirm/alert/prompt` отсутствуют; `innerHTML` для пользовательских данных отсутствует.
- 403/404 открываются; shared-компоненты соответствуют UI_GUIDELINES.

**Commit:** `feat(m1): add core contracts, DTO, HTTP layer and minimal shell`

---

### M2 — Auth, оболочки, guards, профиль

**Цель:** рабочий вход/регистрация/выход/профиль, ролевые оболочки и защита маршрутов.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-AUTH-01…06`, `FR-UI-SHELL-01`, `FR-UI-SHELL-02`, `FR-UI-SHELL-04` |
| Зависимости | M1 |
| Вне объёма | feature-списки/мутации; `FR-UI-SHELL-03` — только визуальный бейдж с 0, polling в M9 |

**Файлы:**

- `src/app/features/auth/login-page/*`, `register-page/*`, `profile/*`
- `src/app/layout/public-shell/*` (финальные пункты меню), `layout/staff-shell/*` (финальное меню, topbar)
- `src/app/app.routes.ts` — **добавить** `/login`, `/register`, `/profile`; подключить
  `authGuard`/`guestGuard` к `app` и `roleGuard` к дочерним маршрутам (см. §6.1).
  Полную таблицу §6.1 M2 не создаёт: feature-маршруты добавляются в M3–M11.
- `src/app/core/auth/*` (финальные guards/returnUrl; если M1 оставил заглушки)
- `src/app/layout/staff-shell/notification-bell/*` (бейдж-заглушка со счётчиком 0)

`/app` уже существует после M1 с `OverviewPlaceholder`; M2 только подключает guards и
добавляет auth-маршруты, не создавая feature-разделы.

**API:** `POST /auth/login`, `POST /auth/client/register`, `POST /auth/refresh`,
`POST /auth/logout`, `GET /auth/me`.

**UI/поведение:**

- `/login`: `email` (required, email), `password` (required, ≥8); primary «Войти»,
  ссылка «Зарегистрироваться». Успех → `returnUrl` (если разрешён роли) или
  `homeFor(role)`; тост «Вы вошли». `401 INVALID_CREDENTIALS` → inline, пароль очищается,
  email сохраняется. `400` → `errors[]`. Сеть → плашка + «Повторить».
- `/register`: `name` (≤150), `email`, `password` (≥8, ≤72 байт), `passwordConfirm`
  (UI, совпадение). Успех `201` → сессия, `/search`, тост «Регистрация завершена».
  `409 EMAIL_TAKEN` → inline у email. Пароли не логируются.
- `/profile`: read-only `name`, `email` (`mailto`), `type` (`User.type`),
  `role`/`position` по-русски, `spotAddress`; «Выйти». Нет кнопок
  редактирования/смены пароля (U006/U008).
- Выход: `POST /auth/logout`, локальная очистка в любом случае, тост «Вы вышли»,
  переход на `/`; polling останавливается.
- Guards: §4.6. Гость на защищённом → `/login?returnUrl=<полный URL>`;
  после входа — возврат, если разрешён; иначе домашний маршрут роли.
- `PublicShell`: 64 px, mobile drawer, активный пункт; `CLIENT` видит «Мои брони/аренды»;
  staff — «В служебную часть».
- `StaffShell`: сайдбар 240/220/drawer; меню по роли; topbar с `spotAddress`, колокольчиком,
  меню пользователя; active left border 3 px. `EMPLOYEE` не видит «Аналитика»/«Справочники».
- `NotificationBell` в M2 показывает badge только при `unreadCount()>0`; счётчик = 0,
  polling **не** запускается до M9.
- Заголовок вкладки: `GpTitleStrategy` + `PageTitleService`; крошки на служебных экранах.

**Тесты:**

`features/auth/login-page/login-page.spec.ts`, `register-page/register-page.spec.ts`,
`features/auth/profile/profile-page.spec.ts` (включая `User.type`),
`core/auth/auth.service.spec.ts` (login/register/logout/restore/refresh, «Вы вышли» + `/`),
`core/auth/return-url.spec.ts`, `auth.guard.spec.ts`, `role.guard.spec.ts`, `guest.guard.spec.ts`,
`core/http/auth.interceptor.spec.ts`, `core/http/error.interceptor.spec.ts` (изолированные),
`src/app/core/http/interceptors.integration.spec.ts` (combined, order `[errorInterceptor, authInterceptor]`):
- `401 TOKEN_EXPIRED` → ровно один refresh + один retry;
- параллельные 401 → один refresh;
- сбой refresh → clear session + `/login`/тост;
- `403`/`404` → refresh не вызывается;
- отсутствие `AUTH_RETRY`-цикла.
`layout/public-shell/public-shell.spec.ts`, `layout/staff-shell/staff-shell.spec.ts`,
`app.title-strategy.spec.ts`, `app.routes.spec.ts` (расширение: `/login`, `/register`,
`/profile`, guards; публичного wildcard нет).
`role.guard.spec.ts` обязательные кейсы:
- `EMPLOYEE` на `/app/analytics` → `/forbidden`;
- `CLIENT` на `/my/bookings` → `true`;
- `CLIENT` на `/app` → `/my/bookings`;
- `EMPLOYEE` на `/my/bookings` → `/app`;
- гость на `/app` → `/login?returnUrl=...`.
Моки: `AuthApi`/`HttpTestingController`, `Router` spy; никакого реального backend.

**Приёмка (ручная):**

- `cashier@demo.ru / Password1!` → `/app`, меню без аналитики/справочников.
- `manager@demo.ru / Password1!` → `/app`, меню с аналитикой/справочниками.
- `client@demo.ru / Password1!` с `returnUrl=/profile` → `/profile`, в шапке имя клиента;
  редирект CLIENT на `/search` проверяется в M3 (маршрут появляется там).
- Гость на `/app` → `/login?returnUrl=/app`; после входа кассира → `/app`.
- Финальные ролевые редиректы (`CLIENT` на `/app` → `/my/bookings`;
  `EMPLOYEE` на `/app/analytics` → `/forbidden`) проверяются после M4/M10 и в M12.
- Перезагрузка с валидным refresh не разлогинивает; повторных refresh при старте нет.
- Combined `interceptors.integration.spec.ts` зелёный (O-01 prerequisite); порядок
  `[errorInterceptor, authInterceptor]`; один refresh/retry, параллельные 401 — один refresh.
- Выход: refresh удалён, защищённый маршрут → `/login`, бейдж исчез, тост «Вы вышли», `/`.
- 360 px: нет горизонтального скролла, drawer открывается/закрывается, Escape закрывает.

**Commit:** `feat(m2): add auth pages, role shells, guards and profile`

---

### M3 — Публичный каталог и поиск

**Цель:** гость/клиент видят лендинг, точки, типы, остатки; ищут доступность и создают
бронь через общий `BookingDialog`; гость уходит на вход.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-CAT-01…05`, `FR-UI-SRCH-01…03`, `FR-UI-BKG-01` |
| Зависимости | M1, M2 |
| Вне объёма | клиентские списки/отмена брони и аренды (M4) |

**Файлы:**

- `features/public/landing/*`, `features/public/spots/*`, `features/public/types/*`
- `features/public/search/search-page.*`, `search-form/*`, `search-results/*`
- `features/public/catalog.store.ts`
- `features/public/search/search.store.ts`
- `shared/ui/booking-dialog/*` (создаётся в M1 как UI-примитив; M3 передаёт `inventoryId/start/end`)
- `shared/ui/data-table/*` используется для остатков/результатов
- удалить `features/shell/home-placeholder/*` после замены `/` на `LandingPage`

**Маршруты M3:** заменяет `/` (`HomePlaceholder` → `LandingPage`), добавляет
`/spots`, `/spots/:id`, `/types`, `/search`. Публичного `**` по-прежнему нет.

**API:** `GET /stock-summary`, `GET /spots`, `GET /spots/{id}`, `GET /inventory-types`,
`GET /spots/{spotId}/availability`, `GET /spots/{spotId}/sizes`,
`POST /bookings`, `GET /bookings/{id}`.

**Контракты M3 (signals/inputs/outputs):**

`features/public/catalog.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class CatalogStore {
  readonly spots = signal<Spot[]>([]);
  readonly types = signal<InventoryType[]>([]);
  readonly stockSummary = signal<StockSummaryItem[]>([]);

  readonly loadingSpots = signal(false);
  readonly loadingTypes = signal(false);
  readonly loadingStock = signal(false);

  readonly errorSpots = signal<ApiProblem | null>(null);
  readonly errorTypes = signal<ApiProblem | null>(null);
  readonly errorStock = signal<ApiProblem | null>(null);

  loadSpots(force?: boolean): void;
  loadTypes(force?: boolean): void;
  loadStockSummary(spotId?: number, force?: boolean): void;
  invalidate(kind?: 'spots' | 'types' | 'stock'): void;
}
```

Поведение `CatalogStore`:

- `spots`/`types` загружаются через `DictionaryService` (TTL 5 минут, §4.8), без дублирования
  fetch-логики; `invalidate('spots'|'types')` пробрасывает инвалидацию в `DictionaryService`.
- `stockSummary` кэшируется 60 секунд; `loadStockSummary(undefined)` — все точки,
  `spotId` — фильтр; ключ кэша — `String(spotId ?? 'all')`; `invalidate('stock')`
  сбрасывает кэш.
- in-flight dedupe через `shareReplay`; повторный `load*` без `force` не создаёт второй запрос.
- блоки независимы: ошибка `errorSpots` не очищает `types`/`stockSummary` и наоборот.
- используется `LandingPage`, `SpotListPage`, `SpotDetailPage`, `TypeListPage`; страницы
  читают сигналы и вызывают `load*`, не инжектят `CatalogApi` напрямую.

`features/public/search/search.store.ts`:

```ts
export interface SearchQuery {
  spotId: number | null;
  typeId: number | null;
  size: number | null;
  start: string | null;
  end: string | null;
}

export const EMPTY_SEARCH_QUERY: SearchQuery;

@Injectable({ providedIn: 'root' })
export class SearchStore {
  readonly query = signal<SearchQuery>(EMPTY_SEARCH_QUERY);
  readonly results = signal<AvailabilityItem[]>([]);
  readonly sizes = signal<number[]>([]);
  readonly loading = signal(false);
  readonly loadingSizes = signal(false);
  readonly error = signal<ApiProblem | null>(null);

  search(query: SearchQuery): void;
  reset(): void;
  loadSizes(spotId: number, typeId: number): void;
  patchQuery(patch: Partial<SearchQuery>): void;
}
```

Поведение `SearchStore`:

- `search(query)` вызывает `CatalogApi.getAvailability`; хранит номер запроса (sequence),
  устаревший ответ игнорируется; повторный одинаковый in-flight запрос не дублируется.
- `patchQuery` только обновляет `query` (и сбрасывает `size` при смене `typeId`); запрос
  поиска инициирует страница через `search()`.
- `loadSizes` защищён той же sequence-логикой; `loadingSizes` — отдельный сигнал.
- `reset()` → `EMPTY_SEARCH_QUERY`, пустые `results`/`sizes`/`error`, `loading=false`.
- Store **не** трогает `Router`/URL; URL sync — ответственность `SearchPage`.
- `400`/`404` → `error`; empty (`200 []`) — не ошибка, а empty-state (FR-UI-SRCH-01…03).

`features/public/search/search-form/search-form.ts` (presentational):

```ts
@Component({ selector: 'gp-search-form', standalone: true })
export class SearchForm {
  readonly spots = input.required<Spot[]>();
  readonly types = input.required<InventoryType[]>();
  readonly sizes = input.required<number[]>();
  readonly loadingDictionaries = input(false);
  readonly query = input.required<SearchQuery>();

  readonly search = output<SearchQuery>();
  readonly reset = output<void>();
  readonly spotChange = output<number>();
  readonly typeChange = output<number>();
}
```

`SearchForm` владеет reactive form и валидацией (`required`, `end > start`, `start >= now`);
`spotChange`/`typeChange` эмитятся при выборе; страница владеет store/URL и вызывает
`loadSizes`/`patchQuery`. `SearchForm` не инжектит store/API/Router.

`features/public/search/search-results/search-results.ts` (presentational):

```ts
@Component({ selector: 'gp-search-results', standalone: true })
export class SearchResults {
  readonly items = input.required<AvailabilityItem[]>();
  readonly loading = input(false);
  readonly error = input<ApiProblem | null>(null);
  readonly canBook = input(false);

  readonly book = output<AvailabilityItem>();
  readonly retry = output<void>();
}
```

`SearchResults` отображает `condition`/`wearPercent`/`price`; `price=null` → «—»,
кнопка disabled + tooltip «Тариф не задан». `canBook=true` (`CLIENT`) — «Забронировать»;
`canBook=false` (гость) — «Войти и забронировать», `book` всё равно эмитится, страница
делает redirect на `/login?returnUrl=...`. Empty/error — внутри компонента; page владеет
dialog/navigation.

`BookingDialog` (shared): контракт output — `created = output<Booking>()`;
диалог **не** инжектит `Router`. `SearchPage` подписывается на `created` и выполняет
`router.navigate(['/my/bookings', booking.id])`.

**UI/поведение:**

- `/` (лендинг): hero (белый фон, синий заголовок, CTA «Найти инвентарь» → `/search`,
  inline-SVG горы); блок «Остатки по сети» — до 6 `StockSummaryItem`; блок «Точки проката» —
  карточки `Spot`; блок «Типы инвентаря» — до 8 `InventoryType`. Три независимых
  loading/empty/error; ошибка одного блока не ломает другие. Staff — кнопка «В служебную часть».
- `/spots`: карточки/таблица `id`, `address`, суммарный `availableCount` (агрегация
  `StockSummaryItem` на клиенте); поиск по адресу и сортировка на клиенте (API без пагинации);
  клик → `/spots/:id`.
- `/spots/:id`: `GET /spots/{id}` + `GET /stock-summary?spotId=` + `GET /inventory-types`;
  таблица остатков (тип, размер, доступно); «Найти на этой точке» → `/search?spotId=<id>`;
  при выборе типа — `GET /spots/{spotId}/sizes?typeId=` как подсказка; `404` → «Точка не найдена»
  + кнопка «К списку точек». Под остатками — точная подпись
  «Доступно сейчас, без учёта броней на будущие даты». Это же пояснение — в блоке остатков
  на `/` и `/spots` (CAT-05).
- `/types`: таблица `name`, `durabilityDays` («730 дн.» / «—»); клиентская сортировка;
  «Найти» → `/search?typeId=<id>`; `durabilityDays=null` → «—», не «0».
- `/search`: form `spotId` (select, required), `typeId` (select, required), `size`
  (select из `sizes`, required), `start`, `end` (date+time, required). Валидация:
  `end > start`; `start >= сейчас` (UI A-5); смена типа сбрасывает `size`; смена точки/типа
  перезапрашивает размеры. Значения — в URL. «Найти» — запрос; «Сбросить» — очистка.
  Справочники: skeleton; ошибка → «Не удалось загрузить справочники» + повтор, кнопка disabled.
  Если `sizes` пуст — точный текст «На точке нет размеров для этого типа», поиск по размеру
  недоступен, кнопка «Найти» disabled с пояснением.
- Результаты: `inventoryId`, `condition` (badge), `wearPercent` («Износ 15 %»), `price`
  («—» если `null`). «Забронировать»: `CLIENT` → общий `shared/ui/booking-dialog` (M3);
  гость → `/login?returnUrl=<текущий /search>`; `price=null` → кнопка disabled с tooltip
  «Тариф не задан». Пояснение про буфер 20 минут.
- `BookingDialog` (shared): readonly `inventoryId`, `start`, `end` (редактируемые с той же
  валидацией); цена — только из ответа. Подтверждение «Забронировать предмет #N на <даты>?»;
  успех `201` → `created: Booking`, закрытие, тост «Бронь создана»; **навигацию** на
  `/my/bookings/:id` (маршрут M4) выполняет `SearchPage`, не диалог.
  Ошибки: `409 BOOKING_CONFLICT` → текст + обновить результаты; `409 INVENTORY_NOT_AVAILABLE`
  → текст + обновить; `400` → `errors[]`; `404` → «Предмет не найден» + обновить.
  Кнопка disabled на время запроса.
- Empty: «На выбранной точке нет подходящего инвентаря на эти даты» + «Изменить параметры».
- `404` точки в `/search` → сообщение у поля точки; `400` → плашка с `detail`.

**Тесты:**

`features/public/landing/landing-page.spec.ts` (3 независимых блока, ошибки не блокируют),
`features/public/spots/spot-list-page.spec.ts` (клиентский фильтр/сортировка, агрегат),
`features/public/spots/spot-detail-page.spec.ts` (404, остатки, подсказка размеров),
`features/public/types/type-list-page.spec.ts` (`durabilityDays=null`),
`features/public/search/search-page.spec.ts` (URL sync, validation, reset, guest redirect),
`features/public/search/search-form/search-form.spec.ts` (validation, reset size on type change,
`spotChange`/`typeChange`),
`features/public/search/search-results/search-results.spec.ts` (`price=null`, empty, error,
`canBook`/guest emit, `book`/`retry`),
`shared/ui/booking-dialog/booking-dialog.spec.ts`
(успех/409/INVENTORY_NOT_AVAILABLE/400, double-submit disabled, `created` без Router),
`features/public/catalog.store.spec.ts` (independent blocks, DictionaryService, stock TTL 60 s,
in-flight dedupe),
`features/public/search/search.store.spec.ts` (sequence/stale, dedupe, reset, no Router).
Моки: `CatalogApi`/`HttpTestingController`, `DictionaryService`, `Router`, `SessionService`;
фиксированные даты `2026-12-10T10:00:00`.

**Приёмка:**

- Лендинг открывается без токена; при падении API — три отдельные плашки, страница жива.
- Демо-точки видны; поиск точка 1 / тип 1 / размер 160 / +3 дня / 4 ч возвращает предмет.
- `end <= start` не отправляет запрос; URL воспроизводит результат в новой вкладке.
- Гость на «Забронировать» уходит на `/login` с returnUrl; после входа возвращается.
- `CLIENT` создаёт бронь из результатов; ведёт на `/my/bookings/:id` (маршрут появляется в M4),
  `price` из ответа; `409` обновляет результаты.
- `price=null` → «—», кнопка disabled.
- 360/768/1280 без горизонтального скролла; таблицы читаемы.

**Commit:** `feat(m3): add public catalog and availability search`

---

### M4 — Клиентские брони и аренды

**Цель:** клиент отменяет бронь, видит свои брони и аренды. Создание брони реализовано в M3.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-BKG-02…04`, `FR-UI-CRNT-01…02` |
| Зависимости | M3 (создание брони/результаты поиска), M2 (auth/shell) |
| Вне объёма | `FR-UI-BKG-01` (M3), выдача/возврат сотрудником (M5) |

**Файлы:**

- `features/client/bookings/my-bookings-page.*`, `my-booking-detail-page.*`, `bookings.store.ts`
- `features/client/rents/my-rents-page.*`, `my-rent-detail-page.*`, `rents.store.ts`

**Маршруты M4:** добавляет `/my/bookings`, `/my/bookings/:id`, `/my/rents`, `/my/rents/:id`
с `authGuard` + `roleGuard(['CLIENT'])`. Публичного `**` нет.

**API:** `GET /bookings/my`, `GET /bookings/{id}`, `DELETE /bookings/{id}`,
`GET /rents/my`, `GET /rents/{id}`. `POST /bookings` — только M3/shared dialog.

**Контракты M4 (signals/methods):**

`features/client/bookings/bookings.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class BookingsStore {
  readonly items = signal<Booking[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<MyBookingQuery>({ page: 0, size: 20 });

  load(patch?: Partial<MyBookingQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  cancel(id: number): Observable<void>;
  invalidate(): void;
}
```

- `cancel(id)` вызывает `DELETE /bookings/{id}`; на `204` — refetch списка с теми же
  фильтрами. Если после удаления `items().length === 1` и `query().page > 0` — загружается
  предыдущая страница; иначе текущая. Ошибка `409 BOOKING_CONFLICT` пробрасывается,
  список не чистится.
- `invalidate()` помечает список устаревшим; следующий `load()` делает refetch, текущие
  `items` не очищаются до ответа.
- Детальная страница `MyBookingDetailPage` использует **`BookingApi.get(id)` напрямую**;
  отдельного `selected`/`get` в store нет.

`features/client/rents/rents.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class RentsStore {
  readonly items = signal<Rent[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<MyRentQuery>({ page: 0, size: 20 });

  load(patch?: Partial<MyRentQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  invalidate(): void;
}
```

- Мутаций нет: клиент не может вернуть инвентарь; только список/пагинация/фильтр `state`.
- `invalidate()` — та же семантика «stale until next load».
- `MyRentDetailPage` использует `RentApi.get(id)` напрямую.

**UI/поведение:**

- Создание брони — в M3 (`shared/ui/booking-dialog`); M4 не импортирует этот диалог и не
  дублирует форму. После создания клиент попадает на `/my/bookings/:id` (маршрут M4).
- `/my/bookings`: `GET /bookings/my?page&size&status`; колонки `id`, `typeName`, `size`,
  `spotAddress`, `start`, `end`, `price`, `status` (badge); серверная пагинация 10/20/50;
  фильтр `status`; сортировка — по API, `sort` не отправляется. Empty «Пока нет броней» +
  CTA «Найти инвентарь».
- `/my/bookings/:id`: все поля `Booking`, badge, «Отменить бронь» для не-`FINISHED`; `404` →
  «Бронь не найдена»; `403` → `/forbidden`; чужая бронь → `403`.
- Отмена: `p-confirmDialog` «Отменить бронь? Предмет снова станет доступен другим клиентам.»;
  успех `204` → тост, `/my/bookings`, refetch; карточка удалённой брони не перечитывается.
  `409 BOOKING_CONFLICT` → «Бронь уже началась — отмена невозможна», кнопка скрывается.
- `/my/rents`: `GET /rents/my?page&size&state`; `id`, `typeName`, `size`, `spotAddress`,
  `durationHours`, `startAt`, `dueAt`, `state`; фильтр `state`; серверная сортировка.
  Empty «Пока нет аренд» + CTA.
- `/my/rents/:id`: все поля `Rent`; `employeeName` null → «—»; действий нет (возврат — сотрудник).
  `404`/`403` — соответствующие страницы.
- `BookingsStore` / `RentsStore` — контракты выше; создание брони не является
  ответственностью M4. Детальные страницы читают `Booking`/`Rent` напрямую через API.

**Тесты:**

`features/client/bookings/bookings.store.spec.ts`
(load/filter/page/size, cancel 204 + page-back if empty, cancel 409 keeps list, invalidate),
`features/client/bookings/my-bookings-page.spec.ts` (pagination/filter/empty/error),
`features/client/bookings/my-booking-detail-page.spec.ts`
(403/404, direct `BookingApi.get`, cancel 204/409),
`features/client/rents/rents.store.spec.ts`
(load/filter/page/size, no mutations, invalidate),
`features/client/rents/my-rents-page.spec.ts`,
`features/client/rents/my-rent-detail-page.spec.ts` (`employeeName=null`, direct `RentApi.get`).
Моки: `BookingApi`/`RentApi`, `Router`, `ConfirmService`; `HttpTestingController` для ошибок.

**Приёмка:**

- Бронь, созданная в M3, отображается в `/my/bookings` со статусом `UPCOMING`.
- Отмена будущей брони → `204`, список пуст, тост; начавшаяся → `409`.
- Список клиента содержит только его данные; прямой URL чужой брони → `403`.
- `/my/rents` показывает `OVERDUE` badge; `employeeName=null` → «—»; кнопок возврата нет.

**Commit:** `feat(m4): add client bookings and rents`

---

### M5 — Служебные брони, выдача, аренды и возврат

**Цель:** сотрудник точки видит брони/аренды, выдаёт из брони, принимает возврат; обзор `/app`.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-EBKG-01…04`, `FR-UI-ERNT-01…04`; обзор A-3 |
| Зависимости | M2, M4 (общие DTO/бейджи) |
| Вне объёма | инвентарь/ремонт/перевозки (M6–M8) |

**Файлы:**

- `features/staff/overview/overview-page.*`, `overview.store.ts`
- `features/staff/bookings/staff-bookings-page.*`, `staff-booking-detail-page.*`,
  `staff-bookings.store.ts`, `issue-rent-dialog/*`
- `features/staff/rents/staff-rents-page.*`, `staff-rent-detail-page.*`,
  `staff-rents.store.ts`, `return-dialog/*`
- `core/services/data-invalidation.service.ts` (межмодульная инвалидация)

**API:** `GET /bookings`, `GET /bookings/{id}`, `POST /rents`, `GET /rents/{id}`,
`DELETE /bookings/{id}`, `GET /rents`, `POST /rents/{id}/return`;
`GET /spots` (только через `DictionaryService.spots()` для manager-фильтров);
обзор: `GET /bookings?dateFrom=<today>&dateTo=<today+7>&status=UPCOMING`,
`GET /rents?state=ACTIVE`, `GET /rents?state=OVERDUE`, `GET /repair-requests?status=PENDING`,
`GET /notifications/unread-count` (счётчик — через polling M9).

**Контракты M5 (signals/methods/inputs/outputs):**

`features/staff/bookings/staff-bookings.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class StaffBookingsStore {
  readonly items = signal<Booking[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<BookingQuery>({ page: 0, size: 20 });

  load(patch?: Partial<BookingQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<BookingQuery>): void; // сбрасывает page=0
  cancel(id: number): Observable<void>;
  issueRent(booking: Booking, durationHours: number): Observable<Rent>;
  invalidate(): void;
}
```

- `load`/`patchQuery`: для `EMPLOYEE` параметр `spotId` вырезается из запроса; для `MANAGER`
  передаётся выбранный `spotId`. Сортировка не отправляется (A-6).
- `cancel(id)` → `DELETE /bookings/{id}`, затем refetch текущей страницы; `409` пробрасывается.
- `issueRent(booking, durationHours)` требует `booking.spotId != null`; для `EMPLOYEE`
  `booking.spotId === user.spotId`; вызывает `RentApi.issue({ clientId: booking.clientId,
  inventoryId: booking.inventoryId, spotId: booking.spotId, durationHours })`; на успехе
  `DataInvalidationService.invalidate('bookings','rents')`, возвращает `Rent`.
- `invalidate()` — stale-флаг; следующий `load()` перезапрашивает.
- `StaffBookingDetailPage` использует `BookingApi.get(id)` напрямую; `selected` в store нет.

`features/staff/rents/staff-rents.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class StaffRentsStore {
  readonly items = signal<Rent[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<RentQuery>({ page: 0, size: 20 });

  load(patch?: Partial<RentQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<RentQuery>): void; // сбрасывает page=0
  returnRent(id: number, body: ReturnRequest): Observable<ReturnResponse>;
  invalidate(): void;
}
```

- `load`/`patchQuery`: `spotId` только для `MANAGER`; `EMPLOYEE` не отправляет.
- `returnRent` → `POST /rents/{id}/return`; на успехе
  `DataInvalidationService.invalidate('rents','inventory')`, возвращает `ReturnResponse`;
  `409 RENT_ALREADY_CLOSED` пробрасывается.
- Мутаций, кроме возврата, нет; `StaffRentDetailPage` использует `RentApi.get(id)` напрямую.

`features/staff/overview/overview.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class OverviewStore {
  readonly bookings = signal<Booking[]>([]);
  readonly activeRents = signal<Rent[]>([]);
  readonly overdueRents = signal<Rent[]>([]);
  readonly pendingRepairs = signal<RepairRequest[]>([]);
  readonly unreadCount = signal(0);

  readonly loadingBookings = signal(false);
  readonly loadingActiveRents = signal(false);
  readonly loadingOverdueRents = signal(false);
  readonly loadingPendingRepairs = signal(false);
  readonly loadingUnreadCount = signal(false);

  readonly errorBookings = signal<ApiProblem | null>(null);
  readonly errorActiveRents = signal<ApiProblem | null>(null);
  readonly errorOverdueRents = signal<ApiProblem | null>(null);
  readonly errorPendingRepairs = signal<ApiProblem | null>(null);
  readonly errorUnreadCount = signal<ApiProblem | null>(null);

  load(spotId?: number): void;
}
```

- `load(spotId?)` делает существующие запросы: bookings на 7 дней (`UPCOMING`),
  rents `ACTIVE`, rents `OVERDUE`, repair-requests `PENDING`, notifications unread-count.
  Новых API нет.
- Блоки независимы: ошибка/загрузка одного не меняет остальные сигналы.
- `spotId` учитывается только для manager; employee не отправляет.
- `StaffShell`/`OverviewPage` не дублируют запросы вручную; только `OverviewStore.load()`.

`IssueRentDialog` (`features/staff/bookings/issue-rent-dialog/*`):

```ts
@Component({ selector: 'gp-issue-rent-dialog', standalone: true })
export class IssueRentDialog {
  readonly booking = input.required<Booking>();
  readonly userSpotId = input<number | null>(null);
  readonly issued = output<Rent>();
  readonly closed = output<void>();
}
```

- Рендерится родителем через `@if` (без `visible` input).
- Readonly: клиент (`clientId`/`clientName`), предмет (`inventoryId`/`typeName`/`size`),
  точка (`spotId`/`spotAddress`); менять нельзя.
- `durationHours` prefill `max(1, ceil((end-start)/1h))`, integer ≥1, editable.
- Preconditions: `booking.spotId != null`; для employee `booking.spotId === userSpotId`;
  `FINISHED` недоступно.
- Вызывает `StaffBookingsStore.issueRent(booking, durationHours)` (не `RentApi` напрямую),
  чтобы инвалидация bookings/rents была единой.
- Успех `POST /rents` → `issued(Rent)`, затем `closed()`; страница (`StaffBookingDetailPage`)
  навигирует на `/app/rents/:id`. Ошибки — по §4.7/§10.6, диалог не закрывается.

`ReturnRentDialog` (`features/staff/rents/return-dialog/*`):

```ts
@Component({ selector: 'gp-return-rent-dialog', standalone: true })
export class ReturnRentDialog {
  readonly rent = input.required<Rent>();
  readonly returned = output<ReturnResponse>();
  readonly closed = output<void>();
}
```

- Рендерится родителем через `@if`.
- Поля: `damaged` checkbox, `description` textarea (required при `damaged=true`, ≤2000).
- Вызывает `StaffRentsStore.returnRent(id, body)` (не `RentApi` напрямую), чтобы
  инвалидация rents/inventory была единой.
- Успех `POST /rents/{id}/return` → `returned(ReturnResponse)`, затем `closed()`;
  `StaffRentDetailPage` показывает `state`/`inventoryState`, refetch и ссылку
  `/app/repairs/:id` при `repairRequestId != null`. `409 RENT_ALREADY_CLOSED` → сообщение
  + refetch; `400` → поле; `403`.

**Маршруты M5:** заменяет `/app` (`OverviewPlaceholder` → `OverviewPage`), добавляет
`/app/bookings`, `/app/bookings/:id`, `/app/rents`, `/app/rents/:id`; удаляет
`features/shell/overview-placeholder/*`. Публичного `**` нет.

**UI/поведение:**

- `/app` обзор (A-3): карточки «Брони на 7 дней», «Активные аренды», «Просроченные аренды»,
  «Заявки в ожидании», «Непрочитанные уведомления». Каждый блок — независимые
  loading/empty/error; переходы в разделы. Новых API не вводить.
- `/app/bookings`: `GET /bookings?page&size&spotId&dateFrom&dateTo&status`; колонки `id`,
  `clientName`, `typeName`, `size`, `spotAddress`, `start`, `end`, `price`, `status`;
  фильтры `dateFrom/dateTo` (date, пересечение интервалов), `status`; для `EMPLOYEE`
  `spotId` **не отправляется**, для `MANAGER` — select «Все точки». Поиска клиентов нет.
  Empty «На выбранный период броней нет».
- `/app/bookings/:id`: все поля, клиент (`clientId` только отображение), блок «Выдача»,
  блок «Отмена». Для `FINISHED` — только просмотр; `404`/`403`.
  Если `booking.spotId=null` — кнопка «Выдать» скрыта, показан точный текст
  «Точка брони не определена — выдача недоступна».
- `IssueRentDialog`: inputs `booking: Booking`, `userSpotId: number | null`;
  outputs `issued: Rent`, `closed: void`; рендерится через `@if` (без `visible`).
  Readonly client/inventory/spot; `durationHours` предзаполнен
  `max(1, ceil((end-start)/1h))`, integer ≥1. Успех `POST /rents` → `issued`, затем `closed`;
  `StaffBookingDetailPage` навигирует `/app/rents/:id`; ошибки — по §4.7/§10.6,
  диалог не закрывается.
- `/app/rents`: `GET /rents?page&size&spotId&state`; `id`, `clientName`, `typeName`, `size`,
  `durationHours`, `startAt`, `dueAt`, `state`; фильтр `state`; `EMPLOYEE` без `spotId`,
  `MANAGER` с select. Сортировка по API.
- `/app/rents/:id`: все поля; блок «Возврат» для `ACTIVE`/`OVERDUE`; `COMPLETED` — просмотр.
- `ReturnRentDialog`: input `rent: Rent`; outputs `returned: ReturnResponse`, `closed: void`;
  `damaged` checkbox + `description` (required при `damaged=true`, ≤2000). Успех `POST` →
  `returned`, затем `closed`; страница показывает `state`/`inventoryState`, refetch и ссылку
  `/app/repairs/:id` при `repairRequestId != null`. `inventoryState=BOOKED` →
  «На предмет есть будущая бронь — он остаётся забронированным»; `NEEDS_REPAIR` →
  «Предмет передан в ремонт». `409 RENT_ALREADY_CLOSED` → «Аренда уже завершена» + refetch;
  `400` → поле; `403`.
- **U019 запрещён:** никаких кнопок «Уведомить клиента», «Отменить бронь из-за поломки»,
  «Показать брони предмета»; после возврата с повреждением брони не меняются.
  В шаблоне/доке раздела — пометка «U019 не поддержан API».
- `StaffBookingsStore` / `StaffRentsStore` — контракты выше (signals +
  load/patch/cancel/issueRent/returnRent/invalidate); `selected`/`loadDetail` не используются —
  детальные страницы читают API напрямую.

**Тесты:**

`features/staff/overview/overview.store.spec.ts`
(independent blocks/signals, `load(spotId?)`, no duplicate requests),
`features/staff/bookings/staff-bookings.store.spec.ts`
(EMPLOYEE strips spotId, MANAGER passes, patch resets page, cancel, issueRent invalidates
bookings/rents, invalidate),
`features/staff/bookings/staff-bookings-page.spec.ts` (pagination/filter/empty/error),
`features/staff/bookings/staff-booking-detail-page.spec.ts`
(spotId=null → скрытая «Выдать» + точный текст; 403/404; direct `BookingApi.get`),
`features/staff/bookings/issue-rent-dialog/issue-rent-dialog.spec.ts`
(duration prefill/0/booking.spotId null/чужой spot, 409, `issued`+`closed`, no Router),
`features/staff/rents/staff-rents.store.spec.ts`
(EMPLOYEE strips spotId, MANAGER passes, patch resets page, returnRent invalidates
rents/inventory, invalidate),
`features/staff/rents/staff-rents-page.spec.ts`,
`features/staff/rents/staff-rent-detail-page.spec.ts` (direct `RentApi.get`),
`features/staff/rents/return-dialog/return-dialog.spec.ts`
(`damaged=true` без description, 409, repairRequestId, BOOKED, `returned`+`closed`).
Моки: `BookingApi`/`RentApi`/`CatalogApi`, `DataInvalidationService`, `ConfirmService`.
`core/services/data-invalidation.service.spec.ts` — все пять ключей:
`bookings`, `rents`, `inventory`, `repairs`, `analytics` (increment/version/invalidate).
Поиск по текстам UI не должен находить U019-действия (assert).

**Приёмка:**

- Кассир точки 1 видит только брони/аренды точки 1; менеджер фильтрует по точке.
- Выдача из карточки создаёт аренду, бронь исчезает у клиента; `durationHours=0` блокируется.
- Возврат без повреждения → `COMPLETED` + `AVAILABLE|BOOKED`; с повреждением → `NEEDS_REPAIR`
  + ссылка на заявку; повторный возврат → `409`.
- У завершённой аренды нет кнопки возврата; `dueAt`/`employeeName` отображаются.
- U019-кнопок нет; после возврата с повреждением брони не меняются.

**Commit:** `feat(m5): add staff bookings, issue rent, rents and returns`

---

### M6 — Инвентарь: список, карточка, история, повреждение, attention, рекомендация, тариф

**Цель:** сотрудник/менеджер работают с инвентарём; менеджер видит рекомендацию и задаёт тариф.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-INV-01…07` |
| Зависимости | M5 (badge/таблицы), M1 (DataTable/Confirm) |
| Вне объёма | списание/закупка (M7), ремонт (M7) |

**Файлы:**

- `features/staff/inventory/inventory-list-page.*`, `inventory-detail-page.*`,
  `inventory-attention-page.*`, `inventory.store.ts`, `inventory-detail.store.ts`,
  `attention.store.ts`, `recommendation-card/*`
- `features/staff/inventory/damage-dialog/*`, `pricing-dialog/*`
- `features/staff/inventory/write-off-dialog/*`, `purchase-dialog/*` — создаются в M7,
  подключаются к карточке в M7

**API:** `GET /inventory`, `GET /inventory/{id}`, `GET /inventory/{id}/history`,
`GET /repair-centers`, `POST /inventory/{id}/damage`, `GET /inventory/attention`,
`GET /inventory/{id}/repair-recommendation`, `PUT /inventory/{id}/pricing`,
`GET /spots`, `GET /inventory-types`.

**Контракты M6 (signals/methods/inputs/outputs):**

`features/staff/inventory/inventory.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class InventoryStore {
  readonly items = signal<InventoryItem[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<InventoryQuery>({ page: 0, size: 20 });

  load(patch?: Partial<InventoryQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<InventoryQuery>): void; // сбрасывает page=0
  invalidate(): void;
}
```

- `load`/`patchQuery`: `spotId` только для `MANAGER`; `EMPLOYEE` не отправляет.
- sort whitelist: `id,size,state,condition,wearPercent` (`field,asc|desc`); иной `sort`
  не отправляется. `search` debounce 300 мс — в странице/форме, не в store.
- `invalidate()` — stale-флаг; следующий `load()` перезапрашивает.

`features/staff/inventory/inventory-detail.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class InventoryDetailStore {
  readonly item = signal<InventoryItem | null>(null);
  readonly history = signal<HistoryEntry[]>([]);
  readonly recommendation = signal<RepairRecommendation | null>(null);

  readonly loadingItem = signal(false);
  readonly loadingHistory = signal(false);
  readonly loadingRecommendation = signal(false);

  readonly errorItem = signal<ApiProblem | null>(null);
  readonly errorHistory = signal<ApiProblem | null>(null);
  readonly errorRecommendation = signal<ApiProblem | null>(null);

  load(id: number): void;              // item + history
  refresh(id: number): void;           // перезапрос уже загруженных частей
  loadHistory(id: number): void;
  loadRecommendation(id: number): void; // MANAGER only
}
```

- `load(id)` загружает item и history; recommendation не запрашивается автоматически.
- `refresh(id)` перезапрашивает item/history; recommendation — только если уже был загружен.
- Секции независимы: `errorHistory` не очищает `item`; `errorRecommendation` не ломает карточку.
- Нет cross-feature импортов; действия (`damage/writeOff/pricing`) выполняются диалогами,
  после успеха страница вызывает `refresh(id)`.

`DamageDialog` (`features/staff/inventory/damage-dialog/*`):

```ts
@Component({ selector: 'gp-damage-dialog', standalone: true })
export class DamageDialog {
  readonly inventory = input.required<InventoryItem>();
  readonly repairCenters = input.required<RepairCenter[]>();
  readonly created = output<RepairRequest>();
  readonly closed = output<void>();
}
```

- Рендерится через `@if`; поля `description` (required, ≤2000), `repairCenterId` (optional).
- Вызывает `InventoryApi.reportDamage`; успех `201` → `created(RepairRequest)`, затем `closed()`;
  страница делает `InventoryDetailStore.refresh(inventory.id)`.
- `409 REPAIR_INVALID_STATE`, `404`, `403` — по §4.7/§10.6, диалог не закрывается.

`PricingDialog` (`features/staff/inventory/pricing-dialog/*`):

```ts
@Component({ selector: 'gp-pricing-dialog', standalone: true })
export class PricingDialog {
  readonly inventory = input.required<InventoryItem>();
  readonly spots = input.required<Spot[]>();
  readonly saved = output<void>();
  readonly closed = output<void>();
}
```

- MANAGER only; поля `spotId` (required), `price` (required, ≥0, 2 знака).
- Вызывает `PUT /inventory/{id}/pricing`; успех `204` → `saved()`, затем `closed()`;
  страница обновляет `price`/refetch. `404`/`400` — inline.

`WriteOffDialog` (`features/staff/inventory/write-off-dialog/*`):

```ts
@Component({ selector: 'gp-write-off-dialog', standalone: true })
export class WriteOffDialog {
  readonly inventory = input.required<InventoryItem>();
  readonly writtenOff = output<void>();
  readonly closed = output<void>();
}
```

- MANAGER only; `reason` required, `exploitationDays` optional integer ≥0.
- Подтверждение обязательно; `POST /inventory/{id}/write-off`; успех `204` →
  `writtenOff()`, затем `closed()`, `DataInvalidationService.invalidate('inventory','analytics')`,
  refetch карточки/списка.
- `409 INVENTORY_NOT_AVAILABLE` → сообщение, диалог не закрывается.

`PurchaseDialog` (`features/staff/inventory/purchase-dialog/*`):

```ts
@Component({ selector: 'gp-purchase-dialog', standalone: true })
export class PurchaseDialog {
  readonly types = input.required<InventoryType[]>();
  readonly spots = input.required<Spot[]>();
  readonly purchased = output<PurchaseResponse>();
  readonly closed = output<void>();
}
```

- MANAGER only; dynamic rows; минимум одна; поля строки — `PurchaseItem` (см. §4.2.6).
- `rentalPrice` без `spotId` → ошибка «Укажите точку для тарифа», запрос не отправляется.
- `400` с `items[i].field` подсвечивает строку; успех `201` → `purchased(PurchaseResponse)`,
  затем `closed()`, `DataInvalidationService.invalidate('inventory','analytics')`,
  refetch inventory.

`AttentionStore` (`features/staff/inventory/attention.store.ts`):

```ts
@Injectable({ providedIn: 'root' })
export class AttentionStore {
  readonly items = signal<AttentionItem[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly spotId = signal<number | null>(null);

  load(spotId?: number | null): void;
}
```

- MANAGER only; без пагинации; `load` вызывает `GET /inventory/attention?spotId`.
- `spotId` — выбранная точка; `null`/`undefined` — все точки.
- `AttentionPage` читает сигналы; кассир → `/forbidden`; клиентская сортировка
  `wearPercent desc` и фильтр по подстроке типа — в странице.

`RecommendationCard` (`features/staff/inventory/recommendation-card/*`):

```ts
@Component({ selector: 'gp-recommendation-card', standalone: true })
export class RecommendationCard {
  readonly recommendation = input.required<RepairRecommendation>();

  readonly repair = output<void>();
  readonly writeOff = output<void>();
  readonly purchase = output<void>();
}
```

- No API; отображает `recommendedAction`, `repairCost`, `newItemPrice`,
  `remainingDurabilityDays`, `reasons[]`; `null` → «—».
- Кнопки: «Оформить ремонт» → `repair`, «Списать» → `writeOff`, «Закупить» → `purchase`.
  До M7/M11 соответствующие кнопки скрываются/disabled; страница владеет навигацией/диалогами.

**Маршруты M6:** добавляет `/app/inventory`, `/app/inventory/attention` (строго до
`/app/inventory/:id`), `/app/inventory/:id`.

**UI/поведение:**

- `/app/inventory`: `GET /inventory?page&size&sort&spotId&typeId&itemSize&state&condition&search`.
  Колонки `id`, `typeName`, `size`, `state`, `condition`, `wearPercent`, `spotAddress`, `price`.
  Фильтры: `typeId`, `itemSize`, `state`, `condition`, `search` (название типа),
  `spotId` — только MANAGER. Сортировка только `id,size,state,condition,wearPercent`
  (`field,asc|desc`); `search` debounce 300 мс; смена фильтра сбрасывает `page=0`;
  «Сбросить». Empty «Инвентарь не найден» + «Сбросить фильтры»; `400` — плашка + сброс
  некорректного фильтра. MANAGER — кнопка «Закупить» (M7).
- `/app/inventory/:id`: `GET /inventory/{id}` + `GET /inventory/{id}/history`.
  Шапка: `id`, `typeName`, `size`, `state`/`condition` badges, `wearPercent`, `spotAddress`,
  `price`. Секции:
  - «История» — `HistoryEntry` (`type` по-русски, `date`, `description`, `amount`, `referenceId`);
    сортировка по дате desc; `amount=null` → «—»; ссылка на ремонт/аренду при наличии;
    empty — точный текст «История пуста»;
  - «Повреждение» — FR-UI-INV-04;
  - «Рекомендация» — только MANAGER, FR-UI-INV-06;
  - «Тариф» — только MANAGER, FR-UI-INV-07;
  - «Списание» — только MANAGER, FR-UI-INV-08 (M7).
  `404` → «Инвентарь не найден»; `403` → `/forbidden`.
- `DamageDialog`: `description` (required, ≤2000), `repairCenterId` (select, optional,
  «Не выбран»). Успех `201` → тост «Повреждение зафиксировано», показать заявку
  (`PENDING`, `price=0` → «Цена не оценена»), ссылка `/app/repairs/:id`; карточка refetch
  (`NEEDS_REPAIR`, `DAMAGED`). `409 REPAIR_INVALID_STATE` → «По предмету уже есть открытая
  заявка или предмет недоступен»; `404`; `403`.
- `/app/inventory/attention` (только MANAGER; маршрут объявлен до `:id`):
  `GET /inventory/attention?spotId`; колонки `inventoryId`, `typeName`, `size`, `spotAddress`,
  `state`, `condition`, `wearPercent`, `reason`; фильтр `spotId`; без пагинации, клиентская
  сортировка `wearPercent desc` и фильтр по подстроке типа. Empty «Позиций, требующих
  внимания, нет»; кассир → `/forbidden`.
- `RecommendationCard` (секция): `recommendedAction` «Ремонт/Списание/Отложить», `repairCost`,
  `newItemPrice`, `remainingDurabilityDays` («Остаток срока: N дн.», null → «—»), `reasons[]`.
  Кнопки только ведут к поддержанным действиям: «Оформить ремонт» → `/app/repairs`,
  «Списать» → `WriteOffDialog`, «Закупить» → `PurchaseDialog`/`/app/admin/types`.
  `404` → «Рекомендация недоступна».
- `PricingDialog`: `spotId` (select, required), `price` (number, required, ≥0, 2 знака).
  Успех `204` → тост «Тариф сохранён», карточка refetch. `404`/`400`; кассиру недоступно.
- `InventoryStore` / `InventoryDetailStore` / `AttentionStore` — контракты выше.
  `InventoryListPage`/`InventoryDetailPage`/`InventoryAttentionPage` читают сигналы;
  dialogs вызывают API/store, затем страница делает `refresh(id)`/`load()`.

**Тесты:**

`features/staff/inventory/inventory.store.spec.ts`
(filters/sort/debounce/reset page, employee strips spotId, manager passes, invalidate),
`features/staff/inventory/inventory-list-page.spec.ts`
(EMPLOYEE без spotId, manager select, empty/400),
`features/staff/inventory/inventory-detail.store.spec.ts`
(item/history independent, `load/refresh/loadHistory/loadRecommendation`, no cross-feature),
`features/staff/inventory/inventory-detail-page.spec.ts`
(role blocks, history null amount, 403/404),
`features/staff/inventory/attention.store.spec.ts` + `inventory-attention-page.spec.ts`
(manager only, `spotId`, no pagination, reason/sort),
`features/staff/inventory/recommendation-card/recommendation-card.spec.ts`
(input mapping, null → «—», action outputs),
`features/staff/inventory/damage-dialog/damage-dialog.spec.ts`
(inputs, validation, 201 `created`+`closed`, 409/404/403),
`features/staff/inventory/pricing-dialog/pricing-dialog.spec.ts`
(inputs, negative blocked, 204 `saved`+`closed`, manager only).
Моки: `InventoryApi`, `CatalogApi`, `DataInvalidationService`, `ConfirmService`,
`HttpTestingController`.

**Приёмка:**

- Кассир не видит выбора чужой точки; получает только свою.
- `state=NEEDS_REPAIR` фильтрует; `sort=wearPercent,desc` меняет порядок; `search` не
  отправляет запрос на каждый символ.
- Карточка показывает историю; у кассира нет «Рекомендация/Тариф/Списание»; чужая точка → `403`.
- Повреждение меняет бейджи без reload; повтор → `409`; `price=0` → «Цена не оценена».
- Attention только MANAGER; `reason` виден; кассир → `/forbidden`.
- Рекомендация null-поля → «—»; кнопки ведут на существующие экраны.
- Тариф сохраняется, виден в поиске; отрицательная цена блокируется.

**Commit:** `feat(m6): add inventory list, detail, history, damage, attention and pricing`

---

### M7 — Ремонт, списание, закупка

**Цель:** замкнуть U012–U014: заявки на ремонт, решение/завершение, списание, закупка.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-REP-01…04`, `FR-UI-INV-08`, `FR-UI-INV-09` |
| Зависимости | M6 |
| Вне объёма | журнал решений/уведомления работникам (API нет) |

**Файлы:**

- `features/staff/repairs/repairs-list-page.*`, `repair-detail-page.*`, `repairs.store.ts`,
  `repair-detail.store.ts`, `repair-update-form/*`, `complete-repair-dialog/*`
- `features/staff/inventory/write-off-dialog/*`, `purchase-dialog/*`
- `features/staff/inventory/inventory-list-page.*` (кнопка «Закупить»),
  `inventory-detail-page.*` (секция «Списание», ссылки)

**API:** `GET /repair-requests`, `GET /repair-requests/{id}`,
`PATCH /repair-requests/{id}`, `POST /repair-requests/{id}/complete`,
`GET /repair-centers`, `POST /inventory/{id}/write-off`, `POST /inventory/purchases`,
`GET /inventory-types`, `GET /spots`, `GET /inventory`.

**Контракты M7 (signals/methods/inputs/outputs):**

`features/staff/repairs/repairs.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class RepairsStore {
  readonly items = signal<RepairRequest[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<RepairQuery>({ page: 0, size: 20 });

  load(patch?: Partial<RepairQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<RepairQuery>): void; // сбрасывает page=0
  invalidate(): void;
}
```

- `load`/`patchQuery`: `spotId` только для `MANAGER`; `EMPLOYEE` не отправляет.
- `invalidate()` — stale-флаг; следующий `load()` перезапрашивает.

`features/staff/repairs/repair-detail.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class RepairDetailStore {
  readonly item = signal<RepairRequest | null>(null);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);

  load(id: number): void;
  refresh(id: number): void;
  update(id: number, body: RepairUpdateRequest): Observable<RepairRequest>;
  complete(id: number): Observable<RepairRequest>;
}
```

- `update`/`complete` обновляют `item` результатом и вызывают
  `DataInvalidationService.invalidate('repairs','inventory')`.
- `409 REPAIR_INVALID_STATE` пробрасывается; страница делает refetch/скрывает кнопки.
- Нет cross-feature импортов.

`RepairUpdateForm` (`features/staff/repairs/repair-update-form/*`):

```ts
@Component({ selector: 'gp-repair-update-form', standalone: true })
export class RepairUpdateForm {
  readonly repair = input.required<RepairRequest>();
  readonly repairCenters = input.required<RepairCenter[]>();

  readonly saved = output<RepairRequest>();
  readonly cancelled = output<void>();
}
```

- Поля: `repairCenterId`, `price` (≥0), `status` только
  `PENDING→IN_PROGRESS`, `PENDING→CANCELLED`, `IN_PROGRESS→CANCELLED`;
  `COMPLETED` в select отсутствует.
- «Сохранить» активна только при изменении хотя бы одного поля; форма не вызывает API —
  страница вызывает `RepairDetailStore.update(id, body)` и обрабатывает `saved`/`cancelled`.
- При `CANCELLED` показывает текст «Статус предмета не изменится».

`CompleteRepairDialog` (`features/staff/repairs/complete-repair-dialog/*`):

```ts
@Component({ selector: 'gp-complete-repair-dialog', standalone: true })
export class CompleteRepairDialog {
  readonly repair = input.required<RepairRequest>();
  readonly completed = output<RepairRequest>();
  readonly closed = output<void>();
}
```

- Подтверждение «Завершить ремонт? Предмет вернётся в наличие (или останется
  забронированным).»; вызывает `RepairDetailStore.complete(id)` (не `RepairApi` напрямую).
- Успех `200` → `completed(RepairRequest)`, затем `closed()`; страница refetch.
- `409 REPAIR_INVALID_STATE` → сообщение, не закрывать; `403`/`404` — по §4.7.

`PurchaseDialog`/`WriteOffDialog` остаются в `features/staff/inventory` (M6);
`RepairDetailPage` не импортирует их, а ведёт на `/app/inventory/:id` для решения `WRITE_OFF`.
После purchase/write-off — `DataInvalidationService.invalidate('inventory','analytics')`.

**Маршруты M7:** добавляет `/app/repairs`, `/app/repairs/:id`; dialogs остаются в
`features/staff/inventory` (см. границы файлов).

**UI/поведение:**

- `/app/repairs`: `GET /repair-requests?page&size&status&spotId`; колонки `id`, `inventoryId`,
  `typeName`, `size`, `repairCenterAddress`, `price`, `status`, `createdAt`, `completedAt`;
  фильтр `status`; `EMPLOYEE` без `spotId`, `MANAGER` с select; `price=0` → «Цена не оценена».
  Empty «Заявок нет».
- `/app/repairs/:id`: все поля `RepairRequest`; описание; блок «Решение»:
  `repairCenterId` (select), `price` (number ≥0, 0 → «Цена не оценена»), `status` только
  допустимые переходы `PENDING → IN_PROGRESS`, `PENDING → CANCELLED`,
  `IN_PROGRESS → CANCELLED`; `COMPLETED` в select отсутствует. «Сохранить» (PATCH) активна
  при изменении хотя бы одного поля. «Завершить ремонт» для `PENDING`/`IN_PROGRESS`.
  Для MANAGER — ссылки «Списать предмет» / «Закупить» как поддержанные способы решения.
  Журнала решений/комментариев нет.
- Завершение: `p-confirmDialog` «Завершить ремонт? Предмет вернётся в наличие (или останется
  забронированным).»; успех `200` → тост, refetch (`COMPLETED`, `completedAt`), ссылка на предмет.
  `409 REPAIR_INVALID_STATE` → «Заявка уже завершена или отменена» + refetch.
- Отмена: пункт «Отменить заявку» с подтверждением; `PATCH status=CANCELLED`; текст
  «Статус предмета не изменится» (OQ-8); доступна только из `PENDING`/`IN_PROGRESS`.
- `WriteOffDialog`: `reason` select (`OVER_WORN` «Износ», `BROKEN_BEYOND_REPAIR`
  «Не подлежит ремонту», `LOST` «Утрата», `EXPIRED` «Истёк срок эксплуатации»);
  `exploitationDays` integer ≥0 optional. Подтверждение с текстом «Списание снимет предмет
  с остатков и удалит будущие брони. Действие необратимо.»; успех `204` → тост, refetch
  (`WRITTEN_OFF`). `409 INVENTORY_NOT_AVAILABLE` → «Нельзя списать: предмет в аренде,
  в перевозке или уже списан».
- `PurchaseDialog`: строки `typeId` (required), `size` (required >0), `bookingPercent`
  (required 0–100), `purchasePrice` (required ≥0), `source` (required ≤255), `spotId`
  (optional), `rentalPrice` (optional ≥0). «Добавить строку»/«Удалить строку»; минимум одна;
  `rentalPrice` без `spotId` → «Укажите точку для тарифа»; проверка перед отправкой.
  Успех `201` → тост «Закуплено N предметов», показать `inventoryId`/`purchaseId`, ссылка
  «Открыть инвентарь» (первый), refetch списка. `400` с путями (`items[0].size`) —
  подсветить строку; `409` → «Конфликт данных при закупке»; ошибка во второй строке
  не создаёт первую.
- **Границы файлов:** `WriteOffDialog`/`PurchaseDialog` принадлежат `features/staff/inventory`
  и не импортируются из `features/staff/repairs`. `repair-detail-page` для решения
  `WRITE_OFF` показывает ссылки «Списать предмет»/«Закупить», ведущие на
  `/app/inventory/:id` (и `/app/inventory`), где уже есть соответствующие секции. Никаких
  cross-feature импортов.
- `RepairsStore` / `RepairDetailStore` / `RepairUpdateForm` / `CompleteRepairDialog` —
  контракты выше; `selected`/`loadDetail` не используются, детальная страница работает
  через `RepairDetailStore`.

**Тесты:**

`features/staff/repairs/repairs.store.spec.ts`
(employee strips spotId, manager passes, patch resets page, invalidate),
`features/staff/repairs/repairs-list-page.spec.ts` (employee/manager, price=0),
`features/staff/repairs/repair-detail.store.spec.ts`
(load/refresh/update/complete, item update, invalidation),
`features/staff/repairs/repair-detail-page.spec.ts`
(transitions, COMPLETED отсутствует, complete 409, cancel),
`features/staff/repairs/repair-update-form/repair-update-form.spec.ts`
(allowed transitions, at least one change, `saved`/`cancelled`, no COMPLETED),
`features/staff/repairs/complete-repair-dialog/complete-repair-dialog.spec.ts`
(confirm, 409, `completed`+`closed`),
`features/staff/inventory/write-off-dialog/write-off-dialog.spec.ts`
(reason required, confirm, 204/409, `writtenOff`+`closed`),
`features/staff/inventory/purchase-dialog/purchase-dialog.spec.ts`
(row validation, rentalPrice без spot, bulk 400 path, 201 ids, `purchased`+`closed`).
Моки: `RepairApi`, `InventoryApi`, `CatalogApi`, `DataInvalidationService`, `ConfirmService`.
`core/services/data-invalidation.service.spec.ts` — все пять ключей:
`bookings`, `rents`, `inventory`, `repairs`, `analytics` (increment/version/invalidate).

**Приёмка:**

- `PATCH` с ценой и `IN_PROGRESS` сохраняется, предмет «В ремонте»; `COMPLETED` через PATCH
  недоступен; после `CANCELLED` кнопка завершения скрыта.
- Завершение → `COMPLETED`, `completedAt`; повтор → `409`, кнопка скрыта; предмет снова «В наличии».
- Списание меняет статус; предмет в аренде не списывается (`409`); подтверждение обязательно.
- Закупка двух предметов возвращает два id; ошибка во второй строке не создаёт первую;
  `rentalPrice` без точки блокируется на клиенте.
- Журнала решений/истории решений в UI нет.

**Commit:** `feat(m7): add repairs, write-off and purchase flows`

---

### M8 — Перевозки

**Цель:** менеджер создаёт перевозку, сотрудник упаковывает/отправляет/принимает, менеджер отменяет.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-TRF-01…09` |
| Зависимости | M6 (выбор предметов через `/inventory`), M2 |
| Вне объёма | фиксация недостачи/повреждения при приёмке (API нет) |

**Файлы:**

- `features/staff/transfers/transfers-list-page.*`, `transfer-detail-page.*`,
  `transfer-create-page.*`, `transfers.store.ts`, `transfer-detail.store.ts`
- `features/staff/transfers/add-transfer-items-dialog/*`

**API:** `GET /transfers`, `POST /transfers`, `GET /transfers/{id}`,
`POST /transfers/{id}/inventory`, `DELETE /transfers/{id}/inventory/{inventoryId}`,
`POST /transfers/{id}/ship`, `POST /transfers/{id}/deliver`, `POST /transfers/{id}/cancel`,
`GET /spots`, `GET /inventory?spotId=<sender>&size=100&state=AVAILABLE`.

**Контракты M8 (signals/methods/inputs/outputs):**

`features/staff/transfers/transfers.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class TransfersStore {
  readonly items = signal<Transfer[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<TransferQuery>({ page: 0, size: 20 });

  load(patch?: Partial<TransferQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<TransferQuery>): void; // сбрасывает page=0
  invalidate(): void;
}
```

- `EMPLOYEE` видит только перевозки, где его точка отправитель/получатель; `senderSpotId`/
  `recipientSpotId` из query вырезаются, backend ограничивает выборку.
- `MANAGER` может передавать `senderSpotId`/`recipientSpotId`; фильтры синхронизируются с URL.
- `patchQuery` сбрасывает `page=0`; `invalidate()` — stale до следующего `load`.

`features/staff/transfers/transfer-detail.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class TransferDetailStore {
  readonly item = signal<Transfer | null>(null);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);

  load(id: number): void;
  refresh(id: number): void;
  addItems(id: number, body: TransferItemsRequest): Observable<Transfer>;
  removeItem(id: number, inventoryId: number): Observable<Transfer>;
  ship(id: number): Observable<Transfer>;
  deliver(id: number): Observable<Transfer>;
  cancel(id: number): Observable<Transfer>;
}
```

- Все действия обновляют `item` результатом и вызывают
  `DataInvalidationService.invalidate('inventory')`; список перевозок обновляется
  локальным `TransfersStore.invalidate()`/refetch.
- `cancel` — MANAGER only (проверка в page/guard); `ship`/`deliver` — по статусу/роли.
- `409 TRANSFER_INVALID_STATE`/`INVENTORY_NOT_ON_SPOT` пробрасываются.

`TransferCreateForm` (`features/staff/transfers/transfer-create-form/*`):

```ts
export interface TransferCreateQuery {
  senderSpotId: number | null;
  recipientSpotId: number | null;
  inventoryIds: number[];
}

@Component({ selector: 'gp-transfer-create-form', standalone: true })
export class TransferCreateForm {
  readonly spots = input.required<Spot[]>();
  readonly inventoryItems = input.required<InventoryItem[]>();
  readonly query = input<TransferCreateQuery>({ senderSpotId: null, recipientSpotId: null, inventoryIds: [] });

  readonly create = output<TransferCreateRequest>();
  readonly cancel = output<void>();
}
```

- Валидация: обе точки выбраны и различаются; `price >= 0`; `inventoryIds` optional,
  без дубликатов; выбранные предметы принадлежат точке-отправителю.
- Prefill `senderSpotId`/`recipientSpotId` из query (analytics) и optional `inventoryIds`;
  невалидные/чужие id отбрасываются.
- Форма не вызывает API; `TransferCreatePage` подписывается на `create` и вызывает
  `TransferApi.create`, затем навигирует `/app/transfers/:id`.

`AddItemsDialog` (`features/staff/transfers/add-transfer-items-dialog/*`):

```ts
@Component({ selector: 'gp-add-items-dialog', standalone: true })
export class AddItemsDialog {
  readonly transfer = input.required<Transfer>();
  readonly candidates = input.required<InventoryItem[]>();
  readonly added = output<Transfer>();
  readonly closed = output<void>();
}
```

- Чекбоксы доступных предметов отправителя; поиск по типу/размеру — на клиенте.
- Успех `POST /transfers/{id}/inventory` → `added(Transfer)`, затем `closed()`;
  страница обновляет состав/остатки.
- `409 TRANSFER_INVALID_STATE`, `409 INVENTORY_NOT_ON_SPOT`, `400` дубликаты — сообщения,
  диалог не закрывается.
- **U004 alternate NOT SUPPORTED:** приём — только `deliver`; полей недостачи/повреждения
  при приёмке нет.

**Маршруты M8:** добавляет `/app/transfers`, `/app/transfers/new` (строго до
`/app/transfers/:id`), `/app/transfers/:id`.

**UI/поведение:**

- `/app/transfers`: `GET /transfers?page&size&status&senderSpotId&recipientSpotId`;
  `id`, `senderAddress`, `recipientAddress`, `price`, `status`, `items.length`; фильтр
  `status`; фильтры точек — только MANAGER; сортировка `id,desc`; «Создать перевозку» —
  только MANAGER. Empty «Перевозок нет» (+ «Создать» для менеджера).
- `/app/transfers/new` (MANAGER; маршрут до `:id`): `senderSpotId` (required),
  `recipientSpotId` (required, ≠ sender), `price` (required ≥0), `inventoryIds` (optional
  multi-select из `GET /inventory?spotId=<sender>&size=100&state=AVAILABLE`); дубликаты
  запрещены. Prefill из query: `senderSpotId`, `recipientSpotId`, optional
  `inventoryIds` (comma-separated) читаются `ActivatedRoute.snapshot.queryParamMap`;
  невалидные/чужие id отбрасываются. Успех `201` → тост «Перевозка создана»,
  `/app/transfers/:id`.
  «Отклонить рекомендацию» = не создавать (кнопка «Не создавать»/уход); отдельного
  статуса «отклонено» нет. `400` (точки совпадают/невалидный предмет), `409` (предмет
  уже в другой посылке), `403`.
- `/app/transfers/:id`: адреса, цена, badge, таблица `inventoryId`, `typeName`, `size`.
  Действия:
  - `CREATED` + отправитель/менеджер: «Добавить предметы», «Убрать» у строки, «Отправить»;
  - `IN_TRANSIT` + получатель/менеджер: «Принять»;
  - `CREATED`/`IN_TRANSIT` + менеджер: «Отменить»;
  - `DELIVERED`/`CANCELLED`: только просмотр.
  Пустой состав — «Посылка пуста»; `404`/`403`.
- `AddItemsDialog`: inputs `transfer`, `candidates`; outputs `added`, `closed`; чекбоксы
  доступных предметов отправителя, поиск по типу/размеру на клиенте; успех `200` → тост,
  `added(Transfer)`, состав обновляется; после добавления предметы исчезают из остатков
  отправителя. `409 TRANSFER_INVALID_STATE` → «Перевозка уже отправлена — изменение состава
  невозможно»; `409 INVENTORY_NOT_ON_SPOT`; `400` дубликаты.
- «Убрать»: подтверждение; `DELETE`; успех `200` → тост «Предмет возвращён на точку»;
  `409 TRANSFER_INVALID_STATE`; `404`.
- «Отправить»: подтверждение; `POST ship`; успех `200` → badge «В пути»; `409` если пусто/уже отправлено.
- «Принять»: подтверждение «Подтвердите приём всей посылки. Недостача/повреждение при
  приёмке в системе не фиксируются.»; `POST deliver`; успех `200` → «Доставлено»;
  `409 TRANSFER_INVALID_STATE`.
- «Отменить» (MANAGER): подтверждение «Отменить перевозку? Предметы вернутся на точку-отправителя.»;
  `POST cancel`; успех `200` → «Отменено»; `409` для `DELIVERED`/`CANCELLED`.
- **U004 alternate / U009 запрещены:** форма приёма — только подтверждение; нет полей
  «недостача», «повреждённые предметы», «отчёт о недостаче»; после `deliver` отчёт не создаётся.
- `TransfersStore` / `TransferDetailStore` / `TransferCreateForm` / `AddItemsDialog` —
  контракты выше; `selected`/`loadDetail` не используются, детальная страница работает
  через `TransferDetailStore`.

**Тесты:**

`features/staff/transfers/transfers.store.spec.ts`
(employee strips sender/recipient spot filters, manager passes, patch resets page, invalidate),
`features/staff/transfers/transfers-list-page.spec.ts` (role/status filters, manager create),
`features/staff/transfers/transfer-create-form/transfer-create-form.spec.ts`
(same spots blocked, price≥0, duplicate/foreign items, prefill/invalid ids, `create`/`cancel`),
`features/staff/transfers/transfer-create-page.spec.ts`
(prefill from `senderSpotId/recipientSpotId/inventoryIds`, create success → navigate),
`features/staff/transfers/transfer-detail.store.spec.ts`
(add/remove/ship/deliver/cancel updates item, invalidation, 409),
`features/staff/transfers/transfer-detail-page.spec.ts`
(actions by status/role, 409),
`features/staff/transfers/add-transfer-items-dialog/add-transfer-items-dialog.spec.ts`
(selection, duplicates, 409, `added`+`closed`).
Assert: в `transfer-detail-page` нет текстов «недостача», «повреждённые предметы»,
«отчёт о недостаче».

**Приёмка:**

- Кассир видит только перевозки, где его точка отправитель/получатель; менеджер — все.
- Перевозка 1→2 создаётся `CREATED`; одинаковые точки блокируются.
- После добавления предмет виден в составе и отсутствует в остатках отправителя.
- `IN_TRANSIT` → состав не редактируется; пустая посылка не отправляется (`409`).
- Приём → `DELIVERED`, предметы у получателя; альтернативного потока с недостачей нет.
- Отмена из `DELIVERED` недоступна; кнопка только у менеджера.

**Commit:** `feat(m8): add transfers create, package, ship, deliver and cancel`

---

### M9 — Уведомления и polling-счётчик

**Цель:** сотрудник читает уведомления, менеджер создаёт; shell показывает актуальный счётчик.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-NTF-01…03`, `FR-UI-SHELL-03` |
| Зависимости | M2 (shell), M1 (polling service) |
| Вне объёма | уведомления клиентам (U019), WebSocket/SSE |

**Файлы:**

- `features/staff/notifications/notifications-page.*`, `notifications.store.ts`,
  `notification-create-dialog/*`
- `layout/staff-shell/notification-bell/*` (финальное подключение счётчика)

**API:** `GET /notifications`, `GET /notifications/unread-count`,
`POST /notifications/{id}/read`, `POST /notifications/read-all`, `POST /notifications`,
`GET /employees?size=100` (выбор получателей).

**Контракты M9 (signals/methods/inputs/outputs):**

`features/staff/notifications/notifications.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class NotificationsStore {
  readonly items = signal<Notification[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<NotificationQuery>({ page: 0, size: 20, unreadOnly: false });
  readonly unreadCount = signal(0);

  load(patch?: Partial<NotificationQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  setUnreadOnly(unreadOnly: boolean): void;
  markRead(id: number): Observable<void>;
  markAllRead(): Observable<void>;
  create(body: NotificationCreateRequest): Observable<Notification>;
  invalidate(): void;
}
```

- `setUnreadOnly` обновляет query и сбрасывает `page=0`; `load`/`reload` — список.
- `markRead` → `POST /notifications/{id}/read`; `204` → локально `isRead=true`/`readAt`,
  `unreadCount` decrement; повтор идемпотентен.
- `markAllRead` → `POST /notifications/read-all`; `204` → локально все `isRead=true`,
  `unreadCount=0`; без подтверждения.
- `create` → `POST /notifications` (MANAGER only), затем `invalidate()`/refetch.
- `invalidate()` — stale-флаг; polling в store **не** запускается.

`NotificationBell` (`layout/staff-shell/notification-bell/*`):

```ts
@Component({ selector: 'gp-notification-bell', standalone: true })
export class NotificationBell {
  readonly count = input.required<number>();
}
```

- Только отображение: badge при `count > 0`, скрыт при `0`, `aria-label="Уведомления"`.
- **Не** запускает polling и не инжектит `NotificationPollingService`.
- `StaffShell` передаёт `count = polling.unreadCount()` и владеет `start()/stop()`.

`CreateNotificationDialog` (`features/staff/notifications/notification-create-dialog/*`):

```ts
@Component({ selector: 'gp-create-notification-dialog', standalone: true })
export class CreateNotificationDialog {
  readonly employees = input.required<Employee[]>();
  readonly created = output<Notification>();
  readonly closed = output<void>();
}
```

- MANAGER only; `employeeIds` multiselect (min 1), `message` textarea required ≤2000.
- Успех `201` → `created(Notification)`, затем `closed()`; страница refetch.
- `404` получатель, `400`, `403` — сообщения, диалог не закрывается.

**Маршруты M9:** добавляет `/app/notifications`; `StaffShell` запускает
`NotificationPollingService.start()`.

**UI/поведение:**

- `/app/notifications`: `GET /notifications?page&size&unreadOnly`; `message` как пришло,
  `createdAt`, индикатор `isRead`, `readAt`; серверная пагинация; переключатель
  «Только непрочитанные»; сортировка `createdAt,desc`. Кнопки «Прочитать» у строки,
  «Прочитать все». Непрочитанные отличаются фоном + точкой + текстом, не только цветом.
  Empty «Уведомлений нет».
- «Прочитать»: `POST /notifications/{id}/read`; `204` → локально `isRead=true`, `readAt`,
  счётчик `decrement()`; повтор идемпотентен. `404` → «Уведомление не найдено» + refetch.
- «Прочитать все»: подтверждение не требуется; `POST /notifications/read-all`; `204` →
  локально все `isRead=true`, `setCount(0)`; бейдж исчезает сразу.
- «Создать уведомление» (только MANAGER): `employeeIds` multiselect с поиском (≥1),
  `message` textarea (required ≤2000); `GET /employees?size=100`. Успех `201` → тост
  «Уведомление отправлено», список refetch. `404` получатель, `400`, `403`.
- `NotificationPollingService`:
  - `StaffShell.ngOnInit` → `start()`; `ngOnDestroy` → `stop()`;
  - 45 с (30–60), пауза при `document.hidden`, `refreshNow()` при возврате;
  - ошибки не показываются тостами; счётчик сохраняет последнее значение;
  - `read`/`read-all` обновляют локально, без ожидания polling.
- `NotificationsStore` — контракт выше; `unreadCount` сигнал обновляется `markRead`/
  `markAllRead`; polling в store не запускается.
- `NotificationBell` получает только `count`; `StaffShell` — владелец polling lifecycle.

**Тесты:**

`features/staff/notifications/notifications.store.spec.ts`
(query/page/size/unreadOnly, markRead/markAllRead/decrement, create/invalidate),
`features/staff/notifications/notifications-page.spec.ts`
(unread styling, filter, read/decrement, read-all, 404),
`features/staff/notifications/notification-create-dialog/notification-create-dialog.spec.ts`
(input `employees`, min 1 recipient, message required, 201 `created`+`closed`, 403),
`core/services/notification-polling.service.spec.ts`
(45s, hidden pause, visibility refresh, silent error, no overlap, clamp 30–60),
`layout/staff-shell/notification-bell/notification-bell.spec.ts`
(input `count`, badge visible/0 hidden, aria-label, no polling injection).
Использовать `vi.useFakeTimers()` и `document.hidden` mock; `HttpTestingController`.

**Приёмка:**

- После «Прочитать все» бейдж исчезает сразу; `readAt` отображается; повторный клик без ошибки.
- `unreadOnly` работает; непрочитанные визуально отличаются.
- При скрытой вкладке запросов нет; при возврате — немедленный опрос.
- Менеджер создаёт уведомление двум сотрудникам; оно видно под их аккаунтами; счётчик растёт.
- WebSocket/SSE отсутствуют.

**Commit:** `feat(m9): add notifications, read actions and polling badge`

---

### M10 — Аналитика, отчёты, прогноз, рекомендации

**Цель:** менеджер видит KPI/отчёты/графики, экспортирует CSV/XLSX, пересчитывает прогноз,
открывает форму перевозки из рекомендации.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-ANL-01…07` |
| Зависимости | M1 (blob/download, ChartCard), M8 (переход в `/app/transfers/new`) |
| Вне объёма | PDF, сохранённые отчёты, аудит, внешние источники прогноза |

**Файлы:**

- `features/staff/analytics/analytics-dashboard-page.*`, `reports-page.*`,
  `forecast-page.*`, `transfer-advice-page.*`
- `features/staff/analytics/analytics.store.ts`, `reports.store.ts`,
  `forecast.store.ts`, `transfer-advice.store.ts`
- `shared/ui/chart-card/*` (используется всеми графиками)

**API:** `GET /analytics/dashboard`, `GET /analytics/financial`, `GET /analytics/inventory`,
`GET /analytics/reports`, `GET /analytics/reports/export`,
`GET /analytics/forecast`, `POST /analytics/forecast/refresh`,
`GET /analytics/transfer-advice`.

**Контракты M10 (signals/methods):**

`features/staff/analytics/analytics.store.ts`:

```ts
export interface AnalyticsQuery {
  from: string;
  to: string;
  spotId?: number;
}

@Injectable({ providedIn: 'root' })
export class AnalyticsStore {
  readonly dashboard = signal<Dashboard | null>(null);
  readonly financial = signal<FinancialReport | null>(null);
  readonly inventory = signal<InventoryReport | null>(null);

  readonly loadingDashboard = signal(false);
  readonly loadingFinancial = signal(false);
  readonly loadingInventory = signal(false);

  readonly errorDashboard = signal<ApiProblem | null>(null);
  readonly errorFinancial = signal<ApiProblem | null>(null);
  readonly errorInventory = signal<ApiProblem | null>(null);

  readonly query = signal<AnalyticsQuery>({ from: '', to: '', spotId: undefined });

  loadDashboard(query: AnalyticsQuery): void;
  loadFinancial(query: AnalyticsQuery): void;
  loadInventory(query: InventoryReportQuery): void;

  validateRange(from: string, to: string): boolean; // false if from > to
  readonly dashboardChart: Signal<ChartData<'bar'>>;
  readonly financialChart: Signal<ChartData<'bar'>>;
}
```

- Секции независимы: ошибка dashboard не очищает financial/inventory.
- `load*` валидирует диапазон; `from > to` → `error*`/сообщение, запрос не отправляется.
- `dashboardChart`/`financialChart` — селекторы для `ChartCard` (2D, палитра UI_GUIDELINES).

`features/staff/analytics/reports.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class ReportsStore {
  readonly report = signal<ReportResponse | null>(null);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<ReportQuery>({
    type: 'FINANCIAL', from: '', to: '', spotId: undefined, typeId: undefined
  });

  load(query: ReportQuery): void;
  export(query: ExportReportQuery): Observable<HttpResponse<Blob>>;
  readonly chart = signal<ChartData<'bar'> | null>(null);
}
```

- `columns[]`/`rows[]`/`totals` — динамические; `totals` `Record<string, unknown>` с fallback.
- `chart` — первая строковая колонка → label, первая числовая → value; нет подходящих
  колонок/строк → `null` (таблица без графика, без ошибки).
- `export` не передаёт `typeId` (в API экспорта такого параметра нет), только
  `type/format/from/to/spotId`; blob-ошибка не сохраняется.
- `DownloadService` — единственный export-хелпер; отдельный `ReportExportService` не нужен.

`features/staff/analytics/forecast.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class ForecastStore {
  readonly items = signal<ForecastItem[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<DateRangeQuery>({ from: '', to: '', spotId: undefined });

  load(query: DateRangeQuery): void;
  refresh(): void; // POST 204 → reload
  readonly chart: Signal<ChartData<'bar'>>;
}
```

`features/staff/analytics/transfer-advice.store.ts`:

```ts
export interface TransferPrefill {
  senderSpotId: number;
  recipientSpotId: number;
}

@Injectable({ providedIn: 'root' })
export class TransferAdviceStore {
  readonly items = signal<TransferAdvice[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly horizonDays = signal(3);

  load(horizonDays?: number): void;
  createTransferPrefill(item: TransferAdvice): TransferPrefill; // только две точки
}
```

- `createTransferPrefill` не добавляет `inventoryIds` и не создаёт уведомлений.
- `horizonDays` 1–30; `load(0)`/`>30` блокируется до запроса.

**Маршруты M10:** добавляет `/app/analytics`, `/app/analytics/reports`,
`/app/analytics/forecast`, `/app/analytics/transfers` (все `roleGuard(['MANAGER'])`).

**UI/поведение:**

- `/app/analytics`:
  - фильтр `from`, `to` (default: первый день текущего месяца — сегодня), `spotId` (select);
  - KPI-карточки: `revenue`, `expenses`, `profit`, `utilizationPercent`, `rentsCount`,
    `bookingsCount`, `returnsCount`, `damagesCount`, `writeOffsCount`, `purchasesCount`,
    `repairsCount`, `transfersCount`; деньги `1 500,00 ₽`, проценты `12,5 %`;
  - график «Доходы/расходы/прибыль» + таблица-дубль;
  - вкладки «Финансы» (`GET /analytics/financial`) и «Инвентарь» (`GET /analytics/inventory`):
    финансовые строки с русскими подписями (`rent_income` → «Доход от аренды», `purchases` →
    «Закупки», `repairs` → «Ремонт», иное — как есть), итоги `income/expenses/profit`;
    инвентарные строки `typeName`, `size`, `total`, `rented`, `available`, `needsRepair`,
    `writtenOff`, `utilizationPercent`; итоговая строка считается на клиенте и помечена «Итого»;
  - **ANL-02:** во вкладке «Финансы» — обязательный `ChartCard` (`type="bar"`):
    `rows[]` → `category` = метка, `amount` = значение; под графиком — текстовая таблица-дубль
    тех же строк. Если `rows` пуст — chart не рендерится, показывается empty-state.
  - `from > to` → ошибка до запроса; `400` → сообщение у `from`;
  - empty (все нули/нет строк) → «За период данных нет»/«Нет операций за период»;
  - каждый график — с текстовой таблицей-дублем.
- `/app/analytics/reports`:
  - фильтры `type` (`FINANCIAL` «Финансовый», `INVENTORY` «По инвентарю»), `from`, `to`,
    `spotId`, `typeId` (только INVENTORY); смена `type` сбрасывает `typeId` для финансового;
  - таблица динамическая по `columns[]`/`rows[]`, не хардкод; `totals` — карточки
    (`Record<string, unknown>`: числа форматируются как деньги/проценты по эвристике,
    строки — как есть, `null/undefined` → «—»); `generatedAt` → «Сформирован: dd.MM.yyyy, HH:mm»;
    клиентская сортировка по колонкам;
  - **ANL-04:** динамический `ChartCard`: первая строковая колонка `columns[]` → метка,
    первая числовая колонка → значение; под графиком — таблица-дубль. Если нет ни строковой,
    ни числовой колонки (или нет строк) — **только таблица, без графика и без ошибки**;
  - пусто → «Отчёт пуст за выбранный период»; `400` — сообщение;
  - экспорт: кнопки «CSV», «XLSX»; текущие параметры + `format`; `responseType:'blob'`;
    `typeId` в экспорт **не передаётся** — в `GET /analytics/reports/export` такого параметра
    нет; это осознанное ограничение (экспорт по `type/from/to/spotId`);
    имя из `Content-Disposition` (`filename*=UTF-8''...` приоритет, затем `filename`),
    fallback `report_<type>_<yyyyMMdd>.<csv|xlsx>`; `revokeObjectURL`; тост «Файл сформирован»;
    ошибка blob (`application/problem+json`) читается как текст, файл не сохраняется;
    PDF-кнопки нет.
- `/app/analytics/forecast`: `GET /analytics/forecast?from&to&spotId` (default сегодня/+3 дня);
  таблица `forecastDate`, `spotId`, `typeName`, `typeId`, `size`, `amount`, `demandLevel`
  (badge «Низкий/Средний/Высокий/Пиковый»); график `amount` по датам + таблица-дубль;
  «Пересчитать прогноз» → `POST /refresh`, `204` → тост + повторный GET; пояснение
  «Прогноз строится по истории аренд; внешние источники (погода, праздники, конкуренты)
  не используются». Empty «Прогноз не сформирован» + «Пересчитать».
- `/app/analytics/transfers`: `GET /analytics/transfer-advice?horizonDays` (1–30, default 3);
  таблица `senderSpotId`, `recipientSpotId`, `typeName`, `size`, `amount`,
  `estimatedTransferCost`, `expectedRevenue`, `profitable` (badge «Выгодно/Невыгодно»), `reason`;
  «Создать перевозку» у выгодной строки → `/app/transfers/new` с query
  `senderSpotId`, `recipientSpotId` (без `inventoryIds` — подбор вручную); уведомления
  не создаются. `horizonDays=0` блокируется; `400` — сообщение.
- `AnalyticsStore` / `ReportsStore` / `ForecastStore` / `TransferAdviceStore` —
  контракты выше; страницы читают сигналы и вызывают `load*`/`export`/`refresh`.
  `ChartCard` используется для каждого графика + таблица-дубль; нет данных → только таблица.

**Тесты:**

`features/staff/analytics/analytics.store.spec.ts`
(independent dashboard/financial/inventory, per-section loading/error, validateRange,
chart selectors),
`analytics-dashboard-page.spec.ts` (KPI, profit=revenue-expenses, from>to, tabs, empty, 400;
**ANL-02:** финансовый `ChartCard` строится из `rows[]` (`category`→label, `amount`→value),
под графиком таблица-дубль),
`reports.store.spec.ts` (load/export, dynamic `columns/rows/totals`, chart fallback,
`typeId` не передаётся), `reports-page.spec.ts`
(dynamic columns, totals, type reset, generatedAt, empty;
**ANL-04:** chart строится по первой строковой/первой числовой колонке, таблица-дубль;
если строковой/числовой колонки нет — только таблица, без chart и без error),
`core/http/download.service.spec.ts` + `reports-page` export
(CSV/XLSX filename, blob error, revokeObjectURL; `typeId` не передаётся),
`forecast.store.spec.ts` (load, refresh 204→reload, chart amount/date),
`forecast-page.spec.ts` (refresh, empty, demand badges),
`transfer-advice.store.spec.ts` (horizonDays, prefill only sender/recipient),
`transfer-advice-page.spec.ts` (horizon 0 blocked, prefill).
`ChartCard` spec: график имеет таблицу-дубль.

**Приёмка:**

- `profit = revenue − expenses`; смена периода обновляет без reload; `from > to` не отправляет.
- ANL-02: финансовый график + таблица-дубль; строки `category/amount` совпадают.
- ANL-04: динамический график по `columns/rows`; при отсутствии подходящих колонок —
  только таблица, без ошибки.
- Финансовые итоги = сумма строк; инвентарная итоговая строка = сумма строк.
- Отчёт `FINANCIAL` отображает колонки из ответа, а не захардкоженные; `totals` видны,
  `unknown` значения не ломают рендер.
- CSV и XLSX скачиваются с корректным расширением/именем; ошибка не скачивает пустой файл;
  повторный экспорт работает; `typeId` в экспорт не входит (ограничение API).
- Прогноз пересчитывается; после refresh список обновляется; пояснение об источниках есть.
- «Создать перевозку» подставляет точки; `horizonDays=0` блокируется; автоуведомлений нет.
- Кассир на любой analytics-маршрут → `/forbidden`.

**Commit:** `feat(m10): add analytics, reports, export, forecast and transfer advice`

---

### M11 — Административные справочники

**Цель:** менеджер управляет сотрудниками, точками, типами инвентаря, пунктами ремонта.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-ADM-01…08` |
| Зависимости | M2 (shell/guards), M1 (формы/таблицы) |
| Вне объёма | invite/approval сотрудников, self-profile, роли/статусы заявок |

**Файлы:**

- `features/staff/admin/employees-page.*`, `employee-create-dialog/*`,
  `employee-edit-dialog/*`, `reset-password-dialog/*`, `employees.store.ts`
- `features/staff/admin/spots-page.*`, `spot-dialog/*`, `spots.store.ts`
- `features/staff/admin/types-page.*`, `inventory-type-dialog/*`, `inventory-types.store.ts`
- `features/staff/admin/repair-centers-page.*`, `repair-center-dialog/*`, `repair-centers.store.ts`

**API:** `GET/POST /employees`, `GET/PATCH/DELETE /employees/{id}`,
`POST /employees/{id}/reset-password`; `GET/POST /spots`, `PATCH/DELETE /spots/{id}`;
`GET/POST /inventory-types`, `PATCH/DELETE /inventory-types/{id}`;
`GET/POST /repair-centers`, `PATCH/DELETE /repair-centers/{id}`.

**Контракты M11 (signals/methods/inputs/outputs):**

`features/staff/admin/employees.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class EmployeesStore {
  readonly items = signal<Employee[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly query = signal<EmployeeQuery>({ page: 0, size: 20 });

  load(patch?: Partial<EmployeeQuery>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<EmployeeQuery>): void; // сбрасывает page=0
  invalidate(): void;

  create(body: EmployeeCreateRequest): Observable<Employee>;
  update(id: number, body: EmployeeUpdateRequest): Observable<Employee>;
  remove(id: number): Observable<void>;
  resetPassword(id: number, body: ResetPasswordRequest): Observable<void>;
}
```

- `EMAIL_TAKEN` → inline у email; `ENTITY_IN_USE`/409 delete → «Объект используется»;
  ошибки пробрасываются как `ApiProblem`.
- `sort` не отправляется; фильтры `position/spotId/search` — в query.

`features/staff/admin/spots.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class SpotsStore {
  readonly items = signal<Spot[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);

  load(): void;
  create(body: SpotRequest): Observable<Spot>;
  update(id: number, body: SpotRequest): Observable<Spot>;
  remove(id: number): Observable<void>;
}
```

`features/staff/admin/inventory-types.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class InventoryTypesStore {
  readonly items = signal<InventoryType[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);

  load(): void;
  create(body: InventoryTypeRequest): Observable<InventoryType>;
  update(id: number, body: InventoryTypeRequest): Observable<InventoryType>;
  remove(id: number): Observable<void>;
}
```

`features/staff/admin/repair-centers.store.ts`:

```ts
@Injectable({ providedIn: 'root' })
export class RepairCentersStore {
  readonly items = signal<RepairCenter[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);

  load(): void;
  create(body: RepairCenterRequest): Observable<RepairCenter>;
  update(id: number, body: RepairCenterRequest): Observable<RepairCenter>;
  remove(id: number): Observable<void>;
}
```

`EmployeeCreateDialog` (`features/staff/admin/employee-create-dialog/*`):

```ts
@Component({ selector: 'gp-employee-create-dialog', standalone: true })
export class EmployeeCreateDialog {
  readonly spots = input.required<Spot[]>();
  readonly created = output<Employee>();
  readonly closed = output<void>();
}
```

- MANAGER only; injects `EmployeesStore`; сам выполняет `create` и обрабатывает
  `EMAIL_TAKEN`/`400` inline. `name` ≤150, `email`, `password` ≥8/≤72, `position`,
  `spotId` required. Успех `201` → `created(Employee)`, затем `closed()`;
  приглашение не отправляется; U006/U008 NOT SUPPORTED.

`EmployeeEditDialog` (`features/staff/admin/employee-edit-dialog/*`):

```ts
@Component({ selector: 'gp-employee-edit-dialog', standalone: true })
export class EmployeeEditDialog {
  readonly employee = input.required<Employee>();
  readonly spots = input.required<Spot[]>();
  readonly updated = output<Employee>();
  readonly closed = output<void>();
}
```

- Injects `EmployeesStore`; `name/email/position/spotId`; `spotId: null` допустим
  (очистка с предупреждением); сам выполняет `update`; `409 EMAIL_TAKEN` inline.
- Успех `200` → `updated(Employee)`, затем `closed()`; `404` inline.

`ResetPasswordDialog` (`features/staff/admin/reset-password-dialog/*`):

```ts
@Component({ selector: 'gp-reset-password-dialog', standalone: true })
export class ResetPasswordDialog {
  readonly employee = input.required<Employee>();
  readonly saved = output<void>();
  readonly closed = output<void>();
}
```

- Injects `EmployeesStore`; `newPassword` ≥8/≤72, `confirm` UI; сам вызывает reset-password.
  Успех `204` → `saved()`, затем `closed()`; `404`; текущая сессия сотрудника завершается.

`SpotDialog` (`features/staff/admin/spot-dialog/*`):

```ts
@Component({ selector: 'gp-spot-dialog', standalone: true })
export class SpotDialog {
  readonly spot = input<Spot | null>(null);
  readonly saved = output<Spot>();
  readonly closed = output<void>();
}
```

- Injects `SpotsStore`; `address` required ≤255; create/update; `409` inline; `404`.
  Delete confirmation and delete 409 — на странице.

`InventoryTypeDialog` (`features/staff/admin/inventory-type-dialog/*`):

```ts
@Component({ selector: 'gp-inventory-type-dialog', standalone: true })
export class InventoryTypeDialog {
  readonly type = input<InventoryType | null>(null);
  readonly saved = output<InventoryType>();
  readonly closed = output<void>();
}
```

- Injects `InventoryTypesStore`; `name` required ≤50; `durabilityDays` optional integer ≥0;
  `409` in-use inline.

`RepairCenterDialog` (`features/staff/admin/repair-center-dialog/*`):

```ts
@Component({ selector: 'gp-repair-center-dialog', standalone: true })
export class RepairCenterDialog {
  readonly center = input<RepairCenter | null>(null);
  readonly saved = output<RepairCenter>();
  readonly closed = output<void>();
}
```

- Injects `RepairCentersStore`; `address` required ≤255; `409` in-use; `404`. Delete
  confirmations — страницы через `ConfirmService`.
- Employee read-only доступ к пунктам ремонта — через M6 damage form (`GET /repair-centers`),
  **не** через M11 admin dialogs.

**Маршруты M11:** добавляет `/app/admin/employees`, `/app/admin/spots`,
`/app/admin/types`, `/app/admin/repair-centers` (все `roleGuard(['MANAGER'])`).

**UI/поведение:**

- `/app/admin/employees`: `GET /employees?page&size&position&spotId&search`; `id`, `name`,
  `email`, `position` по-русски, `spotAddress`; фильтры `position`, `spotId`, `search`
  (debounce); `sort` не отправляется. Empty «Сотрудники не найдены».
  «Добавить сотрудника» (MANAGER): `name` ≤150, `email`, `password` ≥8/≤72 (переключатель
  видимости), `position` `MANAGER|CASHIER|TECHNICIAN`, `spotId` required. Пояснение
  «Сотрудник создаётся сразу активным; приглашение не отправляется». `201` → тост, refetch.
  `409 EMAIL_TAKEN` inline; `400` errors; `403`.
- «Изменить»: `PATCH` без пароля; `spotId` можно очистить (предупреждение о последствиях:
  операции с точкой будут `403`). `200` → тост/refetch; `409`; `404`.
- «Удалить»: `p-confirmDialog` «Удалить сотрудника? Это действие нельзя отменить.»;
  `204` → тост/refetch; `404`/`403`.
- «Сбросить пароль»: `newPassword` ≥8, `confirm` (UI); `204` → тост «Пароль изменён»;
  пояснение «Текущая сессия сотрудника будет завершена»; пароль не логируется/не показывается.
- `/app/admin/spots`: `GET /spots` (без пагинации), `id`, `address`; клиентская сортировка;
  create/edit `address` required ≤255; delete confirm; `409` → «Точку нельзя удалить:
  есть связанные данные»; `404`.
- `/app/admin/types`: `GET /inventory-types`; `name`, `durabilityDays` («730 дн.»/«—»);
  create/edit `name` ≤50, `durabilityDays` optional integer ≥0; `409` при удалении
  используемого типа → «Тип используется инвентарём/закупками»; пустой срок допустим.
- `/app/admin/repair-centers`: `GET /repair-centers`; `id`, `address`; сортировка `id asc`;
  create/edit `address` required ≤255; `409` при удалении используемого → «Пункт используется
  в заявках на ремонт»; `404`. Список доступен кассиру через форму повреждения **без**
  CRUD-кнопок (read-only).
- `EmployeesStore` / `SpotsStore` / `InventoryTypesStore` / `RepairCentersStore` —
  контракты выше. **Dialogs сами инжектят store и выполняют мутацию**; страница только
  открывает диалог, а по `created/updated/saved` делает refetch/invalidate/`DictionaryService.invalidate`.
  Дублирующих page-level CRUD-вызовов нет.

**Тесты:**

`features/staff/admin/employees.store.spec.ts`
(filters/page/size, CRUD, EMAIL_TAKEN/ENTITY_IN_USE propagation, invalidate),
`features/staff/admin/employees-page.spec.ts` (filters, empty, open dialog, refetch/invalidate;
без page-level CRUD),
`features/staff/admin/employee-create-dialog/employee-create-dialog.spec.ts`
(injects store, create mutation, EMAIL_TAKEN/400 inline, `created`+`closed`),
`features/staff/admin/employee-edit-dialog/employee-edit-dialog.spec.ts`
(injects store, update, `spotId:null`, 409 inline, `updated`+`closed`),
`features/staff/admin/reset-password-dialog/reset-password-dialog.spec.ts`
(injects store, match, ≥8/≤72, 204, `saved`+`closed`, 404),
`features/staff/admin/spots.store.spec.ts`,
`features/staff/admin/spots-page.spec.ts` (list/open/refetch; no page CRUD),
`features/staff/admin/spot-dialog/spot-dialog.spec.ts`
(injects store, save, address max, 409 inline),
`features/staff/admin/inventory-types.store.spec.ts`,
`features/staff/admin/types-page.spec.ts` (list/open/refetch; no page CRUD),
`features/staff/admin/inventory-type-dialog/inventory-type-dialog.spec.ts`
(injects store, save, `durabilityDays=null`, 409 inline),
`features/staff/admin/repair-centers.store.spec.ts`,
`features/staff/admin/repair-centers-page.spec.ts` (list/open/refetch; no page CRUD),
`features/staff/admin/repair-center-dialog/repair-center-dialog.spec.ts`
(injects store, save, 409 inline).
Employee read-only repair-centers is covered by M6 damage-form tests, not M11 admin.

**Приёмка:**

- Созданный сотрудник входит с указанным паролем; повторный email → `409`.
- Изменение должности/точки сохраняется; смена email на занятый → `409`; очистка точки
  допустима с предупреждением.
- Удалённый сотрудник исчезает и не входит; подтверждение обязательно.
- После сброса пароля вход только с новым; короткий пароль блокируется.
- Точка/тип/пункт: CRUD работает; удаление занятой сущности → `409`; удаление с подтверждением.
- Кассир на `/app/admin/**` → `/forbidden`; в форме повреждения пункты ремонта доступны
  без CRUD-кнопок.

**Commit:** `feat(m11): add employees, spots, types and repair-centers admin`

---

### M12 — Полировка, деплой, финальная верификация

**Цель:** довести адаптив/a11y/empty/error до UI_GUIDELINES, оформить деплой, прогнать
демо-сценарий на реальном бэкенде и зафиксировать отклонения.

| Параметр | Значение |
|---|---|
| FR | `FR-UI-UISYS-05…08`, `FR-UI-UISYS-11…12` (сквозная проверка), все NFR-UI |
| Зависимости | M1–M11 |
| Вне объёма | новые endpoints/экраны, PDF, U006/U008/U019 |

**Файлы:**

- `step_4/deploy/README.md`, `deploy/server.mjs`, `deploy/frontend/config.json`,
  `deploy/dev/docker-compose.yml`, `deploy/dev/README.md`
- `step_4/frontend/README.md` (финальная версия)
- точечные правки SCSS/шаблонов по результатам проверок (без новых фич)
- `src/app/app.routes.spec.ts` (порядок маршрутов, guards, titles)
- `src/testing/*` (финальные harness/fixtures)
- `step_4/production_artifacts/STATUS.md` — обновляет координатор/engineer по итогам;
  `architect` не редактирует вне `production_artifacts/`

**UI/поведение (сквозное):**

- 360×800, 375×812, 768×1024, 1280×720, 1920×1080: нет горизонтального скролла страницы,
  действия доступны, таблицы читаемы; на mobile фильтры — в раскрывающейся панели,
  действия — в меню строки/карточки; кнопки ≥44×44 на touch.
- Keyboard: вход, поиск, бронь, возврат, создание перевозки проходимы только с клавиатуры;
  focus-ring виден; Escape закрывает модалки; `aria-label` у иконочных кнопок;
  `aria-live` у тостов/ошибок; `scope="col"` в таблицах; `prefers-reduced-motion`.
- Для каждого списка/формы — loading/empty/error; ошибка блока не блокирует страницу.
- Все тексты по-русски; enum не UPPERCASE; эмодзи в UI-хроме нет; даты/деньги/статусы — русские.
- Destructive — только `p-confirmDialog`; `window.confirm/alert/prompt` отсутствуют.
- После мутаций — тост + локальный refetch, без reload.
- Runtime config: смена `apiBaseUrl` в `config.json` + reload меняет API без пересборки.

**Тесты/проверки:**

- `app.routes.spec.ts` (финальная версия): `/app` → `StaffShell`, не `NotFoundPage`;
  `/app/analytics` под `EMPLOYEE` → `ForbiddenPage`/guard-redirect, не `NotFoundPage`;
  `/app/inventory/attention` раньше `/app/inventory/:id`;
  `/app/transfers/new` раньше `/app/transfers/:id`; верхний `**` → `NotFoundPage`;
  публичного wildcard нет.
- Полный `npm run test:coverage`; coverage core/api ≥70 %.
- `npm run build:prod`; initial JS ≤750 kB (warning 700), каждый lazy `.js` ≤250 kB (скрипт падает).
- Performance: DevTools Performance, CPU 4× + Fast 3G; лендинг FCP/LCP ≤2,5 с;
  переход между разделами ≤500 мс; Network — без дублирующих запросов на одно действие;
  каждая операция демо ≤15 с (секундомер).
- Ручной демо-сценарий §12.4 Requirements (14 шагов) на локальном baseline §0.4.
- Проверка CORS/health: `GET /api/health` 200; preflight 4200; login demo.
- Финальная сверка helios — через SSH-туннель 5432 (не занимать локальным Docker).

**Приёмка:**

- Все quality gates §11 зелёные.
- Демо-сценарий пройден; негативные проверки (`409`, `400`, `403`, сеть) корректны.
- `step_4/deploy` содержит рабочую инструкцию; Node static server с SPA fallback; отдельный порт; backend только `/api`; prod `config.json`.
- NOT SUPPORTED U006/U008/U019 подтверждены; PARTIAL-ограничения зафиксированы.
- `STATUS.md` содержит `UI-DEVIATION` (если были) и фактические отклонения.

**Commit:** `chore(m12): polish responsive/a11y, add deploy docs and final verification`

---

## 9. Стратегия тестирования

### 9.1. Владение и порядок

| Артефакт | Владелец |
|---|---|
| `src/**/*.spec.ts`, `src/testing/**` | `test-designer` |
| `package.json`, `angular.json` (build/test target/`tsconfig.spec.json`) — конфигурация M0/M1 | `engineer` |
| `tsconfig.spec.json` и `test`-target — дальнейшие правки после M0 | `test-designer` по согласованию с `engineer` |
| `src/app/**` (кроме `*.spec.ts`) | `engineer` |
| `production_artifacts/PLAYBOOK.md` | `architect` |

M0 создаёт сгенерированный `app.spec.ts` вместе с workspace и **не меняет его**.
С M1 `app.spec.ts` и остальные `*.spec.ts` принадлежат `test-designer`.

Порядок конвейера:

```text
M0 (engineer: generated workspace + config; app.spec.ts untouched)
  → test-designer: создаёт src/testing/* и первые spec-файлы M1
  → engineer: реализует M1 до зелёных тестов
  → для каждого M2…M11:
        test-designer пишет/обновляет spec по контрактам §8
        engineer реализует
        tester прогоняет module acceptance + quality gates
  → M12: полный прогон, ручные проверки, демо
```

M0 — исключение: feature-тесты не пишутся, пока workspace не компилируется. Допускается
только сгенерированный `app.spec.ts`. M2 только рендерит notification badge со значением 0;
`NotificationPollingService.start()` вызывает M9 в `StaffShell`.

### 9.2. Команды

```powershell
cd step_4/frontend
npm ci
npm run test              # ng test --watch=false (Vitest/jsdom)
npm run test:watch        # локальная разработка
npm run test:coverage     # coverage + thresholds
npx ng test --watch=false --filter="ApiClient"
npx ng test --watch=false --list-tests
```

Браузерный режим (опционально, не обязателен для CI):

```powershell
$env:CHROME_BIN = "C:\Program Files\Google\Chrome\Application\chrome.exe"
npx ng test --watch=false --browsers=ChromeHeadless
```

По умолчанию — jsdom, `CHROME_BIN` не нужен; `--no-sandbox` не требуется. Если браузерный
режим включается, использовать `--headless` и Chrome 158.

### 9.3. Покрытие

- `coverageInclude`: `src/app/core/**/*.ts`, `src/app/api/**/*.ts`.
- `coverageExclude`: `**/*.spec.ts`, `**/*.model.ts`, `src/app/core/i18n/**`.
- Порог: lines/statements/functions ≥70 %, branches ≥60 %.
- Критичные сервисы: `ApiClient`, `AuthService`, `SessionService`, `RefreshCoordinator`,
  `AuthInterceptor`, `ErrorInterceptor`, `ErrorMapper`, `NotificationPollingService`,
  `RuntimeConfigService`, guards, `FormatService`, `DownloadService`.
- Компонентные тесты — для ключевых форм/списков/диалогов (M2–M11), не для каждого
  презентационного компонента.

### 9.4. Паттерны

**HttpTestingController:**

```ts
TestBed.configureTestingModule({
  providers: [provideHttpClient(), provideHttpClientTesting(), ...]
});
const http = TestBed.inject(HttpTestingController);
const api = TestBed.inject(InventoryApi);

api.list({ page: 0, size: 20 }).subscribe();
const req = http.expectOne(r => r.method === 'GET' && r.url.endsWith('/inventory'));
req.flush(pageFixture);
http.verify();
```

Ошибки:

```ts
req.flush(problemFixture({ status: 409, code: 'BOOKING_CONFLICT' }), {
  status: 409,
  statusText: 'Conflict',
  headers: { 'Content-Type': 'application/problem+json' }
});
```

Blob:

```ts
req.flush(new Blob(['a,b\n1,2'], { type: 'text/csv' }), {
  status: 200,
  headers: { 'Content-Disposition': "attachment; filename*=UTF-8''report.csv" }
});
```

**PrimeNG harness (`src/testing/prime-harness.ts`):**

```ts
export function queryDialog(): HTMLElement | null;       // document.body .p-dialog
export function queryToastMessages(): string[];          // .p-toast-message-text
export function clickByText(root: HTMLElement, text: string): void;
export function setInputValue(input: HTMLInputElement, value: string): void;
export function selectOption(select: HTMLElement, label: string): void;
```

Overlay-компоненты PrimeNG рендерятся в `document.body`; после каждого теста очищать
`document.body`/вызывать `fixture.destroy()`. Для `p-table` проверять `textContent`
заголовков/ячеек, а не внутренние классы.

**`src/testing/test-providers.ts`:**

```ts
export function provideTestProviders(overrides?: Provider[]): Provider[];
// базово включает:
// provideZonelessChangeDetection(),
// provideRouter([]),
// provideHttpClient(),
// provideHttpClientTesting(),
// providePrimeNG({ theme: { preset: GpPreset }, translation: PRIME_RU }),
// MessageService, ConfirmationService,
// { provide: LOCALE_ID, useValue: 'ru-RU' }
// + overrides в конце (для моков Api/Store)
```

**`src/testing/router-harness.ts`:**

```ts
export function provideRouterHarness(routes?: Routes): Provider;
export function navigate(fixture: ComponentFixture<unknown>, url: string): Promise<boolean>;
export function currentUrl(fixture: ComponentFixture<unknown>): string;
```

**`src/testing/fixtures.ts`:**

```ts
export function userFixture(overrides?: Partial<User>): User;
export function employeeFixture(overrides?: Partial<Employee>): Employee;
export function bookingFixture(overrides?: Partial<Booking>): Booking;
export function rentFixture(overrides?: Partial<Rent>): Rent;
export function inventoryFixture(overrides?: Partial<InventoryItem>): InventoryItem;
export function repairFixture(overrides?: Partial<RepairRequest>): RepairRequest;
export function transferFixture(overrides?: Partial<Transfer>): Transfer;
export function pageFixture<T>(content: T[], overrides?: Partial<Page<T>>): Page<T>;
export function problemFixture(overrides?: Partial<ApiProblem>): ApiProblem;
```

**`src/testing/setup.ts`** (зарегистрирован в `test.options.setupFiles`):

- моки `window.matchMedia`, `ResizeObserver`, `IntersectionObserver`, `window.scrollTo`;
- `HTMLCanvasElement.prototype.getContext` → заглушка 2D (для `p-chart`);
- `URL.createObjectURL`/`URL.revokeObjectURL` → `vi.fn()`;
- `crypto.randomUUID` → детерминированный stub;
- очистка `document.body`/`localStorage` в `afterEach`.

**Детерминизм:**

- `vi.useFakeTimers(); vi.setSystemTime(new Date('2026-12-10T10:00:00'));` в `beforeEach`,
  `vi.useRealTimers()` в `afterEach`.
- Даты в фикстурах — строки без `Z`: `2026-12-10T10:00:00`.
- Не использовать `Date.now()` в ожиданиях; не полагаться на локальную таймзону.
- `crypto.randomUUID`/`URL.createObjectURL` мокаются в `src/testing/setup.ts`.

**Запрещено в тестах:**

- реальный backend/PostgreSQL/сеть;
- `setTimeout`-ожидания вместо `fakeAsync`/`whenStable`;
- проверка приватных полей; только публичные контракты;
- `any` в фикстурах (кроме намеренных malformed-кейсов).

---

## 10. Локальная разработка и деплой

### 10.1. Локальный baseline (уже запущен, не перезапускать)

| Компонент | Команда/значение |
|---|---|
| PostgreSQL | `docker ps` → контейнер `gp-pg-dev`, host **5433** → container 5432 |
| БД | `is_course`, user `postgres`, password `gp_local_pass`, schema `public` |
| Seed | выполнен `step_3/db/00_setup.sql`; counts: client 3, inventory 5, employee 3, booking 2 |
| Backend | PID **22376**, `http://localhost:28190/api`, health 200, version `0.0.1-SNAPSHOT` |
| Backend env | `DB_URL=jdbc:postgresql://localhost:5433/is_course`, `DB_USER=postgres`, `DB_PASSWORD=gp_local_pass`, `DB_SCHEMA=public`, `JWT_SECRET=local-dev-secret-please-change-32chars`, `CORS_ALLOWED_ORIGINS=http://localhost:4200`, `PORT=28190` |
| CORS | preflight с `http://localhost:4200` проверен; `GET /api/inventory` без токена → 401 |
| Frontend config | `public/assets/config.json` → `http://localhost:28190/api` |

Проверка без перезапуска:

```powershell
Invoke-RestMethod http://localhost:28190/api/health
# → status=UP, version=0.0.1-SNAPSHOT

cd step_4/frontend
npm start
# → http://localhost:4200
```

Демо-аккаунты (пароль `Password1!`): `client@demo.ru`, `ivan.i@example.com`,
`anna.s@example.com`, `cashier@demo.ru`, `manager@demo.ru`, `technician@demo.ru`.

### 10.2. Если требуется пересоздать локальную БД (fallback)

`step_4/deploy/dev/docker-compose.yml`:

```yaml
services:
  postgres:
    image: postgres:16
    container_name: gp-pg-dev
    environment:
      POSTGRES_DB: is_course
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: gp_local_pass
    ports:
      - "5433:5432"
    volumes:
      - gp_pgdata:/var/lib/postgresql/data
      - ../../..:/work:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U postgres -d is_course"]
      interval: 5s
      timeout: 5s
      retries: 10

volumes:
  gp_pgdata:
```

Команды (из `step_4/deploy/dev`):

```powershell
docker compose up -d
docker exec -e DB_SCHEMA=public -i gp-pg-dev `
  psql -U postgres -d is_course -v ON_ERROR_STOP=1 `
  -f /work/step_3/db/00_setup.sql
```

`00_setup.sql` использует `\ir ../../step_2/...`, поэтому репозиторий должен быть
смонтирован в `/work` (как в compose). Альтернатива `docker cp` не работает для `\ir`
без копирования `step_2`; использовать mount.

Проверка counts:

```powershell
docker exec -i gp-pg-dev psql -U postgres -d is_course -c `
  "select (select count(*) from client) as clients,
          (select count(*) from inventory) as inventory,
          (select count(*) from employee) as employees,
          (select count(*) from booking) as bookings;"
```

Ожидаемо: `3 | 5 | 3 | 2`.

### 10.3. Backend (если всё же нужен перезапуск)

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5433/is_course"
$env:DB_USER = "postgres"
$env:DB_PASSWORD = "gp_local_pass"
$env:DB_SCHEMA = "public"
$env:JWT_SECRET = "local-dev-secret-please-change-32chars"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:4200"
$env:PORT = "28190"

java -jar step_3/build/libs/is-0.0.1-SNAPSHOT.jar
```

Не менять backend-код. CORS для локального frontend — `http://localhost:4200`;
для prod — добавить `http://<helios-host>:8080` в `CORS_ALLOWED_ORIGINS`.

### 10.4. Production build и Node static server

Прод-статика отдаётся однофайловым Node-сервером без зависимостей.

`step_4/deploy/server.mjs` — контракт:

- Node built-ins only (`http`, `fs/promises`, `path`, `url`); устанавливается через `pkg install node`.
- Запуск: `node server.mjs --port 8080 --root /usr/local/www/gorny-prokat`.
  `--port` default **8080**; `--root` default `./browser` (рядом с `server.mjs`).
- Отдаёт файлы из `root`; для путей без расширения, которых нет на диске, — SPA fallback
  на `index.html`. Для отсутствующих файлов с расширением (`.js`, `.css`, `.svg`, `.json` и т.п.)
  — `404`, без fallback.
- `Cache-Control`:
  - `/index.html` — `no-store`;
  - `/assets/config.json` — `no-store, no-cache, must-revalidate`;
  - `/assets/*` с hash в имени и корневые Angular-бандлы с hash (`main-<hash>.js`,
    `styles-<hash>.css`, `chunk-<hash>.js`) — `public, max-age=31536000, immutable`;
  - остальные статические файлы — разумный `no-cache`/короткий TTL.
- `Content-Type`: `.js` → `text/javascript`, `.css` → `text/css`, `.svg` → `image/svg+xml`,
  `.html` → `text/html; charset=utf-8`, `.json` → `application/json`, `.woff2`/`.ico`/`.png`
  — соответствующие типы.
- Не проксирует API: frontend использует абсолютный `apiBaseUrl` из `assets/config.json`.

`step_4/deploy/frontend/config.json`:

```json
{
  "apiBaseUrl": "http://helios-host:28190/api",
  "notificationPollMs": 45000
}
```

Заменить `helios-host` на фактический host. Backend `CORS_ALLOWED_ORIGINS` должен включать
`http://<helios-host>:8080`. Frontend не использует прокси.

Сборка/копирование:

```powershell
cd step_4/frontend
npm ci
npm run build:prod
# dist/frontend/browser/* → /usr/local/www/gorny-prokat/
scp -r dist/frontend/browser/* user@helios:/usr/local/www/gorny-prokat/

# сам сервер (один файл)
scp step_4/deploy/server.mjs user@helios:/usr/local/www/server.mjs
```

Запуск на helios:

```bash
# FreeBSD
pkg install node
cd /usr/local/www
node server.mjs --port 8080 --root /usr/local/www/gorny-prokat
```

Проверка: `http://<helios-host>:8080/` открывает SPA; `/assets/config.json` отдаётся
с `no-store`; хэшированные бандлы — `immutable`; API-запросы идут на `:28190/api`;
CORS разрешает `http://<helios-host>:8080`; бэкенд отдаёт только `/api`.

### 10.5. helios / SSH-туннель

- Локальный порт **5432** — SSH-туннель к helios; **не использовать** для Docker.
- Локальный Docker — **5433**.
- Финальная сверка БД — через туннель 5432 (только чтение/проверка), без изменения схемы.
- `DB_SCHEMA` на helios задаётся окружением (например, `s467742`), не хардкодится в frontend.

### 10.6. Сводка команд

```powershell
cd step_4/frontend
npm ci
npm run lint
npm run build
npm run build:prod   # build + enforced size gate
npm test
npm run test:coverage
npm run size:report
npm start          # dev server :4200
```

```bash
# helios prod static server (FreeBSD; once)
pkg install node
cd /usr/local/www
node server.mjs --port 8080 --root /usr/local/www/gorny-prokat
```

```powershell
# локальный baseline (не перезапускать без необходимости)
Invoke-RestMethod http://localhost:28190/api/health
docker ps --filter "name=gp-pg-dev"
```

---

## 11. Quality gates

Выполнять из `step_4/frontend`.

| Гейт | Команда | Критерий |
|---|---|---|
| Установка | `npm ci` | lock-файл консистентен, 0 ошибок |
| Lint | `npm run lint` | 0 errors; warnings допустимы только `no-console`/`no-explicit-any` |
| Build | `npm run build` | exit 0; initial ≤750 kB (warning 700); компонентные стили ≤10 kB |
| Lazy size | `npm run build:prod` | exit 0; initial JS ≤750 kB (warning 700); каждый lazy `.js` ≤250 kB |
| Tests | `npm run test:coverage` | все зелёные; core/api ≥70 % |
| Forbidden | см. ниже | 0 совпадений |
| Responsive | ручной checklist | 360×800, 375×812, 768×1024, 1280×720, 1920×1080 |
| A11y | ручной checklist | keyboard, focus, Escape, aria-label, contrast AA |
| Russian | ручной + grep | нет английских подписей/эмодзи; enum — русские |

Forbidden-паттерны (PowerShell):

```powershell
# 1. Запрещённые API
Select-String -Path (Get-ChildItem src -Recurse -File -Include *.ts,*.html) `
  -Pattern 'window\.(confirm|alert|prompt)|\[innerHTML\]|bypassSecurityTrust'

# 2. Hex вне токенов
Select-String -Path (Get-ChildItem src -Recurse -File -Include *.scss) `
  -Pattern '#[0-9a-fA-F]{3,8}' |
  Where-Object { $_.Path -notlike '*_tokens.scss' }

# 3. Полная перезагрузка/ href внутри SPA
Select-String -Path (Get-ChildItem src -Recurse -File -Include *.ts,*.html) `
  -Pattern 'window\.location\.reload|location\.href'

# 4. Отладочные токены/пароли
Select-String -Path (Get-ChildItem src -Recurse -File -Include *.ts) `
  -Pattern 'console\.log\(.*(token|password|refresh)' -CaseSensitive:$false
```

Ожидаемо: пусто. Исключение для hex — только `_tokens.scss`; для `console` — dev-warning
в `RuntimeConfigService`.

Ручные проверки:

- 360/375/768/1280/1920: нет горизонтального скролла страницы; таблицы читаемы;
  фильтры на mobile доступны; кнопки ≥44 px.
- Keyboard-only: вход → поиск → бронь → возврат → создание перевозки; Escape закрывает
  модалки; focus виден; `aria-live` у тостов.
- Все списки: skeleton/empty/error; ошибка одного блока не ломает другие.
- Все destructive: подтверждение; нет `window.confirm`.
- Все даты/деньги/статусы — русские; `null` → «—»; `price=0` у ремонта → «Цена не оценена».
- Смена `config.json` → API без пересборки.
- Performance (NFR-UI-05): Chrome DevTools Performance, CPU 4× slowdown + Fast 3G;
  лендинг FCP/LCP ≤2,5 с; переход между разделами ≤500 мс при доступном API.
- Network (NFR-UI-20): одно действие → один запрос (кроме polling); нет дублирующих
  вызовов в Network; любая операция демо укладывается в 15 с (секундомер на демо).

---

## 12. Риски и митигации

| Риск | Вероятность | Митигация |
|---|---|---|
| PrimeNG 21 theme API отличается от документации | средняя | Импорты проверены: `providePrimeNG` из `primeng/config`, `definePreset` из `@primeng/themes`, `Aura` из `@primeng/themes/aura`; preset покрыт визуальным чек-листом и `gp-preset.spec.ts` (snapshot токенов) |
| Zoneless + PrimeNG overlay/Chart | средняя | Angular 21 default zoneless; PrimeNG 21 signal-based; Chart.js грузится через `chart.js/auto`; если конкретный overlay не обновляется — точечно `ChangeDetectorRef.markForCheck()` в обёртке, без возврата zone.js |
| Vitest/jsdom не поддерживает Canvas | высокая для графиков | В `src/testing/setup.ts` мок `HTMLCanvasElement.prototype.getContext`; тестировать `ChartCard` по таблице-дублю, не по пикселям |
| Initial bundle >750 kB | средняя | Замерено 694,99 kB; PB-D11 accepted (warning 700/error 750). `npm run build:prod` падает только >750 kB; при превышении — вынести тяжёлые модули (Chart/Table) в lazy-чанки |
| Lazy-чанк >250 kB | средняя | Разделять analytics/reports/admin; не импортировать Chart.js в shell; `npm run build:prod` падает |
| Multi-tab refresh race | средняя | Один refresh на вкладку; `localStorage` last-write-wins; при `401` — очистка; cross-tab policy §1.4; не пытаться синхронизировать access между вкладками |
| Локальный Docker на 5432 конфликтует с SSH-туннелем | высокая | Все локальные команды — **5433**; 5432 не занимать; compose фиксирует 5433 |
| Backend/CORS/порты | низкая | Baseline §0.4 уже проверен; CORS 4200; prod добавить 8080; health `:28190/api/health` |
| Nullable DTO ломает шаблон | средняя | Все nullable — `| null`, UI `?? '—'`; `strictTemplates`; тесты на `null` для Booking/Rent/Repair/Inventory/Forecast/Advice |
| Большие таблицы тормозят | средняя | Серверная пагинация 10/20/50, lazy `p-table`, debounce 300 мс, не грузить все данные; attention/forecast — клиентская сортировка только для массивов |
| `@angular/cdk` забыт | низкая | Явно в §3.2; `npm ls @angular/cdk` в quality gate |
| `p-chart`/Chart.js tree-shaking | низкая | `primeng-chart` импортирует `chart.js/auto`; не дублировать регистрацию; ChartCard изолирован |
| Ошибка в blob-ответе скачивается как файл | средняя | `DownloadService` читает `application/problem+json` как текст, не сохраняет; тест с blob-ошибкой |
| Случайный `window.confirm` | низкая | Forbidden-grep + code review; только `ConfirmService` |

---

## 13. Трассировка

### 13.1. FR-UI → модуль → файлы → endpoints → тесты

Все 84 идентификатора (`72` предметных + `12` UISYS). «—» = endpoint не требуется.

| FR | Модуль | Основные файлы | Endpoints | Тесты |
|---|---|---|---|---|
| AUTH-01 | M2 | `features/auth/login-page/*`, `api/auth.api.ts`, `core/auth/auth.service.ts` | `POST /auth/login` | `login-page.spec.ts`, `auth.service.spec.ts` |
| AUTH-02 | M2 | `features/auth/register-page/*`, `api/auth.api.ts` | `POST /auth/client/register` | `register-page.spec.ts` |
| AUTH-03 | M1/M2 | `core/auth/session.service.ts`, `auth.service.ts`, `app.config.ts`, `core/http/*.interceptor.ts` | `POST /auth/refresh`, `GET /auth/me` | `session.service.spec.ts`, `auth.service.spec.ts`, `auth.interceptor.spec.ts`, `error.interceptor.spec.ts`, `interceptors.integration.spec.ts` |
| AUTH-04 | M2 | `core/auth/auth.service.ts`, `features/auth/profile/*` | `POST /auth/logout` | `auth.service.spec.ts`, `profile-page.spec.ts` |
| AUTH-05 | M2 | `features/auth/profile/*` | `GET /auth/me` | `profile-page.spec.ts` |
| AUTH-06 | M1/M2 | `core/auth/*.guard.ts`, `return-url.ts`, `app.routes.ts` | — | `auth.guard.spec.ts`, `role.guard.spec.ts`, `guest.guard.spec.ts`, `return-url.spec.ts` |
| SHELL-01 | M2 | `layout/public-shell/*` | — | `public-shell.spec.ts` |
| SHELL-02 | M2 | `layout/staff-shell/*` | — | `staff-shell.spec.ts` |
| SHELL-03 | M9 | `core/services/notification-polling.service.ts`, `layout/staff-shell/notification-bell/*` | `GET /notifications/unread-count` | `notification-polling.service.spec.ts`, `notification-bell.spec.ts` |
| SHELL-04 | M2 | `app.title-strategy.ts`, `core/services/page-title.service.ts`, `shared/ui/page-header/*` | — | `app.title-strategy.spec.ts`, `page-header.spec.ts` |
| CAT-01 | M3 | `features/public/landing/*`, `features/public/catalog.store.ts` | `GET /stock-summary`, `GET /spots`, `GET /inventory-types` | `landing-page.spec.ts`, `catalog.store.spec.ts` |
| CAT-02 | M3 | `features/public/spots/spot-list-page.*`, `features/public/catalog.store.ts` | `GET /spots`, `GET /stock-summary` | `spot-list-page.spec.ts`, `catalog.store.spec.ts` |
| CAT-03 | M3 | `features/public/spots/spot-detail-page.*`, `features/public/catalog.store.ts` | `GET /spots/{id}`, `GET /stock-summary`, `GET /inventory-types`, `GET /spots/{spotId}/sizes` | `spot-detail-page.spec.ts`, `catalog.store.spec.ts` |
| CAT-04 | M3 | `features/public/types/type-list-page.*`, `features/public/catalog.store.ts` | `GET /inventory-types` | `type-list-page.spec.ts`, `catalog.store.spec.ts` |
| CAT-05 | M3 | `landing-page.*`, `spot-list-page.*`, `catalog.store.ts` | `GET /stock-summary` | `landing-page.spec.ts`, `spot-list-page.spec.ts`, `catalog.store.spec.ts` |
| SRCH-01 | M3 | `features/public/search/search-form/*`, `features/public/search/search.store.ts` | `GET /spots`, `GET /inventory-types`, `GET /spots/{spotId}/sizes` | `search-form.spec.ts`, `search.store.spec.ts` |
| SRCH-02 | M3 | `features/public/search/search-results/*`, `features/public/search/search.store.ts` | `GET /spots/{spotId}/availability` | `search-results.spec.ts`, `search.store.spec.ts` |
| SRCH-03 | M3 | `features/public/search/search-form/*`, `features/public/search/search.store.ts` | `GET /spots/{spotId}/sizes` | `search-form.spec.ts`, `search.store.spec.ts` |
| BKG-01 | M3 | `shared/ui/booking-dialog/*`, `features/public/search/search-results/*`, `features/public/search/search-page.*` | `POST /bookings`, `GET /bookings/{id}` | `shared/ui/booking-dialog/booking-dialog.spec.ts`, `features/public/search/search-results/search-results.spec.ts`, `features/public/search/search-page.spec.ts` |
| BKG-02 | M4 | `features/client/bookings/my-bookings-page.*`, `features/client/bookings/bookings.store.ts` | `GET /bookings/my` | `bookings.store.spec.ts`, `my-bookings-page.spec.ts` |
| BKG-03 | M4 | `features/client/bookings/my-booking-detail-page.*` | `GET /bookings/{id}` | `my-booking-detail-page.spec.ts` (direct `BookingApi.get`) |
| BKG-04 | M4 | `features/client/bookings/bookings.store.ts`, `my-booking-detail-page.*` | `DELETE /bookings/{id}` | `bookings.store.spec.ts` (cancel/page-back), `my-booking-detail-page.spec.ts` |
| CRNT-01 | M4 | `features/client/rents/my-rents-page.*`, `features/client/rents/rents.store.ts` | `GET /rents/my` | `rents.store.spec.ts`, `my-rents-page.spec.ts` |
| CRNT-02 | M4 | `features/client/rents/my-rent-detail-page.*` | `GET /rents/{id}` | `my-rent-detail-page.spec.ts` (direct `RentApi.get`) |
| EBKG-01 | M5 | `features/staff/bookings/staff-bookings-page.*`, `features/staff/bookings/staff-bookings.store.ts` | `GET /bookings`, `GET /spots` | `staff-bookings.store.spec.ts`, `staff-bookings-page.spec.ts` |
| EBKG-02 | M5 | `features/staff/bookings/staff-booking-detail-page.*` | `GET /bookings/{id}` | `staff-booking-detail-page.spec.ts` (direct `BookingApi.get`) |
| EBKG-03 | M5 | `features/staff/bookings/issue-rent-dialog/*`, `features/staff/bookings/staff-bookings.store.ts` | `POST /rents`, `GET /rents/{id}` | `issue-rent-dialog.spec.ts`, `staff-bookings.store.spec.ts` |
| EBKG-04 | M5 | `features/staff/bookings/staff-bookings.store.ts`, `staff-booking-detail-page.*` | `DELETE /bookings/{id}` | `staff-bookings.store.spec.ts` (cancel), `staff-booking-detail-page.spec.ts` |
| ERNT-01 | M5 | `features/staff/rents/staff-rents-page.*`, `features/staff/rents/staff-rents.store.ts` | `GET /rents`, `GET /spots` | `staff-rents.store.spec.ts`, `staff-rents-page.spec.ts` |
| ERNT-02 | M5 | `features/staff/rents/staff-rent-detail-page.*` | `GET /rents/{id}` | `staff-rent-detail-page.spec.ts` (direct `RentApi.get`) |
| ERNT-03 | M5 | `features/staff/rents/return-dialog/*`, `features/staff/rents/staff-rents.store.ts` | `POST /rents/{id}/return` | `return-dialog.spec.ts`, `staff-rents.store.spec.ts` |
| ERNT-04 | M5 | `features/staff/rents/*` (отсутствие U019-кнопок), `README.md` | — | `staff-rent-detail-page.spec.ts` (assert absence) |
| INV-01 | M6 | `features/staff/inventory/inventory-list-page.*`, `inventory.store.ts` | `GET /inventory` | `inventory.store.spec.ts`, `inventory-list-page.spec.ts` |
| INV-02 | M6 | `features/staff/inventory/inventory-detail-page.*`, `inventory-detail.store.ts` | `GET /inventory/{id}`, `GET /inventory/{id}/history` | `inventory-detail.store.spec.ts`, `inventory-detail-page.spec.ts` |
| INV-03 | M6 | `features/staff/inventory/inventory-detail-page.*`, `inventory-detail.store.ts` | `GET /inventory/{id}/history` | `inventory-detail.store.spec.ts`, `inventory-detail-page.spec.ts` |
| INV-04 | M6 | `features/staff/inventory/damage-dialog/*`, `inventory-detail.store.ts` | `POST /inventory/{id}/damage`, `GET /repair-centers` | `damage-dialog.spec.ts`, `inventory-detail.store.spec.ts` |
| INV-05 | M6 | `features/staff/inventory/inventory-attention-page.*`, `attention.store.ts` | `GET /inventory/attention` | `attention.store.spec.ts`, `inventory-attention-page.spec.ts` |
| INV-06 | M6 | `features/staff/inventory/inventory-detail-page.*`, `recommendation-card/*` | `GET /inventory/{id}/repair-recommendation` | `recommendation-card.spec.ts`, `inventory-detail-page.spec.ts` |
| INV-07 | M6 | `features/staff/inventory/pricing-dialog/*` | `PUT /inventory/{id}/pricing`, `GET /spots` | `pricing-dialog.spec.ts` |
| INV-08 | M7 | `features/staff/inventory/write-off-dialog/*` | `POST /inventory/{id}/write-off` | `write-off-dialog.spec.ts` (`writtenOff`+`closed`, 409) |
| INV-09 | M7 | `features/staff/inventory/purchase-dialog/*` | `POST /inventory/purchases`, `GET /inventory-types`, `GET /spots` | `purchase-dialog.spec.ts` (`purchased`+`closed`, 400 paths) |
| REP-01 | M7 | `features/staff/repairs/repairs-list-page.*`, `repairs.store.ts` | `GET /repair-requests` | `repairs.store.spec.ts`, `repairs-list-page.spec.ts` |
| REP-02 | M7 | `features/staff/repairs/repair-detail-page.*`, `repair-detail.store.ts`, `repair-update-form/*` | `GET /repair-requests/{id}`, `PATCH /repair-requests/{id}`, `GET /repair-centers` | `repair-detail.store.spec.ts`, `repair-update-form.spec.ts`, `repair-detail-page.spec.ts` |
| REP-03 | M7 | `features/staff/repairs/repair-detail-page.*`, `repair-detail.store.ts`, `complete-repair-dialog/*` | `POST /repair-requests/{id}/complete` | `repair-detail.store.spec.ts`, `complete-repair-dialog.spec.ts`, `repair-detail-page.spec.ts` |
| REP-04 | M7 | `features/staff/repairs/repair-detail-page.*`, `repair-detail.store.ts`, `repair-update-form/*` | `PATCH /repair-requests/{id}` | `repair-update-form.spec.ts`, `repair-detail.store.spec.ts` |
| TRF-01 | M8 | `features/staff/transfers/transfers-list-page.*`, `transfers.store.ts` | `GET /transfers` | `transfers.store.spec.ts`, `transfers-list-page.spec.ts` |
| TRF-02 | M8 | `features/staff/transfers/transfer-detail-page.*`, `transfer-detail.store.ts` | `GET /transfers/{id}` | `transfer-detail.store.spec.ts`, `transfer-detail-page.spec.ts` |
| TRF-03 | M8 | `features/staff/transfers/transfer-create-page.*`, `transfer-create-form/*` | `POST /transfers`, `GET /spots`, `GET /inventory` | `transfer-create-form.spec.ts`, `transfer-create-page.spec.ts` |
| TRF-04 | M8 | `features/staff/transfers/add-transfer-items-dialog/*` | `POST /transfers/{id}/inventory`, `GET /inventory` | `add-transfer-items-dialog.spec.ts` (`added`+`closed`) |
| TRF-05 | M8 | `features/staff/transfers/transfer-detail-page.*`, `transfer-detail.store.ts` | `DELETE /transfers/{id}/inventory/{inventoryId}` | `transfer-detail.store.spec.ts`, `transfer-detail-page.spec.ts` |
| TRF-06 | M8 | `features/staff/transfers/transfer-detail-page.*`, `transfer-detail.store.ts` | `POST /transfers/{id}/ship` | `transfer-detail.store.spec.ts`, `transfer-detail-page.spec.ts` |
| TRF-07 | M8 | `features/staff/transfers/transfer-detail-page.*`, `transfer-detail.store.ts` | `POST /transfers/{id}/deliver` | `transfer-detail.store.spec.ts`, `transfer-detail-page.spec.ts` |
| TRF-08 | M8 | `features/staff/transfers/transfer-detail-page.*`, `transfer-detail.store.ts` | `POST /transfers/{id}/cancel` | `transfer-detail.store.spec.ts`, `transfer-detail-page.spec.ts` |
| TRF-09 | M8 | `transfer-detail-page.*` (нет полей недостачи), `README.md` | — | `transfer-detail-page.spec.ts` (assert absence) |
| NTF-01 | M9 | `features/staff/notifications/notifications-page.*`, `notifications.store.ts` | `GET /notifications` | `notifications.store.spec.ts`, `notifications-page.spec.ts` |
| NTF-02 | M9 | `notifications-page.*`, `notifications.store.ts` | `POST /notifications/{id}/read`, `POST /notifications/read-all` | `notifications.store.spec.ts`, `notifications-page.spec.ts` |
| NTF-03 | M9 | `features/staff/notifications/notification-create-dialog/*` | `POST /notifications`, `GET /employees` | `notification-create-dialog.spec.ts` |
| ANL-01 | M10 | `features/staff/analytics/analytics-dashboard-page.*`, `analytics.store.ts` | `GET /analytics/dashboard` | `analytics.store.spec.ts`, `analytics-dashboard-page.spec.ts` |
| ANL-02 | M10 | `analytics-dashboard-page.*`, `analytics.store.ts` | `GET /analytics/financial` | `analytics.store.spec.ts`, `analytics-dashboard-page.spec.ts` (chart + duplicate table) |
| ANL-03 | M10 | `analytics-dashboard-page.*`, `analytics.store.ts` | `GET /analytics/inventory` | `analytics.store.spec.ts`, `analytics-dashboard-page.spec.ts` |
| ANL-04 | M10 | `features/staff/analytics/reports-page.*`, `reports.store.ts` | `GET /analytics/reports` | `reports.store.spec.ts`, `reports-page.spec.ts` (dynamic chart/fallback) |
| ANL-05 | M10 | `reports-page.*`, `reports.store.ts`, `core/http/download.service.ts` | `GET /analytics/reports/export` | `reports.store.spec.ts`, `reports-page.spec.ts`, `download.service.spec.ts` |
| ANL-06 | M10 | `features/staff/analytics/forecast-page.*`, `forecast.store.ts` | `GET /analytics/forecast`, `POST /analytics/forecast/refresh` | `forecast.store.spec.ts`, `forecast-page.spec.ts` |
| ANL-07 | M10 | `features/staff/analytics/transfer-advice-page.*`, `transfer-advice.store.ts` | `GET /analytics/transfer-advice` | `transfer-advice.store.spec.ts`, `transfer-advice-page.spec.ts` |
| ADM-01 | M11 | `features/staff/admin/employees-page.*`, `employees.store.ts` | `GET /employees` | `employees.store.spec.ts`, `employees-page.spec.ts` (list/open/refetch) |
| ADM-02 | M11 | `features/staff/admin/employee-create-dialog/*` | `POST /employees`, `GET /spots` | `employee-create-dialog.spec.ts` (mutation + errors) |
| ADM-03 | M11 | `features/staff/admin/employee-edit-dialog/*` | `PATCH /employees/{id}` | `employee-edit-dialog.spec.ts` (mutation + errors) |
| ADM-04 | M11 | `features/staff/admin/employees-page.*`, `employees.store.ts` | `DELETE /employees/{id}` | `employees.store.spec.ts`, `employees-page.spec.ts` (delete/refetch) |
| ADM-05 | M11 | `features/staff/admin/reset-password-dialog/*` | `POST /employees/{id}/reset-password` | `reset-password-dialog.spec.ts` (mutation + 404) |
| ADM-06 | M11 | `features/staff/admin/spots-page.*`, `spot-dialog/*`, `spots.store.ts` | `GET/POST /spots`, `PATCH/DELETE /spots/{id}` | `spots.store.spec.ts`, `spot-dialog.spec.ts` (mutation + 409), `spots-page.spec.ts` (list/open/refetch) |
| ADM-07 | M11 | `features/staff/admin/types-page.*`, `inventory-type-dialog/*`, `inventory-types.store.ts` | `GET/POST /inventory-types`, `PATCH/DELETE /inventory-types/{id}` | `inventory-types.store.spec.ts`, `inventory-type-dialog.spec.ts` (mutation + 409), `types-page.spec.ts` |
| ADM-08 | M11 | `features/staff/admin/repair-centers-page.*`, `repair-center-dialog/*`, `repair-centers.store.ts` | `GET/POST /repair-centers`, `PATCH/DELETE /repair-centers/{id}` | `repair-centers.store.spec.ts`, `repair-center-dialog.spec.ts` (mutation + 409), `repair-centers-page.spec.ts` |
| UISYS-01 | M1 | `shared/theme/gp-preset.ts`, `app.config.ts` | — | `gp-preset.spec.ts` (token snapshot) |
| UISYS-02 | M1 | `styles/_tokens.scss`, компонентные SCSS | — | forbidden-hex gate |
| UISYS-03 | M1 | `shared/ui/*`, `styles/*` | — | visual checklist, forbidden-grep |
| UISYS-04 | M1 | `core/i18n/ru.ts`, `enum-labels.ts`, `prime-ru.ts` | — | `enum-label.pipe.spec.ts`, manual RU check |
| UISYS-05 | M12 | `shared/ui/data-table/*`, все списки | — | responsive checklist, `data-table.spec.ts` |
| UISYS-06 | M12 | формы M2–M11, `styles/_prime-overrides.scss` | — | form checklist, component specs |
| UISYS-07 | M12 | `core/services/confirm.service.ts`, диалоги | — | `confirm.service.spec.ts`, forbidden-grep |
| UISYS-08 | M12 | `core/services/toast.service.ts`, `shared/ui/error-panel/*` | — | `toast.service.spec.ts`, `error-panel.spec.ts` |
| UISYS-09 | M1 | `shared/ui/status-badge/*`, `enum-labels.ts` | — | `status-badge.spec.ts` |
| UISYS-10 | M1/M10 | `shared/ui/chart-card/*` | analytics endpoints | `chart-card.spec.ts`, analytics specs |
| UISYS-11 | M12 | layouts, все страницы | — | manual 360/375/768/1280/1920 |
| UISYS-12 | M12 | layouts, shared, все страницы | — | manual keyboard/a11y checklist |

### 13.2. NFR-UI → модуль/гейт

| NFR | Где обеспечено |
|---|---|
| NFR-UI-01 | M0/M1: pinned stack, standalone/signals, без NgRx |
| NFR-UI-02 | M2: один SPA, PublicShell/StaffShell |
| NFR-UI-03 | M2/M12: Router-only, forbidden-grep |
| NFR-UI-04 | M0 бюджеты, M12 `build:prod` (enforced size gate): initial ≤750 kB (warning 700), lazy ≤250 kB; deviation PB-D11 approved |
| NFR-UI-05 | M3/M6/M10: debounce 300 мс, lazy, серверная пагинация |
| NFR-UI-06 | M12: Chrome/Firefox/Safari/Яндекс, без IE-полифилов |
| NFR-UI-07 | M12: 5 разрешений, запрет горизонтального скролла |
| NFR-UI-08 | M12: WCAG AA, keyboard, focus, aria |
| NFR-UI-09 | M1/M2: access в памяти, refresh localStorage, без innerHTML, guards |
| NFR-UI-10 | M1: `ApiProblem`, problem+json, non-JSON fallback |
| NFR-UI-11 | M1: `RU`-словарь + `enum-labels.ts`; статические строки только из них; `LOCALE_ID=ru-RU`; grep-гейт |
| NFR-UI-12 | M1: `DateUtil`, без UTC-конвертации |
| NFR-UI-13 | M9: polling 45 с, hidden pause, visibility refresh |
| NFR-UI-14 | M1: `RuntimeConfigService`, `provideAppInitializer` |
| NFR-UI-15 | M12: Node static server с SPA fallback, отдельный порт, CORS |
| NFR-UI-16 | M12: Vitest, HttpTestingController, coverage ≥70 % |
| NFR-UI-17 | M1/M12: dev-only console, prod без токенов/стектрейсов |
| NFR-UI-18 | все модули: nullable → «—», независимые блоки |
| NFR-UI-19 | M1: ISO-8601, конвертация в HTTP-слое |
| NFR-UI-20 | M12: без двойных запросов, ≤15 с на операцию |

### 13.3. Покрытие use cases (25)

| UC | Название | Статус | Модуль | Экраны |
|---|---|---|---|---|
| U000 | Прогноз спроса | PARTIAL | M10 | `/app/analytics/forecast` |
| U001 | Уведомление о перевозке | PARTIAL | M10 | `/app/analytics/transfers` |
| U002 | Утверждение транспортировки | FULL | M8 | `/app/transfers/new`, `/app/analytics/transfers` |
| U003 | Отправка инвентаря | FULL | M8 | `/app/transfers/:id` |
| U004 | Приём инвентаря | PARTIAL | M8 | `/app/transfers/:id` |
| U005 | Сотрудник: черновик/приглашение | PARTIAL | M11 | `/app/admin/employees` |
| U006 | Профиль сотрудника | NOT SUPPORTED | — | — |
| U007 | Проверка/подтверждение заявки | PARTIAL | M11 | `/app/admin/employees` |
| U008 | Исправление заявки | NOT SUPPORTED | — | — |
| U009 | Фиксация повреждения | FULL | M6 | `/app/inventory/:id` |
| U010 | Периодический анализ | PARTIAL | M6 | `/app/inventory/attention` |
| U011 | Анализ и рекомендация | FULL | M6 | `/app/inventory/:id` |
| U012 | Принятие решения | PARTIAL | M6/M7 | `/app/repairs/:id`, `/app/inventory/:id` |
| U013 | Ремонт | PARTIAL | M7 | `/app/repairs*` |
| U014 | Списание и закупка | PARTIAL | M7 | `/app/inventory*` |
| U015 | Поиск и выбор инвентаря | FULL | M3 | `/search` |
| U016 | Создание брони | FULL | M3/M4 | `/search` (диалог), `/my/bookings/:id` |
| U017 | Выдача инвентаря | FULL | M5 | `/app/bookings/:id` |
| U018 | Возврат и предупреждение | PARTIAL | M5 | `/app/rents/:id` |
| U019 | Возврат с поломкой перед бронью | NOT SUPPORTED | — | — |
| U020 | Параметры отчёта | FULL | M10 | `/app/analytics/reports` |
| U021 | Формирование/просмотр отчёта | PARTIAL | M10 | `/app/analytics`, `/app/analytics/reports` |
| U022 | Экспорт/сохранение | PARTIAL | M10 | `/app/analytics/reports` |
| U023 | Сбор данных прогноза | PARTIAL | M10 | `/app/analytics/forecast` |
| U024 | Построение прогноза | PARTIAL | M10 | `/app/analytics/forecast` |

Итог: **FULL 8** (U002, U003, U009, U011, U015, U016, U017, U020),
**PARTIAL 14** (U000, U001, U004, U005, U007, U010, U012, U013, U014, U018, U021, U022, U023, U024),
**NOT SUPPORTED 3** (U006, U008, U019). Соответствует Requirements §4.

### 13.4. Gaps/assumptions (не изобретать)

| ID | Gap | Как учтено |
|---|---|---|
| G-01 | `ENTITY_IN_USE` встречается в DEMO, но нет в перечне кодов openapi | обрабатывается как 409 + `detail` (A-7) |
| G-02 | `GET /employees`, `/notifications`, `/repair-requests` не фиксируют whitelist `sort` | UI не отправляет `sort` (A-6) |
| G-03 | `Booking.spotId`, `Rent.employeeId`, `InventoryItem.spotId/price` nullable | «—», действия скрываются (A-9) |
| G-04 | `POST /bookings` не принимает `spotId` | точка берётся из предмета; выбор точки не показывается (A-10) |
| G-05 | `Dashboard`, `FinancialReport`, `InventoryReport` без required-полей; `ReportResponse.totals` опционален | UI использует `?? 0`/`?? []`/`?? '—'`; не падает |
| G-06 | `HistoryEntry.type` — свободная строка | маппинг `PURCHASE/RENT/REPAIR/WRITE_OFF`, иное — как есть |
| G-07 | `RepairRequest.price=0` | «Цена не оценена» (A-15) |
| G-08 | U019/U006/U008 не поддержаны API | экраны/кнопки отсутствуют; пометки в README |
| G-09 | У `GET /analytics/reports/export` нет `typeId` | экспорт не сохраняет `typeId`; UI явно не передаёт и не обещает |
| G-10 | `Employee.name/email/position` required, но nullable | UI показывает «—»; формы создания/правки требуют значения |

### 13.5. AC-покрытие по областям (Requirements §12.1)

| Область AC | Модуль(и) | Ключевые проверки |
|---|---|---|
| AC-UI-AUTH-01…06 | M2 | login/register/refresh/logout/profile/guards; `auth.service.spec.ts`, `*-page.spec.ts` |
| AC-UI-SHELL-01…04 | M2/M9 | ролевое меню, drawer, badge/polling, крошки/заголовок |
| AC-UI-CAT-01…05 | M3 | лендинг/точки/типы/остатки без входа; независимые ошибки блоков |
| AC-UI-SRCH-01…03 | M3 | 4 параметра, URL, validation, sizes reset, empty/error |
| AC-UI-BKG-01 | M3 | create/conflict/guest redirect, shared dialog |
| AC-UI-BKG-02…04 | M4 | list/cancel/403, только свои данные |
| AC-UI-CRNT-01…02 | M4 | список/детали, OVERDUE, нет клиентских действий возврата |
| AC-UI-EBKG-01…04 | M5 | фильтры, карточка, выдача из брони, отмена |
| AC-UI-ERNT-01…04 | M5 | возврат/повреждение/409, отсутствие U019 |
| AC-UI-INV-01…09 | M6/M7 | фильтры/сортировка, история, повреждение, attention, рекомендация, тариф, списание, закупка |
| AC-UI-REP-01…04 | M7 | список/решение/завершение/отмена, нет `COMPLETED` в PATCH |
| AC-UI-TRF-01…09 | M8 | создание/упаковка/изъятие/отправка/приём/отмена, нет недостачи |
| AC-UI-NTF-01…03 | M9 | список/прочтение/создание, счётчик |
| AC-UI-ANL-01…07 | M10 | KPI, финансовый/инвентарный, универсальный отчёт, CSV/XLSX, прогноз, рекомендации |
| AC-UI-ADM-01…08 | M11 | сотрудники/точки/типы/пункты, 409 при связях |
| UI-система (`FR-UI-UISYS-01…12`) | M1/M12 | preset/токены/запреты/таблицы/формы/диалоги/тосты/бейджи/графики/адаптив/a11y |

AC-UC-000…024 покрыты §13.3; сквозные AC-X-01…12 — quality gates §11 и M12.

---

## 14. Definition of Done

1. Все FR-UI (84 идентификатора) реализованы; все AC из Requirements §12.1–12.3 пройдены.
2. `npm ci`, `npm run lint`, `npm run build`, `npm test` — зелёные; initial ≤750 kB
   (warning 700); lazy-чанки ≤250 kB (`npm run build:prod`, enforced, PB-D11 accepted).
3. Unit/компонентные тесты зелёные; критичные сервисы покрыты ≥70 % (lines/statements/functions);
   branches ≥60 %.
4. Ручная проверка на 360×800, 375×812, 768×1024, 1280×720, 1920×1080; Chrome, Firefox,
   Safari, Яндекс — без блокирующих дефектов; клавиатурные сценарии проходимы.
5. Демо-сценарий §12.4 Requirements (14 шагов) пройден против **реального** локального
   backend на `:28190` и PostgreSQL 16 на `:5433`; финальная сверка helios — через
   SSH-туннель `:5432`.
6. Документация: `step_4/frontend/README.md` (Node 22.23.5, `npm ci`, `npm start`,
   `config.json`), `step_4/deploy/README.md`, `server.mjs` (Node static server с SPA fallback,
   отдельный порт; backend только `/api`), prod `config.json`,
   список NOT SUPPORTED (U006, U008, U019) и PARTIAL-ограничений.
7. Пользователь подтвердил демо и принял NOT SUPPORTED/PARTIAL; `STATUS.md` содержит
   фактические `UI-DEVIATION` (если были) и отклонения PB-D01…PB-D09, PB-D11 (accepted UI-DEVIATION).
8. Нет изменений backend-кода; frontend ходит только в `/api`; CORS настроен на backend;
   runtime `config.json` меняет API без пересборки.

---

**Конец PLAYBOOK.**



