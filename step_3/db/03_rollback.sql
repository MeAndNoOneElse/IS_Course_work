-- ============================================================================
-- Step 3. Rollback of 01_migration.sql
-- ----------------------------------------------------------------------------
-- WARNING: destructive. Run only on a local/dev database.
-- Some changes cannot be rolled back without data loss:
--   * DemandForecast history for different sizes/dates is collapsed to one
--     row per (InventoryType, SpotID);
--   * Rent.StartAt is truncated to a date;
--   * employee e-mails/passwords and refresh tokens are removed.
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 6. Employee notifications
-- ----------------------------------------------------------------------------
ALTER TABLE Notification DROP COLUMN IF EXISTS CreatedAt;
ALTER TABLE AddressTo DROP COLUMN IF EXISTS IsRead;
ALTER TABLE AddressTo DROP COLUMN IF EXISTS ReadAt;

-- ----------------------------------------------------------------------------
-- 5. DemandForecast
-- ----------------------------------------------------------------------------
DROP INDEX IF EXISTS idx_demandforecast_date_spot;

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

-- Keep one row per (InventoryType, SpotID) before restoring the old key.
DELETE FROM DemandForecast d
USING DemandForecast x
WHERE d.ctid > x.ctid
  AND d.InventoryType = x.InventoryType
  AND d.SpotID = x.SpotID;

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
            PRIMARY KEY (InventoryType, SpotID);
    END IF;
END $$;

ALTER TABLE DemandForecast DROP COLUMN IF EXISTS ForecastDate;

-- ----------------------------------------------------------------------------
-- 4. Rent: StartAt TIMESTAMP -> Date DATE
-- ----------------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'rent'
          AND column_name = 'startat'
    ) AND NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'rent'
          AND column_name = 'date'
    ) THEN
        ALTER TABLE Rent RENAME COLUMN startat TO date;
    END IF;
END $$;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'rent'
          AND column_name = 'date'
    ) THEN
        ALTER TABLE Rent ALTER COLUMN date TYPE DATE USING date::date;
        ALTER TABLE Rent ALTER COLUMN date SET DEFAULT CURRENT_DATE;
        ALTER TABLE Rent ALTER COLUMN date SET NOT NULL;
    END IF;
END $$;

-- Restore the step-2 procedure exactly as it was before the migration.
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

    INSERT INTO Rent (ClientID, InventoryID, EmployeeID, SpotID, Duration, State, Date)
    VALUES (p_client_id, p_inventory_id, p_employee_id, p_spot_id, p_duration, 'active', CURRENT_DATE);

    UPDATE Inventory
    SET State = 'rented'
    WHERE ID = p_inventory_id;
END;
$$;

-- ----------------------------------------------------------------------------
-- 3. RepairRequest
-- ----------------------------------------------------------------------------
ALTER TABLE RepairRequest DROP COLUMN IF EXISTS Description;
ALTER TABLE RepairRequest DROP COLUMN IF EXISTS CreatedAt;
ALTER TABLE RepairRequest DROP COLUMN IF EXISTS CompletedAt;

-- ----------------------------------------------------------------------------
-- 2. Refresh tokens
-- ----------------------------------------------------------------------------
ALTER TABLE Client   DROP COLUMN IF EXISTS RefreshTokenHash;
ALTER TABLE Client   DROP COLUMN IF EXISTS RefreshTokenExpiresAt;
ALTER TABLE Employee DROP COLUMN IF EXISTS RefreshTokenHash;
ALTER TABLE Employee DROP COLUMN IF EXISTS RefreshTokenExpiresAt;

-- ----------------------------------------------------------------------------
-- 1. Employee authentication
-- ----------------------------------------------------------------------------
DROP INDEX IF EXISTS ux_employee_email_lower;
ALTER TABLE Employee DROP COLUMN IF EXISTS Email;
ALTER TABLE Employee DROP COLUMN IF EXISTS PasswordHash;

COMMIT;
