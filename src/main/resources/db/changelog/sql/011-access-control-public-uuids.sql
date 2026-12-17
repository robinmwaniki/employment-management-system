-- Add stable public identifiers to access-control resources without changing internal BIGINT keys.
DO $$
DECLARE
    target_table text;
    constraint_name text;
BEGIN
    FOREACH target_table IN ARRAY ARRAY['access_bundles', 'access_roles']
    LOOP
        IF to_regclass(format('%I', target_table)) IS NULL THEN
            RAISE EXCEPTION 'Required access-control table % does not exist', target_table;
        END IF;

        EXECUTE format('ALTER TABLE %I ADD COLUMN IF NOT EXISTS public_id uuid', target_table);
        EXECUTE format('UPDATE %I SET public_id = gen_random_uuid() WHERE public_id IS NULL', target_table);
        EXECUTE format('ALTER TABLE %I ALTER COLUMN public_id SET DEFAULT gen_random_uuid()', target_table);
        EXECUTE format('ALTER TABLE %I ALTER COLUMN public_id SET NOT NULL', target_table);

        constraint_name := target_table || '_public_id_key';
        IF NOT EXISTS (
            SELECT 1 FROM pg_constraint
            WHERE conname = constraint_name
              AND connamespace = current_schema()::regnamespace
        ) THEN
            EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I UNIQUE (public_id)', target_table, constraint_name);
        END IF;
    END LOOP;
END $$;