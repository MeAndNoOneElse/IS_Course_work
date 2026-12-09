-- ============================================================================
-- Демо-данные для рекомендаций перевозки (TransferAdvice).
--
-- Ответ на вопрос пользователя: «при каком условии советуется перевозка».
-- Правило (ru.itmo.is.analytics.service.TransferAdviceService): по паре
-- (тип, размер) сравнивается прогноз спроса на 3 дня (demandforecast) со
-- свободными предметами на точке. Если на одной точке спрос больше доступного
-- (дефицит), а на другой доступно больше спроса (излишек) — рекомендуется
-- перевозка amount = min(дефицит, излишек).
--
-- Чистая демо-пара: сноуборды размера 165 (тип 1, маркер bookingpercent = 50).
--  • Точка 2: 8 исторических аренд на каждый «будущий» день недели за 28 дней
--    → прогноз 2 ар./день; свободных предметов 165 на точке 2 нет → дефицит.
--  • Точка 1: два свободных предмета 165, спроса нет → излишек.
-- После заливки страница «Потребность в перевозке» (/app/analytics/transfers)
-- показывает рекомендацию: перевезти 2 предмета с точки 1 на точку 2.
--
-- Идемпотентно (демо-предметы пересоздаются), совместимо с
-- POST /analytics/forecast/refresh: пересчёт из этой истории даёт те же
-- значения прогноза (round(8 аренд / 4 недели) = 2).
-- ============================================================================

BEGIN;

DO $$
DECLARE
    item_id BIGINT;
    fdate DATE;
    dow_target INT;
    back INT;
    rent_at TIMESTAMP;
    back_date DATE;
BEGIN
    -- 0) Чистим предыдущие версии демо-данных.
    DELETE FROM rent
    WHERE inventoryid IS NULL AND spotid = 2 AND state = 'completed'
      AND startat >= CURRENT_DATE - 40;
    DELETE FROM rent
    WHERE inventoryid = (SELECT i.id FROM inventory i
                         WHERE i.type = 1 AND i.size = 155
                         ORDER BY i.id LIMIT 1)
      AND spotid = 2 AND state = 'completed';
    DELETE FROM demandforecast
    WHERE inventorytype = 1 AND spotid = 2 AND size = 155
      AND forecastdate >= CURRENT_DATE;
    DELETE FROM demandforecast
    WHERE inventorytype = 1 AND spotid = 2 AND size = 165
      AND forecastdate >= CURRENT_DATE;

    DELETE FROM pricing
    WHERE inventoryid IN (SELECT i.id FROM inventory i
                          WHERE i.type = 1 AND i.size = 165
                            AND i.bookingpercent = 50.0);
    DELETE FROM instock
    WHERE inventoryid IN (SELECT i.id FROM inventory i
                          WHERE i.type = 1 AND i.size = 165
                            AND i.bookingpercent = 50.0);
    DELETE FROM repairrequest
    WHERE inventoryid IN (SELECT i.id FROM inventory i
                          WHERE i.type = 1 AND i.size = 165
                            AND i.bookingpercent = 50.0);
    DELETE FROM booking
    WHERE inventoryid IN (SELECT i.id FROM inventory i
                          WHERE i.type = 1 AND i.size = 165
                            AND i.bookingpercent = 50.0);
    DELETE FROM writeoff
    WHERE inventoryid IN (SELECT i.id FROM inventory i
                          WHERE i.type = 1 AND i.size = 165
                            AND i.bookingpercent = 50.0);
    DELETE FROM rent
    WHERE inventoryid IN (SELECT i.id FROM inventory i
                          WHERE i.type = 1 AND i.size = 165
                            AND i.bookingpercent = 50.0);
    DELETE FROM inventory
    WHERE type = 1 AND size = 165 AND bookingpercent = 50.0;

    -- 1) Демо-предметы: два свободных сноуборда 165 на точке 1 (излишек).
    INSERT INTO inventory (type, size, state, condition, bookingpercent)
    SELECT 1, 165.0, 'available', 'good', 50.0 FROM generate_series(1, 2);

    INSERT INTO instock (spotid, inventoryid)
    SELECT 1, i.id FROM inventory i
    WHERE i.type = 1 AND i.size = 165 AND i.bookingpercent = 50.0;

    INSERT INTO pricing (inventoryid, spotid, price)
    SELECT i.id, 1, 1500.0 FROM inventory i
    WHERE i.type = 1 AND i.size = 165 AND i.bookingpercent = 50.0;

    SELECT i.id INTO item_id
    FROM inventory i
    WHERE i.type = 1 AND i.size = 165 AND i.bookingpercent = 50.0
    ORDER BY i.id
    LIMIT 1;
    IF item_id IS NULL THEN
        RAISE EXCEPTION 'Демо-предмет типа 1 размера 165 не создан';
    END IF;

    -- 2) История: 8 аренд за последние 28 дней в день недели today+offset.
    FOR offset_ IN 1..3 LOOP
        fdate := CURRENT_DATE + offset_;
        dow_target := EXTRACT(ISODOW FROM fdate)::int;
        FOR back IN 1..28 LOOP
            back_date := CURRENT_DATE - back;
            IF EXTRACT(ISODOW FROM back_date)::int = dow_target THEN
                rent_at := back_date::timestamp + TIME '11:00';
                INSERT INTO rent (clientid, inventoryid, employeeid, spotid,
                                  duration, state, startat)
                VALUES (3, item_id, 1, 2, INTERVAL '4 hours', 'completed', rent_at);
                rent_at := back_date::timestamp + TIME '15:00';
                INSERT INTO rent (clientid, inventoryid, employeeid, spotid,
                                  duration, state, startat)
                VALUES (3, item_id, 1, 2, INTERVAL '4 hours', 'completed', rent_at);
            END IF;
        END LOOP;
    END LOOP;

    -- 3) Прогноз: по 2 предмета/день на точке 2 на ближайшие 3 дня.
    FOR offset_ IN 1..3 LOOP
        fdate := CURRENT_DATE + offset_;
        INSERT INTO demandforecast (inventorytype, spotid, size, forecastdate, amount)
        VALUES (1, 2, 165, fdate, 2)
        ON CONFLICT (inventorytype, spotid, size, forecastdate)
        DO UPDATE SET amount = EXCLUDED.amount;
    END LOOP;
END $$;

COMMIT;
