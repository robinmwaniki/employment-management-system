# Gmail SMTP setup for EMS

EMS sends its existing email notifications through Spring Boot's JavaMailSender. The default SMTP host and port are already configured for Gmail:

- Host: smtp.gmail.com
- Port: 587
- Transport security: SMTP authentication with STARTTLS
- Sender address: the configured MAIL_USERNAME

## 1. Create a Google App Password

1. Use a dedicated company Gmail or Google Workspace mailbox for EMS notifications.
2. Enable 2-Step Verification on that Google account.
3. Open the Google Account App Passwords page: https://myaccount.google.com/apppasswords
4. Create an app password for EMS and copy the generated password.
5. Use the app password, not the normal Google account password.

App Passwords may be unavailable for some account types or security configurations. If Google Workspace policy blocks them, use an administrator-approved SMTP relay instead.

## 2. Configure environment variables

Set these variables in the backend runtime (for example, Render's service environment):

| Variable | Value |
| --- | --- |
| MAIL_HOST | smtp.gmail.com |
| MAIL_PORT | 587 |
| MAIL_USERNAME | Full Gmail address used as the sender |
| MAIL_PASSWORD | Google App Password |

Do not add the real address/password to source control, frontend variables, issue comments, screenshots or application logs. Store them only as backend environment secrets. Do not add quotes or spaces around the App Password unless the provider explicitly requires them.

For local development, place the values in an untracked .env file consumed by the local runtime. Keep .env out of Git.

## 3. Verify delivery

After setting the variables and restarting the backend:

1. Trigger an existing notification flow, such as submitting a leave request or approving/rejecting one.
2. Check the recipient inbox and spam folder.
3. If no email arrives, verify the mailbox's App Password status and the backend's SMTP connectivity.
4. Never expose SMTP credentials while sharing logs or troubleshooting output.

When MAIL_USERNAME is empty, EMS intentionally skips sending. If SMTP delivery fails, the email service logs a generic failure and does not roll back the HR operation. Notifications are currently best-effort and are not a durable queued delivery system.

## Existing notification coverage

The current backend calls the email service for leave-request submission and leave decisions, as well as payroll events. This setup enables those existing flows; it does not imply that every EMS event or every user communication channel sends email.
