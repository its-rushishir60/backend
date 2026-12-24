# ClientTrack backend

Needs JDK 25 and MySQL 8. Maven comes with the wrapper.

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

## Tests

- `.\mvnw.cmd test` runs the tests that need no database.
- `.\mvnw.cmd test "-Dtest=*IT"` checks the schema, mappings and login flow against MySQL.
  It reads `application-local.yml` and rolls its changes back.

## Decisions

- Flyway owns the schema; Hibernate only validates it, so the two cannot drift apart silently.
- Totals and status are never stored. `PaymentProgress` is the only place they are calculated.
- Client and payment codes come from the row id, assigned in the same transaction as the insert.
- Financial history is kept: payments are reversed, and attachments and notes are marked removed.
- Auth is a JWT in an HttpOnly, SameSite=Strict cookie. Writes need the `X-Requested-With: ClientTrack` header.
- Logout and password changes retire all tokens. Five failed logins lock that email for 15 minutes.
