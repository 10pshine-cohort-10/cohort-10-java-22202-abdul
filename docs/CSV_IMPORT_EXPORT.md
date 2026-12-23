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
| Maximum contact rows | 1000 |
| Emails / phones per contact | 20 (same as the API) |
| Error messages returned | first 20 invalid rows |

Files larger than the servlet limit return `413 Payload Too Large`. Invalid
type, extension, header, or encoding return `400 Bad Request`. Missing/invalid
authentication returns `401 Unauthorized`.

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

Rows are independent: invalid rows are reported and skipped while valid rows
are saved. Every imported contact is owned by the authenticated user.

## Security

- Uploaded content is never trusted; the whole file is parsed and every row is
  validated before saving.
- **Formula injection:** exported cells starting with `=`, `+`, `-`, `@`, tab or
  carriage return are prefixed with `'`. Import removes that guard before
  validation, so values starting with `+` (phone numbers) round-trip correctly.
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
