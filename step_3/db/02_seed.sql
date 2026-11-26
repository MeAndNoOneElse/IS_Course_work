-- ============================================================================
-- Step 3. Demo / test data
-- ----------------------------------------------------------------------------
-- Run AFTER:
--   step_2/ddl.sql
--   step_2/triggers.sql
--   step_2/function_1.sql ... function_5.sql
--   step_2/index.sql
--   step_2/dml.sql
--   step_3/db/01_migration.sql
--
-- Password for every demo account: Password1!
-- The value below is a real BCrypt hash ($2b$), compatible with Spring
-- Security's BCryptPasswordEncoder. The placeholders in step_2/dml.sql
-- ('hashed_pass_1', 'hashed_pass_2') are NOT valid BCrypt hashes; this script
-- replaces them with real hashes.
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- Clients
-- ----------------------------------------------------------------------------
UPDATE Client
SET psswrd = '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'
WHERE LOWER(Email) IN ('ivan.i@example.com', 'anna.s@example.com');

INSERT INTO Client (Name, Email, psswrd)
SELECT 'Демо Клиент', 'client@demo.ru',
       '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'
WHERE NOT EXISTS (
    SELECT 1 FROM Client WHERE LOWER(Email) = 'client@demo.ru'
);

-- ----------------------------------------------------------------------------
-- Employees
-- ----------------------------------------------------------------------------
UPDATE Employee
SET Email = 'cashier@demo.ru',
    PasswordHash = '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'
WHERE Name = 'Петр Васильев';

UPDATE Employee
SET Email = 'manager@demo.ru',
    PasswordHash = '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'
WHERE Name = 'Елена Морозова';

INSERT INTO Employee (Name, Position, RentalSpot, Email, PasswordHash)
SELECT 'Демо Кассир', 'cashier', 1, 'cashier@demo.ru',
       '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'
WHERE NOT EXISTS (
    SELECT 1 FROM Employee WHERE LOWER(Email) = 'cashier@demo.ru'
);

INSERT INTO Employee (Name, Position, RentalSpot, Email, PasswordHash)
SELECT 'Демо Менеджер', 'manager', 2, 'manager@demo.ru',
       '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'
WHERE NOT EXISTS (
    SELECT 1 FROM Employee WHERE LOWER(Email) = 'manager@demo.ru'
);

INSERT INTO Employee (Name, Position, RentalSpot, Email, PasswordHash)
SELECT 'Демо Техник', 'technician', 1, 'technician@demo.ru',
       '$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK'
WHERE NOT EXISTS (
    SELECT 1 FROM Employee WHERE LOWER(Email) = 'technician@demo.ru'
);

-- ----------------------------------------------------------------------------
-- Make the demo timeline relative to "now"
-- ----------------------------------------------------------------------------
UPDATE Rent
SET StartAt = CURRENT_TIMESTAMP - INTERVAL '2 hours'
WHERE State = 'active';

UPDATE Booking
SET BookingStart = CURRENT_TIMESTAMP + INTERVAL '1 day',
    BookingEnd   = CURRENT_TIMESTAMP + INTERVAL '1 day 8 hours'
WHERE ClientID = 2
  AND InventoryID = 2;

INSERT INTO Booking (ClientID, InventoryID, BookingStart, BookingEnd, BookingPrice)
SELECT c.ID,
       3,
       CURRENT_TIMESTAMP + INTERVAL '1 day',
       CURRENT_TIMESTAMP + INTERVAL '1 day 8 hours',
       2000
FROM Client c
WHERE LOWER(c.Email) = 'client@demo.ru'
  AND NOT EXISTS (
      SELECT 1
      FROM Booking b
      WHERE b.ClientID = c.ID
        AND b.InventoryID = 3
  );

-- ----------------------------------------------------------------------------
-- Demand forecast for the next three days
-- ----------------------------------------------------------------------------
INSERT INTO DemandForecast (InventoryType, SpotID, Size, Amount, ForecastDate)
VALUES
    (1, 1, 155, 5, CURRENT_DATE + 1),
    (1, 1, 160, 4, CURRENT_DATE + 1),
    (2, 1, 170, 3, CURRENT_DATE + 1),
    (1, 2, 155, 2, CURRENT_DATE + 1),
    (2, 2, 170, 6, CURRENT_DATE + 1),
    (1, 1, 155, 7, CURRENT_DATE + 2),
    (1, 1, 160, 6, CURRENT_DATE + 2),
    (2, 1, 170, 4, CURRENT_DATE + 2),
    (1, 2, 155, 3, CURRENT_DATE + 2),
    (2, 2, 170, 5, CURRENT_DATE + 2),
    (1, 1, 155, 4, CURRENT_DATE + 3),
    (1, 1, 160, 3, CURRENT_DATE + 3),
    (2, 1, 170, 2, CURRENT_DATE + 3),
    (1, 2, 155, 2, CURRENT_DATE + 3),
    (2, 2, 170, 4, CURRENT_DATE + 3)
ON CONFLICT (InventoryType, SpotID, Size, ForecastDate)
DO UPDATE SET Amount = EXCLUDED.Amount;

-- ----------------------------------------------------------------------------
-- Open repair request for the damaged inventory item (ID = 4 in dml.sql)
-- ----------------------------------------------------------------------------
INSERT INTO RepairRequest (RepairCenterID, InventoryID, Price, Status, Description, CreatedAt)
SELECT 1, 4, 0, 'pending', 'Повреждение канта после возврата', CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1
    FROM RepairRequest
    WHERE InventoryID = 4
      AND Status = 'pending'
);

-- ----------------------------------------------------------------------------
-- Demo notification for the manager
-- ----------------------------------------------------------------------------
INSERT INTO Notification (Message, CreatedAt)
SELECT 'Проверьте заявку на ремонт инвентаря #4', CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1
    FROM Notification
    WHERE Message = 'Проверьте заявку на ремонт инвентаря #4'
);

INSERT INTO AddressTo (EmployeeID, NotificationID)
SELECT e.ID, n.ID
FROM Employee e
CROSS JOIN Notification n
WHERE LOWER(e.Email) = 'manager@demo.ru'
  AND n.Message = 'Проверьте заявку на ремонт инвентаря #4'
  AND NOT EXISTS (
      SELECT 1
      FROM AddressTo a
      WHERE a.EmployeeID = e.ID
        AND a.NotificationID = n.ID
  );

-- ----------------------------------------------------------------------------
-- Available item on spot 1 (P0: booking/rent scenarios). Idempotent.
-- Sanctioned DEV-4 / C-01 / C-01R (PLAYBOOK §10.3.0).
-- ----------------------------------------------------------------------------
INSERT INTO Inventory (Type, Size, State, Condition, BookingPercent)
SELECT 1, 155.0, 'available', 'good', 5.0
WHERE NOT EXISTS (
    SELECT 1 FROM Inventory i
    WHERE i.Type = 1 AND i.Size = 155.0 AND i.State = 'available'
      AND i.BookingPercent = 5.0
);

INSERT INTO InStock (SpotID, InventoryID)
SELECT 1, i.ID FROM Inventory i
WHERE i.Type = 1 AND i.Size = 155.0 AND i.BookingPercent = 5.0
  AND NOT EXISTS (SELECT 1 FROM InStock s WHERE s.SpotID = 1 AND s.InventoryID = i.ID);

INSERT INTO Pricing (InventoryID, SpotID, Price)
SELECT i.ID, 1, 1500.0 FROM Inventory i
WHERE i.Type = 1 AND i.Size = 155.0 AND i.BookingPercent = 5.0
  AND NOT EXISTS (SELECT 1 FROM Pricing p WHERE p.SpotID = 1 AND p.InventoryID = i.ID);
COMMIT;
