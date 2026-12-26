# PostgreSQL Database Setup

This backend talks to PostgreSQL through Spring Data JPA / Hibernate.
Connection settings are never stored in Git; they are supplied through
environment variables (see `.env.example`).

| Variable      | Purpose                    | Default |
|---------------|----------------------------|---------|
| `DB_URL`      | JDBC connection string     | `jdbc:postgresql://localhost:5432/contact_management` |
| `DB_USERNAME` | PostgreSQL login           | `postgres` |
| `DB_PASSWORD` | PostgreSQL login password  | *(empty)* |
| `JWT_SECRET`  | JWT signing secret (**required, no default**) | *(none - startup fails if blank)* |
| `JWT_EXPIRATION_MS` | JWT lifetime in milliseconds | `3600000` |

## 1. Create the database in pgAdmin

1. Open **pgAdmin** and connect to your local server (usually
   `localhost:5432`, user `postgres`).
2. In the browser tree, right-click **Databases** and choose
   **Create > Database...**.
3. Enter `contact_management` as the **Database** name and click **Save**.
4. Confirm `contact_management` appears under **Databases**.

Equivalent SQL, if you prefer the **Query Tool**:

```sql
CREATE DATABASE contact_management
    WITH ENCODING 'UTF8';
```

## 2. (Optional) Create a dedicated application user

Using the `postgres` superuser is fine for local development. For a separate
login, open the **Query Tool** and run:

```sql
CREATE ROLE cms_user WITH LOGIN PASSWORD 'change-me';
GRANT ALL PRIVILEGES ON DATABASE contact_management TO cms_user;
```

On PostgreSQL 15 and later, `GRANT ALL PRIVILEGES ON DATABASE` does not let the
role create tables in the `public` schema. Run the following while connected to
`contact_management`:

```sql
GRANT ALL ON SCHEMA public TO cms_user;
```

If `DB_URL` selects a different schema, replace `public` with that schema's
name (and create the schema and grant it in the same way).

`GRANT ALL ON SCHEMA public` does not make `cms_user` the owner of tables
created by another role (for example `postgres`), and it does not grant
privileges on existing tables. With `spring.jpa.hibernate.ddl-auto=update`,
Hibernate can only add new columns (such as `users.token_version`) to tables
owned by the application user, and a failed schema update does not stop
startup. If existing ContactManager tables have a different owner, run the
migration as that owner and grant `cms_user` access only to those tables.
Replace `<schema>` with the schema that holds the application's tables
(default `public`; if `DB_URL` selects another schema, use that schema's name).
Qualifying each name ensures the statements target the application schema
regardless of the operator session's `search_path`:

```sql
ALTER TABLE <schema>.users ADD COLUMN IF NOT EXISTS token_version integer;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
    <schema>.users, <schema>.contacts, <schema>.contact_emails, <schema>.contact_phones
    TO cms_user;
```

If the tables use separate ID sequences (`users_id_seq`, `contacts_id_seq`,
`contact_emails_id_seq`, `contact_phones_id_seq`), also grant:

```sql
GRANT USAGE, SELECT ON SEQUENCE
    <schema>.users_id_seq, <schema>.contacts_id_seq,
    <schema>.contact_emails_id_seq, <schema>.contact_phones_id_seq
    TO cms_user;
```

Alternatively, transfer ownership of those tables and sequences to `cms_user`
before starting the backend.

Then use `cms_user` for `DB_USERNAME` and `change-me` for `DB_PASSWORD`.

## 3. Provide the credentials as environment variables

PowerShell (current session):

```powershell
$env:DB_URL      = "jdbc:postgresql://localhost:5432/contact_management"
$env:DB_USERNAME = "cms_user"
$env:DB_PASSWORD = "change-me"
# Required: the backend refuses to start without a JWT secret.
$env:JWT_SECRET  = "<a long random secret>"
```

Or use the `postgres` superuser instead by setting `DB_USERNAME=postgres` and
the matching password.

Do not commit these values. `.env` is ignored by `.gitignore`; only
`.env.example` with placeholders is tracked.

## 4. Verify the connection with the Spring Boot application

`JWT_SECRET` has no default, so set it before starting the backend (Spring
creates `JwtService` during startup and fails if the secret is blank):

```powershell
$env:JWT_SECRET = "<a long random secret>"
cd backend
.\mvnw.cmd spring-boot:run
```

Successful startup means Hibernate connected and schema management ran (the log
no longer shows a datasource/Hikari connection error). You can also check:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

`/actuator/health` only verifies the datasource connection, not that mapped
columns exist. After upgrading an existing database, confirm schema updates ran
(see the Schema management section). Replace `<schema>` with the schema that
contains the application's `users` table (default `public`; if `DB_URL` selects
another schema, use that schema's name):

```sql
SELECT table_schema, column_name FROM information_schema.columns
WHERE table_schema = '<schema>'
  AND table_name = 'users'
  AND column_name = 'token_version';
```

Use the `dev` profile only when you need to debug the generated SQL:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

The `dev` profile (see `application-dev.yml`) enables `show-sql` and
`org.hibernate.SQL` logging (formatted SQL) and sets `com.contactmanager` to
`DEBUG`; bind-parameter logging remains disabled. SQL logging stays off by
default.

## Schema management

`spring.jpa.hibernate.ddl-auto` is set to `update` for the development
environment: Hibernate adds missing tables/columns without dropping existing
data. Do not use `create` or `create-drop` against a shared database. Hibernate
can only alter tables owned by the application database role; see section 2 for
the `users.token_version` migration on existing databases.

## Notes

- Default port is `5432`. If your instance uses another port, change it in
  `DB_URL`.
- `pgAdmin` manages PostgreSQL only; it is the correct tool for this project.
