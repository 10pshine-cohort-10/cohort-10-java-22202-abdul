# CSV contact import and export

Both endpoints require a Bearer token and only ever touch the authenticated
user's contacts.

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/api/contacts/export` | Download all contacts as `text/csv` |
| POST | `/api/contacts/import` | Upload a CSV file (`multipart/form-data`, field `file`) |

## CSV format

```
firstName,lastName,title,emails,phones
Jane,Doe,Manager,work:jane@work.com;home:jane@home.com,mobile:9876543210
```

- Header must be exactly the five columns above (case-insensitive).
- `emails` and `phones` hold `label:value` entries separated by `;`.
- Inside entries, backslash escapes `\`, `;` and `:`.
- Empty email/phone cells are allowed; title may be empty.
- Fields are validated with the same rules as the JSON API (required names,
  email format, 7-20 digit phones, 20 entries per contact, etc.).
- Exported cells containing `,`, `"` or line breaks are quoted per RFC 4180.
  Labels/values containing `:`, `;` or `\` are backslash-escaped.

## Limits

| Limit | Value |
|-------|-------|
| Maximum file size | 1 MB |
| Maximum contact rows | 1000 (blank rows count toward the limit) |
| Emails / phones per contact | 20 (same as the API) |
| Error messages returned | first 20 invalid rows |

Files larger than the servlet limit return `413 Payload Too Large`. Invalid
type, extension, header, or encoding return `400 Bad Request`. Missing/invalid
authentication returns `401 Unauthorized`.

Export includes every contact the user owns and has no row or size cap, while
import accepts at most 1,000 rows and 1 MB. A large export may therefore need
to be split into smaller CSV files before it can be imported. Export generates
the CSV page by page into a temporary file and streams it only once generation
succeeds, so memory use stays bounded. A failure while generating the file
still returns a structured JSON error instead of a partial download; once
transfer of the staged file to the client has begun, a transfer failure can
only abort the response. Pages are traversed by an immutable contact-ID
cursor, so concurrent renames cannot cause contacts to be skipped or
duplicated. Each page is read in a repeatable-read transaction so a contact's
fields and its email/phone entries come from one consistent snapshot and cannot
mix values from different concurrent updates. Export staging uses the system
temporary directory; at most 4 exports run at once per backend instance by
default (`app.csv.max-concurrent-exports`), shared across all users, and
additional requests return `429 Too Many Requests` with a JSON error. One
account can temporarily occupy all of the instance's export slots.

## Import response

```json
{
  "imported": 42,
  "failed": 2,
  "errors": [
    "Row 7: email must be a valid address",
    "Row 19: firstName is required"
  ]
}
```

Import happens in two stages:

- **Whole-file checks** reject the entire request with `400` and save nothing:
  file type/extension/size, UTF-8 decoding, CSV syntax (for example a quoting
  error such as `"Jane"x`), the header row, and the 1,000-row limit are
  validated during parsing. A valid row followed by malformed CSV syntax still
  fails the whole file; no rows are saved and no import result is returned.
- **Row checks** are reported in the response while valid rows are saved: each
  row is converted to a contact and validated with the same rules as the JSON
  API. Invalid rows are skipped and counted in `failed`, with up to 20 messages
  in `errors`.

Each valid row is saved before the next row is validated. If an unexpected
failure interrupts processing after some rows were saved, the response may not
be returned; check for partial imports before retrying, since resubmitting the
file creates new contacts for rows that were already imported. Every imported
contact is owned by the authenticated user.

## Security

- Uploaded content is never trusted; the upload is parsed within the 1 MB and
  1,000-row limits, and each row is validated before that row is saved.
- **Formula injection:** exported cells starting with `=`, `+`, `-`, `@`, tab,
  carriage return or newline are prefixed with `'`. Exported cells starting
  with a literal `'` are also prefixed with an extra `'` so the original
  apostrophe is preserved. Import removes the guard/escape before validation,
  so exported values like `=Alice` and `'=Alice` round-trip correctly.
- **Manually prepared imports:** to store a literal formula-like value, prefix
  it with `'` yourself (`'=Alice` stores `=Alice`). To keep a literal leading
  apostrophe, double it (`''=Alice` stores `'=Alice`). Without the guard,
  a leading `'` followed by a formula trigger or another `'` is removed on
  import.
- File extensions and content types are checked; only CSV-like uploads are
  accepted.
- Passwords, tokens and file contents are not logged.

## Examples

Export (PowerShell):

```powershell
$env:TOKEN = "<jwt>"
Invoke-WebRequest `
  -Uri http://localhost:8080/api/contacts/export `
  -Headers @{ Authorization = "Bearer $env:TOKEN" } `
  -OutFile contacts.csv
```

Import (curl):

```powershell
curl.exe -X POST http://localhost:8080/api/contacts/import `
  -H "Authorization: Bearer $env:TOKEN" `
  -F "file=@contacts.csv;type=text/csv"
```
