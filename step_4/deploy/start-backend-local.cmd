@echo off
rem Локальный запуск бэкенда «Горный прокат» (PLAYBOOK §10.3)
set "DB_URL=jdbc:postgresql://localhost:5433/is_course"
set "DB_USER=postgres"
set "DB_PASSWORD=gp_local_pass"
set "DB_SCHEMA=public"
set "JWT_SECRET=local-dev-secret-please-change-32chars"
set "CORS_ALLOWED_ORIGINS=http://localhost:4200"
set "PORT=28190"
java -jar D:\Projects\Study\IS\IS_Course_work\step_3\build\libs\is-0.0.1-SNAPSHOT.jar
