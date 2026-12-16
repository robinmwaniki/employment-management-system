INSERT INTO permissions (code, domain_name, action_name, description) VALUES
('employee.self.update', 'employee', 'self-update', 'Update the signed-in employee profile and photo'),
('leave.self.cancel', 'leave', 'self-cancel', 'Cancel the signed-in employee own leave request'),
('performance.self.read', 'performance', 'self-read', 'View the signed-in employee own performance reviews'),
('notification.self.read', 'notification', 'self-read', 'View notifications belonging to the signed-in employee'),
('notification.self.manage', 'notification', 'self-manage', 'Mark the signed-in employee own notifications as read');

INSERT INTO access_bundle_permissions (bundle_id, permission_code)
SELECT b.id, p.code
FROM access_bundles b
JOIN permissions p ON p.code IN (
    'employee.self.update',
    'leave.self.cancel',
    'performance.self.read',
    'notification.self.read',
    'notification.self.manage'
)
WHERE b.code IN ('ADMINISTRATOR_FULL_ACCESS', 'EMPLOYEE_SELF_SERVICE');

-- Employees need the read-only department catalogue for their own profile context.
INSERT INTO access_bundle_permissions (bundle_id, permission_code)
SELECT b.id, 'department.read'
FROM access_bundles b
WHERE b.code = 'EMPLOYEE_SELF_SERVICE';
