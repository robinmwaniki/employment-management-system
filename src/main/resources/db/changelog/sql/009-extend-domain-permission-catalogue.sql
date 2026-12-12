INSERT INTO permissions (code, domain_name, action_name, description) VALUES
('performance.read', 'performance', 'read', 'View performance reviews'),
('performance.create', 'performance', 'create', 'Create performance reviews'),
('performance.update', 'performance', 'update', 'Update performance reviews'),
('performance.delete', 'performance', 'delete', 'Delete performance reviews'),
('notification.read', 'notification', 'read', 'View notifications available to the signed-in user'),
('notification.manage', 'notification', 'manage', 'Mark notifications as read'),
('announcement.read', 'announcement', 'read', 'View company announcements'),
('announcement.manage', 'announcement', 'manage', 'Create, update and delete company announcements'),
('audit.read', 'audit', 'read', 'View security and system audit logs');

INSERT INTO access_bundle_permissions (bundle_id, permission_code)
SELECT b.id, p.code
FROM access_bundles b
JOIN permissions p ON p.code IN (
    'performance.read', 'performance.create', 'performance.update', 'performance.delete',
    'notification.read', 'notification.manage',
    'announcement.read', 'announcement.manage', 'audit.read'
)
WHERE b.code = 'ADMINISTRATOR_FULL_ACCESS';

INSERT INTO access_bundle_permissions (bundle_id, permission_code)
SELECT b.id, p.code
FROM access_bundles b
JOIN permissions p ON p.code IN (
    'performance.read', 'performance.create', 'performance.update',
    'notification.read', 'notification.manage',
    'announcement.read', 'announcement.manage'
)
WHERE b.code = 'HR_OPERATIONS';

INSERT INTO access_bundle_permissions (bundle_id, permission_code)
SELECT b.id, p.code
FROM access_bundles b
JOIN permissions p ON p.code = 'announcement.read'
WHERE b.code = 'EMPLOYEE_SELF_SERVICE';
