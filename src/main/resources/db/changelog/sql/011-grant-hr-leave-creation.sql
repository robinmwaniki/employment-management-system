-- Preserve the HR manager's existing ability to submit leave requests
-- on behalf of employees while aligning the built-in bundle with API policy.
INSERT INTO access_bundle_permissions (bundle_id, permission_code)
SELECT b.id, 'leave.create'
FROM access_bundles b
WHERE b.code = 'HR_OPERATIONS'
  AND NOT EXISTS (
      SELECT 1
      FROM access_bundle_permissions bp
      WHERE bp.bundle_id = b.id
        AND bp.permission_code = 'leave.create'
  );
