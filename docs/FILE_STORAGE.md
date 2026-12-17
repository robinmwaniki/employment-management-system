# Employee photo and document storage

## Inventory

- Employee profile photos are persisted in the existing `employee_photos` PostgreSQL table. Upload validation checks the JPEG, PNG, or WebP signature and enforces a 2 MiB limit; client filenames and MIME headers are ignored.
- Payslip PDFs are generated in memory for the authenticated employee and returned as private API downloads. They are not written to the container filesystem.
- The Data Integrated logo used in payslips is a classpath resource packaged inside the application image.
- There is no active upload endpoint for company logos or arbitrary employee attachments in this backend.
- The repository's legacy `uploads/` directory contains checked-in image assets; it is not used as a runtime upload destination.

## Storage providers

All employee photo reads and writes use the `PhotoStorage` interface.

| Provider | Configuration | Intended use |
| --- | --- | --- |
| PostgreSQL | `EMS_STORAGE_PROVIDER=database` (default) | Preserves existing `employee_photos` records and is the current production-safe default. |
| Local disk | `EMS_STORAGE_PROVIDER=local`, `EMS_STORAGE_LOCAL_DIRECTORY` | Development or a single host with a mounted durable volume. |
| S3-compatible | `EMS_STORAGE_PROVIDER=s3`, bucket/region/credentials and optional endpoint | Hosted deployments using AWS S3, Cloudflare R2, MinIO, or another S3-compatible private object store. |

Provider selection changes configuration, not application code. S3 credentials use the AWS SDK default credential provider chain (environment credentials, workload/instance role, or configured profile); do not commit keys. For non-AWS S3 services, set `EMS_STORAGE_S3_ENDPOINT` and use the provider's endpoint, region and credentials.

The S3 adapter uses server-side `PutObject` and `GetObject` calls. It never constructs or returns public object URLs and does not set public ACLs. Configure the bucket with block-public-access controls, encryption at rest, TLS-only access, versioning where available, and a least-privilege service identity limited to the employee-photo prefix. Do not enable anonymous reads.

## Existing-data migration: PostgreSQL to S3

The database provider remains the default so existing production photos continue to work without migration. To copy the existing rows to a private S3-compatible bucket:

1. Create a private bucket and a least-privilege service identity. Configure the endpoint, region, bucket and credentials as deployment secrets.
2. Back up PostgreSQL and verify that the backup can be restored to an isolated database.
3. Deploy a candidate with `EMS_STORAGE_PROVIDER=s3` and `EMS_STORAGE_MIGRATE_DATABASE_PHOTOS=true` while keeping the source `employee_photos` table intact.
4. The opt-in migration runner streams legacy rows, uploads each object under a generated `employee-photos/{employeeId}.image` key, reads it back and verifies the bytes and content type. Any failure stops startup; source rows are not deleted.
5. After successful verification, set `EMS_STORAGE_MIGRATE_DATABASE_PHOTOS=false` and run authenticated photo retrieval smoke tests for representative employees.
6. Retain the database backup and original `employee_photos` rows through the agreed observation period. Do not drop the table as part of the initial cutover. A later cleanup requires a separately reviewed migration after a verified restore and explicit approval.

The migration is repeatable: rerunning it overwrites the same generated object key and verifies it again. It does not print employee IDs, file contents, bucket credentials or public links.

## Local disk durability

The local adapter writes generated object names beneath `{EMS_STORAGE_LOCAL_DIRECTORY}/employee-photos` using temporary files and atomic replacement where supported. It validates positive numeric employee IDs and normalizes paths beneath the configured root. The directory must be on a persistent volume for hosted use; container writable layers are not durable and must not be used as the only copy.

## Access control, validation and retention

- Employee identity is derived from the authenticated principal; clients cannot choose the employee ID for self-service photo operations.
- Existing staff/admin photo routes retain their controller authorization rules. The storage layer is not exposed as a public static directory.
- Only supported image signatures are accepted; maximum upload size is 2 MiB. Generated object keys contain no client-controlled filename.
- Photo replacement overwrites the employee's previous object. No automatic purge is configured; employee offboarding/retention deletion must follow the client's approved records-retention policy.
- Payslip ownership checks remain in the API before PDF generation. PDFs are generated in memory and delivered as authenticated downloads.

## Tests and operational limits

- `LocalPhotoStorageTest` verifies persistence, content type, missing objects and invalid identifiers.
- `S3PhotoStorageTest` verifies S3 API writes and reads using a mocked client.
- Existing PostgreSQL-backed employee photo integration tests continue to exercise the default database adapter and authenticated API path.
- A real bucket, provider IAM policy, encryption configuration, network connectivity and production migration must still be verified in a staging environment before switching the live service.
