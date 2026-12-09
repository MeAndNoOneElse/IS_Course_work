# Деплой «Горного проката» на helios (FreeBSD)

## Проверенное окружение helios

- FreeBSD 14.5, пользователь `s467742@helios.cs.ifmo.ru:2222` (доступ по SSH-ключу,
  который установлен из `~/.ssh/id_ed25519.pub`).
- Java: `/usr/local/openjdk21` (есть и openjdk17; jar собран с `release=17`,
  работает на обоих). Запуск любых java-команд требует явного `-Xmx` —
  системный дефолт кучи 30 ГБ не выделяется.
- PostgreSQL 18 (`localhost:5432`), БД `studs`, схема `s467742` (права CREATE
  внутри схемы есть). Пароль БД хранится в `~/.pgpass` (`*:*:*:s467742:...`),
  скрипт запуска берёт его оттуда — нигде не хардкодится.
- Node на helios нет — статика раздаётся маленьким Java-сервером.
- Внешний доступ к портам закрыт файрволом университета: единственный канал —
  SSH-туннель (как у БД на 5432).

## Что где

| Путь на helios | Что |
|---|---|
| `~/IS_Course_work/step_3/backend/is-0.0.1-SNAPSHOT.jar` | бэкенд (REST на порту 28190) |
| `~/IS_Course_work/step_4/frontend/frontend/browser` | собранный SPA |
| `~/IS_Course_work/step_4/deploy/static/StaticServer.*` | статик-сервер фронта (порт 17421) |
| `~/backend.env` (chmod 600) | переменные окружения бэкенда (пароль БД внутри) |
| `~/IS_Course_work/backend.log`, `front.log` | логи |

## Запуск / перезапуск (одна команда после загрузки jar и dist)

```bash
# локально: пересборка и загрузка актуальных артефактов
tar -czf gp-deploy.tgz step_3/build/libs/is-0.0.1-SNAPSHOT.jar \
    step_3/db/*.sql step_4/frontend/dist/frontend step_4/deploy/static/StaticServer.java
scp -P 2222 gp-deploy.tgz s467742@helios.cs.ifmo.ru:

# на helios
tar -xzf gp-deploy.tgz
cp step_3/build/libs/is-0.0.1-SNAPSHOT.jar IS_Course_work/step_3/backend/
cp -R step_4/frontend/dist/frontend IS_Course_work/step_4/frontend/frontend
sh start-services.sh     # поднимает оба процесса через daemon(8), переживает отключение ssh
```

БД один раз инициализируется (`psql` от пользователя helios, пароль не спрашивается):

```bash
export PGOPTIONS='--search_path=s467742'
psql -h 127.0.0.1 -U s467742 -d studs -v ON_ERROR_STOP=1 -f IS_Course_work/step_3/db/01_migration.sql
psql -h 127.0.0.1 -U s467742 -d studs -v ON_ERROR_STOP=1 -f IS_Course_work/step_3/db/02_seed.sql
psql -h 127.0.0.1 -U s467742 -d studs -v ON_ERROR_STOP=1 -f IS_Course_work/step_3/db/03_transfer_advice_demo.sql
```

## Просмотр приложения со своей машины

```powershell
ssh -p 2222 -N -L 17421:127.0.0.1:17421 -L 28190:127.0.0.1:28190 s467742@helios.cs.ifmo.ru
```

Затем открыть `http://localhost:17421` (API ходит на `http://localhost:28190`,
это значение лежит в дефолтном продовом конфиге фронта). Логины демо:
`manager@demo.ru` / `client@demo.ru`, пароль у всех `Password1!`.

## Известные ограничения

- Порты 1024–10000 на helios запрещены (`SocketException: Операция не разрешена`);
  фронт подобран на 17421, API на 28190.
- Тосты PrimeNG в правом верхнем углу перехватывали клики (fixes #7) — на helios
  они переведены в нижний правый угол тем же сборочным CSS-набором.
- Порт CORS: список в `backend.env` должен содержать origin, с которого реально
  открывается приложение (сейчас там и туннельные localhost-варианты, и helios).
- Пароль БД в `backend.env` (права 600) берётся из `~/.pgpass`; сам `~/.pgpass`
  менять не нужно.
