-- Backward-compatible public identifiers: keep BIGINT primary keys and foreign
-- keys unchanged, and add an immutable UUID for external resource addressing.

ALTER TABLE departments ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE employees ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE users ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE attendance ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE leave_requests ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE payroll ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE performance_reviews ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE system_logs ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE employee_photos ADD COLUMN IF NOT EXISTS public_id uuid;
ALTER TABLE company_profile ADD COLUMN IF NOT EXISTS public_id uuid;

UPDATE departments SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE employees SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE users SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE announcement SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE attendance SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE leave_requests SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE notifications SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE payroll SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE performance_reviews SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE system_logs SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE employee_photos SET public_id = gen_random_uuid() WHERE public_id IS NULL;
UPDATE company_profile SET public_id = gen_random_uuid() WHERE public_id IS NULL;

ALTER TABLE departments ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE employees ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE users ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE announcement ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE attendance ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE leave_requests ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE notifications ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE payroll ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE performance_reviews ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE system_logs ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE employee_photos ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE company_profile ALTER COLUMN public_id SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_departments_public_id ON departments(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_employees_public_id ON employees(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_public_id ON users(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_announcement_public_id ON announcement(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_attendance_public_id ON attendance(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_leave_requests_public_id ON leave_requests(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_notifications_public_id ON notifications(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_payroll_public_id ON payroll(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_performance_reviews_public_id ON performance_reviews(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_system_logs_public_id ON system_logs(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_employee_photos_public_id ON employee_photos(public_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_company_profile_public_id ON company_profile(public_id);
