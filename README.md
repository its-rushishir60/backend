# ClientTrack backend

Needs JDK 25. Local development uses MySQL 8; production uses PostgreSQL. Maven comes with the wrapper.

## First-time setup (PowerShell, from this folder)

1. Edit the password in `db/setup.sql`, then run it as the MySQL root user:
   `Get-Content db\setup.sql | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p`
2. Copy `application-local.example.yml` to `application-local.yml`. Put the same database password in it,
   a random JWT secret (32+ characters) and the email and password (12+ characters) for your admin.
   The admin is created on first start; you can then remove `app.admin.password` from the file.
3. Set `$env:JAVA_HOME` to your JDK 25 folder if it is not set.
4. Start: `.\mvnw.cmd spring-boot:run`

Tables are created by Flyway on first start. The API listens on `http://127.0.0.1:8080`
and every endpoint except login and logout needs the signed-in cookie.
Then start the web app: see `../frontend/README.md`.

## Deploy on Render

The Docker image runs with the `prod` profile (`application-prod.yml`): PostgreSQL, a secure cookie,
and no fallback database login or JWT secret.

1. Create a PostgreSQL database in the same region as the web service. The free one expires after
   30 days, so use a paid one for real records.
2. Create a Web Service from this repository with the runtime set to Docker.
3. Add these environment variables:

   | Variable | Value |
   | --- | --- |
   | `DB_URL` | `jdbc:postgresql://HOST:5432/DATABASE`, from the internal connection details |
   | `DB_USERNAME`, `DB_PASSWORD` | the database login |
   | `JWT_SECRET` | 32+ random characters |
   | `ADMIN_EMAIL`, `ADMIN_PASSWORD` | your first admin; password of 12+ characters |

4. Add a persistent disk mounted at `/app/uploads` (paid plan). Without it, uploaded files are lost
   on each redeploy or restart. After adding it, upload a test file to check the disk is writable.
5. If the web app is deployed too, set its `BACKEND_URL` to this service's URL and rebuild it.

## Tests

- `.\mvnw.cmd test` runs the tests that need no database.
- `.\mvnw.cmd test "-Dtest=*IT"` checks the schema, mappings and login flow against MySQL.
  It reads `application-local.yml` and rolls its changes back.
- Before a release, run them on PostgreSQL too: set `$env:DB_URL`, `$env:DB_USERNAME` and `$env:DB_PASSWORD`
  to an empty test database and run the same command. Settings in `application-local.yml` take priority,
  so move that file aside first.

## Decisions

- Flyway owns the schema; Hibernate only validates it, so the two cannot drift apart silently.
- Every schema change needs a migration in both `db/migration/mysql` and `db/migration/postgresql`.
- Totals and status are never stored. `PaymentProgress` is the only place they are calculated.
- Client and payment codes come from the row id, assigned in the same transaction as the insert.
- Financial history is kept: payments are reversed, and attachments and notes are marked removed.
- Auth is a JWT in an HttpOnly, SameSite=Strict cookie. Writes need the `X-Requested-With: ClientTrack` header.
- Logout and password changes retire all tokens. Five failed logins lock that email for 15 minutes.
