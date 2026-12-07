-- ============================================================================
-- Step 3. Schema extensions
-- ----------------------------------------------------------------------------
-- Run AFTER the step-2 scripts (ddl.sql, triggers.sql, function_*.sql, index.sql).
-- The script is additive: it does not replace step-2 functions or triggers.
--
-- Target schema is taken from search_path. On helios, for example:
--   SET search_path TO s467742;
--
-- What this script changes:
--   1. Employee: email + BCrypt password hash (employee login).
--   2. Client/Employee: refresh-token columns.
--   3. RepairRequest: description and timestamps.
--   4. Rent: Date DATE -> StartAt TIMESTAMP (dueAt is derived as StartAt + Duration).
--   5. DemandForecast: forecast date + size in the primary key.
--   6. Notification/AddressTo: created-at and read flags for employee notifications.
--
-- What this script intentionally does NOT do:
--   * no client-targeted notifications;
--   * no employee invitation/approval statuses;
--   * no booking delete/refresh triggers. These step-2 gaps are handled by the
--     backend services (see db/README.md).
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. Employee authentication
-- ----------------------------------------------------------------------------
ALTER TABLE Employee ADD COLUMN IF NOT EXISTS Email VARCHAR(150);
ALTER TABLE Employee ADD COLUMN IF NOT EXISTS PasswordHash VARCHAR(255);

COMMENT ON COLUMN Employee.Email IS
    'Employee login. NULL for legacy rows that have not been invited yet.';
COMMENT ON COLUMN Employee.PasswordHash IS
    'BCrypt password hash ($2a$/$2b$/$2y$). NULL until the employee sets a password.';

-- Case-insensitive uniqueness, while still allowing multiple NULL e-mails.
CREATE UNIQUE INDEX IF NOT EXISTS ux_employee_email_lower
    ON Employee (LOWER(Email))
    WHERE Email IS NOT NULL;

-- ----------------------------------------------------------------------------
-- 2. Refresh tokens
-- ----------------------------------------------------------------------------
-- The application stores only a SHA-256 hex digest of the current refresh
-- token (64 characters). The raw token is returned to the client once.
ALTER TABLE Client   ADD COLUMN IF NOT EXISTS RefreshTokenHash VARCHAR(64);
ALTER TABLE Client   ADD COLUMN IF NOT EXISTS RefreshTokenExpiresAt TIMESTAMP;
ALTER TABLE Employee ADD COLUMN IF NOT EXISTS RefreshTokenHash VARCHAR(64);
ALTER TABLE Employee ADD COLUMN IF NOT EXISTS RefreshTokenExpiresAt TIMESTAMP;

COMMENT ON COLUMN Client.RefreshTokenHash IS
    'SHA-256 hex digest of the active refresh token; NULL means no active refresh session.';
COMMENT ON COLUMN Client.RefreshTokenExpiresAt IS
    'Expiration time of the active refresh token.';
COMMENT ON COLUMN Employee.RefreshTokenHash IS
    'SHA-256 hex digest of the active refresh token; NULL means no active refresh session.';
COMMENT ON COLUMN Employee.RefreshTokenExpiresAt IS
    'Expiration time of the active refresh token.';

-- ----------------------------------------------------------------------------
-- 3. RepairRequest: description and lifecycle timestamps
-- ----------------------------------------------------------------------------
ALTER TABLE RepairRequest ADD COLUMN IF NOT EXISTS Description TEXT;
ALTER TABLE RepairRequest ADD COLUMN IF NOT EXISTS CreatedAt TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE RepairRequest ADD COLUMN IF NOT EXISTS CompletedAt TIMESTAMP;

COMMENT ON COLUMN RepairRequest.Description IS
    'Damage description entered by the employee (U009).';
COMMENT ON COLUMN RepairRequest.CreatedAt IS
    'When the repair request was created.';
COMMENT ON COLUMN RepairRequest.CompletedAt IS
    'When the repair was completed (U013); NULL while the request is open.';

-- ----------------------------------------------------------------------------
-- 4. Rent: Date -> StartAt TIMESTAMP
-- ----------------------------------------------------------------------------
-- Rent.dueAt is not stored: dueAt = StartAt + Duration.
-- Overdue is derived: State = ACTIVE AND CURRENT_TIMESTAMP > StartAt + Duration.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'rent'
          AND column_name = 'date'
    ) AND NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'rent'
          AND column_name = 'startat'
    ) THEN
        ALTER TABLE Rent RENAME COLUMN date TO startat;
    END IF;
END $$;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'rent'
          AND column_name = 'startat'
    ) THEN
        ALTER TABLE Rent ALTER COLUMN startat TYPE TIMESTAMP USING startat::timestamp;
        ALTER TABLE Rent ALTER COLUMN startat SET DEFAULT CURRENT_TIMESTAMP;
        ALTER TABLE Rent ALTER COLUMN startat SET NOT NULL;
    END IF;
END $$;

COMMENT ON COLUMN Rent.StartAt IS
    'Rental start date and time. dueAt is derived as StartAt + Duration.';

-- The step-2 procedure referenced the old column name `Date` and inserted
-- CURRENT_DATE. The signature and validation logic stay exactly the same; only
-- the column name and the value (CURRENT_TIMESTAMP) are updated so the storage
-- layer keeps using the step-2 procedure instead of re-implementing it in Java.
CREATE OR REPLACE PROCEDURE issue_inventory_for_rent(
    p_client_id BIGINT,
    p_inventory_id BIGINT,
    p_employee_id BIGINT,
    p_spot_id BIGINT,
    p_duration INTERVAL
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_state inventory_state_enum;
    v_condition inventory_condition_enum;
    v_in_stock BOOLEAN;
    v_client_booking_id BIGINT;
    v_other_booking_exists BOOLEAN;
BEGIN
    SELECT State, Condition
    INTO v_state, v_condition
    FROM Inventory
    WHERE ID = p_inventory_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Инвентарь с ID % не найден', p_inventory_id;
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM InStock WHERE SpotID = p_spot_id AND InventoryID = p_inventory_id
    ) INTO v_in_stock;

    IF NOT v_in_stock THEN
        RAISE EXCEPTION 'Инвентарь с ID % не числится на точке проката %', p_inventory_id, p_spot_id;
    END IF;

    IF v_condition = 'damaged' THEN
        RAISE EXCEPTION 'Инвентарь с ID % поврежден (damaged) и не может быть выдан', p_inventory_id;
    END IF;

    IF v_state NOT IN ('available', 'booked') THEN
        RAISE EXCEPTION 'Инвентарь с ID % недоступен для выдачи (текущий статус: %)', p_inventory_id, v_state;
    END IF;

    SELECT EXISTS (
        SELECT 1
        FROM Booking
        WHERE InventoryID = p_inventory_id
          AND ClientID <> p_client_id
          AND BookingStart < (CURRENT_TIMESTAMP + p_duration + INTERVAL '20 minutes')
          AND (BookingEnd + INTERVAL '20 minutes') > CURRENT_TIMESTAMP
    ) INTO v_other_booking_exists;

    IF v_other_booking_exists THEN
        RAISE EXCEPTION 'Инвентарь с ID % забронирован другим клиентом на пересекающееся время', p_inventory_id;
    END IF;

    SELECT ID INTO v_client_booking_id
    FROM Booking
    WHERE InventoryID = p_inventory_id
      AND ClientID = p_client_id
      AND BookingStart <= (CURRENT_TIMESTAMP + INTERVAL '1 hour')
      AND BookingEnd >= CURRENT_TIMESTAMP
    ORDER BY BookingStart ASC
    LIMIT 1;

    IF v_client_booking_id IS NOT NULL THEN
        DELETE FROM Booking WHERE ID = v_client_booking_id;
    ELSIF v_state = 'booked' THEN
        RAISE EXCEPTION 'Инвентарь имеет статус booked, но подходящая бронь для клиента % не найдена', p_client_id;
    END IF;

    INSERT INTO Rent (ClientID, InventoryID, EmployeeID, SpotID, Duration, State, StartAt)
    VALUES (p_client_id, p_inventory_id, p_employee_id, p_spot_id, p_duration, 'active', CURRENT_TIMESTAMP);

    UPDATE Inventory
    SET State = 'rented'
    WHERE ID = p_inventory_id;
END;
$$;

-- ----------------------------------------------------------------------------
-- 5. DemandForecast: forecast date and size in the primary key
-- ----------------------------------------------------------------------------
ALTER TABLE DemandForecast
    ADD COLUMN IF NOT EXISTS ForecastDate DATE NOT NULL DEFAULT CURRENT_DATE;

-- The old primary key was (InventoryType, SpotID). Rows with an unknown size
-- cannot participate in the new key. The seed table is normally empty at this
-- point; if it is not, delete only rows that cannot be keyed.
DELETE FROM DemandForecast WHERE Size IS NULL;

DO $$
DECLARE
    v_constraint_name TEXT;
BEGIN
    SELECT conname
    INTO v_constraint_name
    FROM pg_constraint
    WHERE conrelid = 'demandforecast'::regclass
      AND contype = 'p';

    IF v_constraint_name IS NOT NULL THEN
        EXECUTE format('ALTER TABLE DemandForecast DROP CONSTRAINT %I', v_constraint_name);
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'demandforecast'::regclass
          AND contype = 'p'
    ) THEN
        ALTER TABLE DemandForecast
            ADD CONSTRAINT demandforecast_pkey
            PRIMARY KEY (InventoryType, SpotID, Size, ForecastDate);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_demandforecast_date_spot
    ON DemandForecast (ForecastDate, SpotID, InventoryType);

COMMENT ON COLUMN DemandForecast.ForecastDate IS
    'Date for which the demand amount is predicted (per type/spot/size).';

-- ----------------------------------------------------------------------------
-- 6. Employee notifications: creation time and read state
-- ----------------------------------------------------------------------------
ALTER TABLE Notification ADD COLUMN IF NOT EXISTS CreatedAt TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE AddressTo ADD COLUMN IF NOT EXISTS IsRead BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE AddressTo ADD COLUMN IF NOT EXISTS ReadAt TIMESTAMP;

COMMENT ON COLUMN Notification.CreatedAt IS
    'When the notification was created.';
COMMENT ON COLUMN AddressTo.IsRead IS
    'Whether the addressed employee has read the notification.';
COMMENT ON COLUMN AddressTo.ReadAt IS
    'When the addressed employee read the notification.';

-- ----------------------------------------------------------------------------
-- 7. Ранний возврат аренды (fixes #16): фактическая сумма и момент возврата.
-- Price REAL согласован с другими денежными колонками схемы (BookingPrice,
-- Purchase.Price, RepairRequest.Price); NULL — аренда ещё не возвращена.
-- ----------------------------------------------------------------------------
ALTER TABLE Rent ADD COLUMN IF NOT EXISTS Price REAL;
ALTER TABLE Rent ADD COLUMN IF NOT EXISTS CompletedAt TIMESTAMP;

COMMENT ON COLUMN Rent.Price IS
    'Amount actually charged for the rent (full or prorated for an early return).';
COMMENT ON COLUMN Rent.CompletedAt IS
    'When the rent was returned (closed).';

-- ----------------------------------------------------------------------------
-- 8. Уведомления клиенту (fixes round-3 #4): при отмене брони сотрудником
-- клиент получает сообщение (текст от сотрудника опционален).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ClientNotification (
    ID BIGSERIAL PRIMARY KEY,
    ClientID BIGINT NOT NULL REFERENCES Client(ID) ON DELETE CASCADE,
    Message TEXT NOT NULL,
    IsRead BOOLEAN NOT NULL DEFAULT FALSE,
    CreatedAt TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ReadAt TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_clientnotification_client
    ON ClientNotification(ClientID, CreatedAt DESC);

COMMENT ON TABLE ClientNotification IS
    'Notifications addressed to a client (e.g. staff cancelled their booking).';
COMMENT ON COLUMN ClientNotification.Message IS
    'Notification text shown to the client in their bookings area.';

COMMIT;