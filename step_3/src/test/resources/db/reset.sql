-- ============================================================================
-- Test fixture (PLAYBOOK §10.3.1, C-01 / C-01R).
-- Выполняется ResourceDatabasePopulator перед каждым тестом.
-- Все INSERT — с явными списками колонок (M-11); id фиксированы, последовательности
-- выставляются явно. Инварианты: inventory 1 = rented (rent 1), inventory 5 = available
-- (свободный предмет для брони/выдачи), rent 2 просрочена (OVERDUE), rentalspot 3
-- существует для проверок доступа к перевозкам, inventory 4 + repairrequest 1 открыты.
-- ============================================================================

TRUNCATE TABLE clientnotification, addressto, notification, package, transfer, repairrequest, writeoff,
               purchase, rent, booking, pricing, instock, inventory, employee, client,
               repaircenter, rentalspot, inventorytype, demandforecast, opponentprices,
               opponents RESTART IDENTITY CASCADE;

INSERT INTO rentalspot (id, address) VALUES
    (1, 'ул. Горная, 15 (Курорт Альфа)'),
    (2, 'ул. Снежная, 42 (Курорт Бета)'),
    (3, 'ул. Ветреная, 7 (Курорт Гамма)');

INSERT INTO inventorytype (id, name, durability) VALUES
    (1, 'Сноуборд жесткий', INTERVAL '2 years'),
    (2, 'Лыжи горные', INTERVAL '3 years'),
    (3, 'Шлем защитный', INTERVAL '5 years');

INSERT INTO client (id, name, email, psswrd) VALUES
    (1, 'Иван Иванов', 'ivan.i@example.com', '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'),
    (2, 'Анна Смирнова', 'anna.s@example.com', '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'),
    (3, 'Демо Клиент', 'client@demo.ru', '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK');

INSERT INTO repaircenter (id, address) VALUES
    (1, 'Промзона, ангар 4');

INSERT INTO employee (id, name, position, rentalspot, email, passwordhash) VALUES
    (1, 'Петр Васильев', 'cashier', 1, 'cashier@demo.ru', '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'),
    (2, 'Елена Морозова', 'manager', 2, 'manager@demo.ru', '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'),
    (3, 'Демо Техник', 'technician', 1, 'technician@demo.ru', '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK');

INSERT INTO inventory (id, type, size, state, condition, bookingpercent) VALUES
    (1, 1, 155.0, 'rented', 'good', 10.0),
    (2, 1, 160.0, 'available', 'good', 15.0),
    (3, 2, 170.0, 'available', 'good', 20.0),
    (4, 2, 175.0, 'needs_repair', 'damaged', 0.0),
    (5, 1, 155.0, 'available', 'good', 5.0),
    (6, 2, 170.0, 'rented', 'good', 25.0);

INSERT INTO instock (spotid, inventoryid) VALUES
    (1, 1), (1, 2), (2, 3), (2, 4), (1, 5), (1, 6);

INSERT INTO pricing (inventoryid, spotid, price) VALUES
    (1, 1, 1500.0), (2, 1, 1500.0), (3, 2, 2000.0), (4, 2, 2200.0), (5, 1, 1500.0), (6, 1, 2000.0);

-- trg_validate_booking переводит inventory 2 и 3 в 'booked'
INSERT INTO booking (id, clientid, inventoryid, bookingstart, bookingend, bookingprice) VALUES
    (1, 2, 2, LOCALTIMESTAMP + INTERVAL '1 day', LOCALTIMESTAMP + INTERVAL '1 day 8 hours', 1500.0),
    (2, 3, 3, LOCALTIMESTAMP + INTERVAL '1 day', LOCALTIMESTAMP + INTERVAL '1 day 8 hours', 2000.0);

INSERT INTO rent (id, clientid, inventoryid, employeeid, spotid, duration, state, startat) VALUES
    (1, 1, 1, 1, 1, INTERVAL '4 hours', 'active', LOCALTIMESTAMP - INTERVAL '2 hours'),
    (2, 3, 6, 1, 1, INTERVAL '4 hours', 'active', LOCALTIMESTAMP - INTERVAL '10 hours');

-- C-01R: страховка инварианта — предмет 1 отдан в аренду
UPDATE inventory SET state = 'rented' WHERE id = 1;

INSERT INTO repairrequest (id, repaircenterid, inventoryid, price, status, description, createdat) VALUES
    (1, 1, 4, 0.0, 'pending', 'Повреждение канта после возврата', LOCALTIMESTAMP);

INSERT INTO notification (id, message, createdat) VALUES
    (1, 'Проверьте заявку на ремонт инвентаря #4', LOCALTIMESTAMP);

INSERT INTO addressto (id, employeeid, notificationid, isread, readat) VALUES
    (1, 2, 1, FALSE, NULL);

SELECT setval(pg_get_serial_sequence('rentalspot', 'id'), (SELECT MAX(id) FROM rentalspot));
SELECT setval(pg_get_serial_sequence('inventorytype', 'id'), (SELECT MAX(id) FROM inventorytype));
SELECT setval(pg_get_serial_sequence('client', 'id'), (SELECT MAX(id) FROM client));
SELECT setval(pg_get_serial_sequence('repaircenter', 'id'), (SELECT MAX(id) FROM repaircenter));
SELECT setval(pg_get_serial_sequence('employee', 'id'), (SELECT MAX(id) FROM employee));
SELECT setval(pg_get_serial_sequence('inventory', 'id'), (SELECT MAX(id) FROM inventory));
SELECT setval(pg_get_serial_sequence('booking', 'id'), (SELECT MAX(id) FROM booking));
SELECT setval(pg_get_serial_sequence('rent', 'id'), (SELECT MAX(id) FROM rent));
SELECT setval(pg_get_serial_sequence('repairrequest', 'id'), (SELECT MAX(id) FROM repairrequest));
SELECT setval(pg_get_serial_sequence('notification', 'id'), (SELECT MAX(id) FROM notification));
SELECT setval(pg_get_serial_sequence('addressto', 'id'), (SELECT MAX(id) FROM addressto));
SELECT setval(pg_get_serial_sequence('purchase', 'id'), 1, false);
SELECT setval(pg_get_serial_sequence('writeoff', 'id'), 1, false);
SELECT setval(pg_get_serial_sequence('transfer', 'id'), 1, false);
SELECT setval(pg_get_serial_sequence('package', 'id'), 1, false);
-- ----------------------------------------------------------------------------
-- P1-06 / §16.2: demand forecast (значения идентичны db/02_seed.sql). TRUNCATE выше
-- очищает demandforecast; строки добавлены для M12/M13 и не влияют на P0-ожидания.
-- ----------------------------------------------------------------------------
INSERT INTO demandforecast (inventorytype, spotid, size, amount, forecastdate) VALUES
    (1, 1, 155, 5, CURRENT_DATE + 1), (1, 1, 160, 4, CURRENT_DATE + 1),
    (2, 1, 170, 3, CURRENT_DATE + 1), (1, 2, 155, 2, CURRENT_DATE + 1), (2, 2, 170, 6, CURRENT_DATE + 1),
    (1, 1, 155, 7, CURRENT_DATE + 2), (1, 1, 160, 6, CURRENT_DATE + 2),
    (2, 1, 170, 4, CURRENT_DATE + 2), (1, 2, 155, 3, CURRENT_DATE + 2), (2, 2, 170, 5, CURRENT_DATE + 2),
    (1, 1, 155, 4, CURRENT_DATE + 3), (1, 1, 160, 3, CURRENT_DATE + 3),
    (2, 1, 170, 2, CURRENT_DATE + 3), (1, 2, 155, 2, CURRENT_DATE + 3), (2, 2, 170, 4, CURRENT_DATE + 3)
ON CONFLICT (inventorytype, spotid, size, forecastdate) DO UPDATE SET amount = EXCLUDED.amount;
-- ----------------------------------------------------------------------------
-- P2 (M14) / §21.1: конкуренты и их цены. Аддитивно; P0/P1-инварианты
-- (inventory 1 = rented, inventory 5 = available, три точки, 15 forecast-строк)
-- не затрагиваются, TRUNCATE выше очищает обе таблицы.
-- ----------------------------------------------------------------------------
INSERT INTO opponents (id, orgname, address) VALUES
    (1, 'SnowRent Competitor', 'ул. Горная, 17');

INSERT INTO opponentprices (id, inventorytype, opspotid, size, amount) VALUES
    (1, 1, 1, 160, 2000),
    (2, 2, 1, 170, 3000);

SELECT setval(pg_get_serial_sequence('opponents', 'id'), (SELECT MAX(id) FROM opponents));
SELECT setval(pg_get_serial_sequence('opponentprices', 'id'), (SELECT MAX(id) FROM opponentprices));