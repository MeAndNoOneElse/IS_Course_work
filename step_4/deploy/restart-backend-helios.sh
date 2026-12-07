#!/bin/sh
# Обновляет CORS (добавляет localhost-варианты для SSH-туннеля) и перезапускает бэкенд.
set -e
BASE="$HOME/IS_Course_work"
JAVA=/usr/local/openjdk21/bin/java
JAR="$BASE/step_3/backend/is-0.0.1-SNAPSHOT.jar"
DBPW=$(awk -F: '{print $5; exit}' "$HOME/.pgpass")

pkill -f 'is-0.0.1-SNAPSHOT.jar' 2>/dev/null || true
sleep 2
cd "$BASE"
umask 077
cat > backend.env <<EOF
DB_URL=jdbc:postgresql://127.0.0.1:5432/studs?currentSchema=s467742
DB_USER=s467742
DB_PASSWORD=$DBPW
DB_SCHEMA=s467742
JWT_SECRET=helios-shared-secret-change-me-32chars
CORS_ALLOWED_ORIGINS=http://localhost:8080,http://127.0.0.1:8080,http://helios.cs.ifmo.ru:17421,http://77.234.196.4:17421
PORT=28190
EOF
CMD="set -a; . '$BASE/backend.env'; cd '$BASE'; exec '$JAVA' -Xmx512m -jar '$JAR'"
nohup /bin/sh -c "$CMD" >> "$BASE/backend.log" 2>&1 &

sleep 3
OK=0
for _ in 1 2 3 4 5 6 7 8; do
  code=$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:28190/api/health 2>/dev/null || echo 000)
  [ "$code" = "200" ] && OK=1 && break
  sleep 3
done
echo "[gp] health=$code"
