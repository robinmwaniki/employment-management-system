-- Backfill stable public identifiers without changing existing primary keys or foreign keys.
-- gen_random_uuid() is provided by PostgreSQL; each row receives an independent UUID.
DO $$
DECLARE
    table_name text;
    constraint_name text;
BEGIN
    FOREACH table_name IN ARRAY ARRAY[
        'departments',
        'employees',
        'users',
        'attendance',
        'announcement',
        'leave_requests',
        'notifications',
        'payroll',
        'performance_reviews',
        'system_logs',
        'company_profile'
    ]
    LOOP
        -- A Flyway V7 baseline can legitimately represent a partially provisioned
        -- legacy schema. Only add identifiers to tables that already exist.
        IF to_regclass(format('%I', table_name)) IS NULL THEN
            CONTINUE;
        END IF;

        EXECUTE format('ALTER TABLE %I ADD COLUMN IF NOT EXISTS public_id uuid', table_name);
        EXECUTE format('UPDATE %I SET public_id = gen_random_uuid() WHERE public_id IS NULL', table_name);
        EXECUTE format('ALTER TABLE %I ALTER COLUMN public_id SET DEFAULT gen_random_uuid()', table_name);
        EXECUTE format('ALTER TABLE %I ALTER COLUMN public_id SET NOT NULL', table_name);
        constraint_name := table_name || '_public_id_key';
        IF NOT EXISTS (
            SELECT 1 FROM pg_constraint
            WHERE conname = constraint_name
              AND connamespace = current_schema()::regnamespace
        ) THEN
            EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I UNIQUE (public_id)', table_name, constraint_name);
        END IF;
    END LOOP;
END $$;
