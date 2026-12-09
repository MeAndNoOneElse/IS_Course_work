#!/bin/sh
# Старт фронт-статики и бэкенда на helios. Полный detach через daemon(8):
# процессы переживают закрытие ssh-сессии. Перезапуск: sh start-services.sh
set -e
BASE="$HOME/IS_Course_work"
JAVA=/usr/local/openjdk21/bin/java
JAR="$BASE/step_3/backend/is-0.0.1-SNAPSHOT.jar"
DIST="$BASE/step_4/frontend/frontend/browser"
STATIC_DIR="$BASE/step_4/deploy/static"

[ -f "$JAR" ] || { echo "[gp] нет jar: $JAR"; exit 1; }
[ -f "$DIST/index.html" ] || { echo "[gp] нет $DIST/index.html"; exit 1; }
DBPW=$(awk -F: '{print $5; exit}' "$HOME/.pgpass")
[ -n "$DBPW" ] || { echo "[gp] нет пароля в ~/.pgpass"; exit 1; }

pkill -f 'StaticServer 17421' 2>/dev/null || true
pkill -f 'is-0.0.1-SNAPSHOT.jar' 2>/dev/null || true
sleep 2

# --- фронт (порт 17421) ---
cd "$STATIC_DIR"
[ -f StaticServer.class ] || "$JAVA" -Xmx256m StaticServer.java
daemon -f -o "$BASE/front.log" "$JAVA" -Xmx256m -cp . StaticServer 17421 "$DIST"

# --- бэкенд (порт 28190) ---
cd "$BASE"
umask 077
cat > backend.env <<EOF
DB_URL=jdbc:postgresql://127.0.0.1:5432/studs?currentSchema=s467742
DB_USER=s467742
DB_PASSWORD=$DBPW
DB_SCHEMA=s467742
JWT_SECRET=helios-shared-secret-change-me-32chars
CORS_ALLOWED_ORIGINS=http://localhost:8080,http://127.0.0.1:8080,http://localhost:17421,http://127.0.0.1:17421,http://helios.cs.ifmo.ru:17421,http://77.234.196.4:17421
PORT=28190
EOF
daemon -f -o "$BASE/backend.log" /bin/sh -c "set -a; . $BASE/backend.env; cd $BASE; exec $JAVA -Xmx512m -jar $JAR"

sleep 3
OK=0
for _ in 1 2 3 4 5 6 7 8 9 10; do
  code=$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:28190/api/health 2>/dev/null || echo 000)
  [ "$code" = "200" ] && OK=1 && break
  sleep 3
done
front_port=17421
front_code=$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:$front_port/" 2>/dev/null || echo 000)
echo "[gp] health=$code front_port=$front_port front_code=$front_code"
[ "$OK" = 1 ] || { echo '[gp] бэкенд не поднялся:'; tail -5 "$BASE/backend.log"; }
[ "$front_code" = "200" ] || { echo '[gp] фронт не поднялся:'; tail -5 "$BASE/front.log"; }
