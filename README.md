# Objective Platform Assignment
Java 21, Spring Boot 4.1, PostgreSQL 16, Angular 22, Docker Compose.

## How to run

```bash
docker compose up --build
```

Open **http://localhost:4200** and log in with one of the users below. The database starts empty, so Explore shows "No data yet" until `admin` imports a file.

The backend also runs on http://localhost:8080, for `curl`. Database settings are in `.env` (committed intentionally - local values only).

To start from an empty database and after changing the credentials in `.env`:

```
docker compose down -v
```

For SQL access:

```
docker compose exec database psql -U objectiveplatform_user objectiveplatform_db
```

**Users:** every `/api` call needs a login (HTTP Basic). These are test users, so their passwords are here on purpose:

| User | Password | Sees | May upload |
|---|---|---|---|
| `admin` | `adminpassword` | Every client | Yes |
| `Anna` | `annapassword` | Aster Foods, Cobalt Bank | No |
| `Ben` | `benpassword` | Bluebird Telecom | No |

**Importing a file in the browser:** log in as `admin`, open **Imports**, choose the CSV file and click *Import*. The import runs in the background, and the list follows its progress by itself.

**Importing a file with `curl`:** the answer is the import's id (`202 Accepted`):

```bash
curl -u admin:adminpassword -F file=@data/spend-full.csv http://localhost:8080/api/imports
```

Follow one import (status `RUNNING`, `DONE` or `FAILED`, and progress in percent), or list the last 10:

```bash
curl -u admin:adminpassword http://localhost:8080/api/imports/1
```

```bash
curl -u admin:adminpassword http://localhost:8080/api/imports
```

**Backend tests:**

```
cd backend && ./mvnw test
```

Needs Docker and JDK 21+ (some tests start a real PostgreSQL with Testcontainers). The check against the assignment's official numbers only runs when the data files are in `data/`, otherwise it is skipped. 

The full-file test takes minutes, so it is skipped unless asked for:

```
cd backend && ./mvnw test -DfullImport=true
```

**Frontend tests:**

```
cd frontend && npm ci && npm test -- --watch=false
```

Needs Node 24.15+. No Docker or backend: the tests use a fake backend.

**Frontend dev server**, which reloads on every change. It uses port 4200 too, so start only the database and the backend in Docker:

```
docker compose up --build database backend
```

```
cd frontend && npm ci && npm start
```

If the frontend container is already running, stop it first with `docker compose stop frontend`.

## Measurements

**Import of `spend-full.csv`** (5M lines, 330 MB), uploaded with `curl` to the backend in Docker (512 MB limit, no swap), on my laptop:

| | Time | Highest memory (`docker stats`) |
|---|---|---|
| Into an empty table | **3 min 23 s** | **~237 MiB** of 512 MiB |
| Again, over the same data (every row is an update) | 4 min 05 s | ~237 MiB of 512 MiB |

- Memory stays flat (about 220–237 MiB) for the whole import: the file is streamed and at most 1,000 rows are in memory at once.
- Re-importing is slower because every row hits `ON CONFLICT DO UPDATE`, which writes a new version of the row. It's the worst case, and still under 5 minutes.
- The upload itself takes a few seconds; the time above is `finished_at − started_at` of the import.

**Reading Aster Foods** (2,002,613 rows, the biggest client), all dates and channels, timed with `curl -w '%{time_total}'` against the backend in Docker, logged in as Anna, 5 runs each:

| Request | Time |
|---|---|
| Summary (`/api/spend/summary`: totals, 36 months, 432 month × channel rows) | **0.64–0.70 s** |
| First page of rows (`page=0`, 50 rows) | **0.24–0.29 s** |
| Last page of rows (`page=40052`, 13 rows) | **1.0–2.1 s** |
| Options (`/api/options`), Anna's two clients | 0.95–1.0 s |

- **The login costs about 0.07 s of every request.** HTTP Basic sends the password each time, and BCrypt is slow on purpose. Measured with a call that does almost nothing else: 0.076 s, against 0.005 s for the public health check.
- **No extra index was needed.** The summary is one `GROUP BY` month and channel over the client's rows; the first page walks the primary key index `(client, spend_date, channel, campaign)` and stops after 50 rows (0.26 ms in `EXPLAIN ANALYZE`).
- **The first page is mostly the `count(*)`** for the total number of pages (~0.2 s on its own); without it the page took 0.008 s.
- **The last page is slow because of `OFFSET`:** Postgres reads all 2M rows of the client, sorts them (on disk, ~38 MB per worker) and throws away the first 2,002,600. It's under 3 s, so it stays. The fix would be keyset pagination ("the 50 rows after this one"), which is equally fast on every page but can't jump to page N.
- Totals checked against a direct `SUM` in Postgres: spend 5,006,304,596.38, impressions 479,780,870,463, CPM 10.43.

## Database

Two tables, created by Flyway migrations when the backend starts.

**`t_spend`** (`V1__SPEND_TABLE.sql`): one row per client, day, channel and campaign.

- **Primary key `(client, spend_date, channel, campaign)`**: the natural key of the data. It makes "last one wins" a single statement, `INSERT … ON CONFLICT … DO UPDATE`: a later line, in the same file or a later import, overwrites spend and impressions. Importing the same file twice gives the same table.
- **`NUMERIC(12,2)` for spend**, so money stays exact (no floating point). **`BIGINT` for impressions**: totals get large (Aster Foods alone has about 4.8 × 10¹¹), so they're `long` all the way through.
- **`CHECK` constraints** so spend and impressions can't be negative. The import already rejects these rows; this is a second line of defence.
- **Rows are written in batches of 1,000**, and the whole import runs in **one transaction**, so a file that fails halfway leaves nothing behind.
- **One import at a time:** the import takes a Postgres advisory lock (`pg_try_advisory_xact_lock`) at the start of its transaction. A second import gets `false` and is refused at once instead of waiting. The lock lives in the database, so it also holds with two copies of the backend, and it's released automatically at commit or rollback.
- **No extra indexes**, only the primary key's. Measured with the full file, the summary and the pages are fast enough without them (see Measurements), and every extra index would also slow down the import.

**`t_spend_import`** (`V2__SPEND_IMPORT_TABLE.sql`): one row per import: file name, status (`RUNNING`, then `DONE` or `FAILED`), progress in percent, the three counters (rows read, valid, invalid), the error message if it failed, and when it started and finished. The frontend reads it to show the last 10 imports.

## How the import runs

- The upload request only creates the import row and returns. The import itself runs on a **background thread** (`@Async`).
- **Progress = bytes read / file size**, because the number of rows isn't known without reading the file twice. It's saved after each batch of 1,000 rows, only when the percent changes (about 100 updates per import).
- Progress is saved in **its own small transaction** (`REQUIRES_NEW`). Otherwise it would sit inside the import's transaction and nobody would see it until the end.
- When the import finishes, the row becomes `DONE` with the counters. If it fails, the row becomes `FAILED` with the error, and the data is rolled back as described above.
- **A second upload while one is running** is accepted (`202`), but that import ends `FAILED` with "Another import is already running". It's refused, not queued.
- **If the backend restarts during an import**, the database rolls the import back. When the backend starts again, any import still `RUNNING` is marked `FAILED` ("Interrupted by a restart"), so it doesn't stay `RUNNING` forever.

## API

All read endpoints filter the same way: `client` is required (missing or blank → `400`); `from` and `to` are optional ISO dates (`2024-03-01`), **inclusive**, and `from` after `to` → `400`; `channel` can be repeated (`&channel=TV&channel=Radio`), none means all channels.

```bash
curl -u Anna:annapassword http://localhost:8080/api/auth/me
```
Who is logged in, and whether they are an admin: `{"username":"Anna","isAdmin":false}`. The login page uses it to check a password.

```bash
curl -u Anna:annapassword http://localhost:8080/api/options
```
The clients, the channels, and the first and last date: everything the filters need, for the logged-in user's clients only.

```bash
curl -u Anna:annapassword 'http://localhost:8080/api/spend/summary?client=Aster%20Foods&from=2024-01-01&to=2024-12-31&channel=TV'
```
`spendTotals`, `spendMonths` (months as `2024-03`, for the chart) and `spendMonthChannels` (for the table), each with spend, impressions and CPM.

```bash
curl -u Anna:annapassword 'http://localhost:8080/api/spend?client=Aster%20Foods&page=0&size=50'
```
One page of rows, sorted by date, channel and campaign, each with its CPM, plus `page`, `size`, `totalSize` (rows matching the filter) and `totalPages`. `page` starts at 0 (default 0), `size` goes from 1 to 500 (default 50); anything outside these limits → `400`. A page past the end is empty. Clicking a month on the screen is the same call with `from`/`to` set to that month.

**CPM** = total spend × 1000 ÷ total impressions, rounded half-up to 2 decimals. It's always computed from the **sums**, never by averaging or adding up other CPMs. With 0 impressions (Print and Cinema always have 0) it's **`null`**: there's nothing to divide by, and `0` would wrongly say "free".

## Access

- **No login or a wrong password → `401`. A client you may not see → `403`**, checked before any query runs. Only `/actuator/health` is public.
- **`/api/options` is filtered too:** clients, channels and dates come only from the user's own clients. Otherwise Anna could read the names of the company's other clients.
- **The rule lives in one class, `ClientAccess`.** The rows and the summary ask it for a yes or no (`@PreAuthorize`), the options ask it for the user's list. A user missing from it sees nothing. `admin` has no list, so clients in future files are included.
- **Only `admin` may upload; everyone logged in may follow the imports.** This is my choice, the assignment doesn't say. Every file holds all clients, so an upload by Anna would change Ben's numbers. An import only shows its file name, status, progress and totals for the whole file, nothing per client.
- **Passwords are hashed with BCrypt**, and there are no sessions: every request carries its login, so any copy of the backend can answer it.
- **HTTP Basic sends the password readable by anyone on the network**, so outside a laptop this needs HTTPS.

## Frontend

Two screens, **Explore** and **Imports**, behind a login page. In Docker, nginx serves the built Angular files and forwards `/api` to the backend; the dev server does the same with `proxy.conf.json`. The browser only sees one address, so no CORS settings are needed.

- **The URL holds the filters**, the chosen month and the page: `/explore?client=Aster%20Foods&channel=TV&month=2024-03&page=2`. A click only changes the URL, and the URL loads the data. That's why the Back button, a refresh and a shared link all work.
- **Quick clicks and a slow server:** the data is loaded with Angular's `httpResource`. When a filter changes, it cancels the request that is still running, so an old answer can never appear under a new client.
- **Clicking a month only changes the rows.** The totals, the chart and the table per month and channel keep the whole period, so another month can be clicked right after.
- **Pages start at 1** on the screen and in the URL, and at 0 in the API.
- **Imports asks for the list again every second** while an import is running, and stops when none is.
- **Every part shows its own state:** loading, an error with a *Reload* button, no data, or the data.
- **The login is kept in `sessionStorage`:** it survives a refresh and is gone when the tab is closed. The trade-off is that any JavaScript on the page can read it.
- **Hiding the upload from Anna and Ben is only for comfort.** The backend is what refuses it, with `403`.

## Decisions

**The three most important:**

1. **Duplicates are handled by the database.** The same row can appear twice in a file, or again in a later file, and the last one has to win. I made client, date, channel and campaign the primary key, so when a row already exists, Postgres just overwrites it (`INSERT … ON CONFLICT DO UPDATE`). I could have removed the duplicates in Java first, but that means keeping millions of keys in memory with only 512 MB, and I would still have to deal with rows from earlier imports.
2. **An import is all or nothing, and only one runs at a time.** The whole file goes into one transaction, so nobody ever sees half an import, and if something fails the data stays as it was. To stop two imports from running together I use a lock in Postgres. A lock in Java only exists inside one running backend, so with two backends both could import at the same time. For now a second upload is simply refused, and has to be sent again when the first one is done.
3. **Who can see which client is decided in one place.** The rows, the summary and the filter options all ask the same class, `ClientAccess`, so there is only one place to read, test and change. A user who isn't listed there sees nothing. The thing to remember is that a new endpoint is only protected if it asks `ClientAccess` too.

**What is missing:**

- **A queue for uploads.** A second upload during an import is refused, it doesn't wait.
- **A proper login mechanism.** The three users are in the code and use HTTP Basic, which the assignment allows. But the browser keeps the password in `sessionStorage` and sends it with every request. A real application would have users in the database and a short-lived token (JWT) in an `HttpOnly` cookie, with CSRF protection.
- **A way to stop an import.** After uploading the wrong file, you have to wait until it finishes or restart the backend.

**What I added:**

- A login page, and `/api/auth/me` endpoint to check the login.
- Only `admin` may upload, because every file holds all clients.
- `/api/options` only shows the user's own clients.
- Imports interrupted by a restart are marked `FAILED`.
- A maximum page `size` of 500, so one request can't load millions of rows.

## At scale

With 200 clients and 2 billion rows, I think the Explore page would break first. When `admin` opens it, the backend goes through the whole table just to fill the filters. I would keep a small table with the totals per client, day and channel, and use it for the filters and the summary.

Imports would be next. With a new file every hour, sooner or later one arrives while another is still running, and today it would be refused. I would add a queue, so it waits for its turn instead.

A second backend would mostly work, because the import lock is in the database. The problem is that when a backend starts, it marks all running imports as failed, even if the other one is still working on them. I would need to save which backend is running each import.

## Food for thought

- Postgres only creates the user from `POSTGRES_USER` / `POSTGRES_PASSWORD` when its volume is empty, so changing them later does nothing until you reset the volume.
- `@Transactional` only rolls back on unchecked exceptions by default. The import reads a file and can throw `IOException` (a checked exception), which would commit the batches already written. That's why it uses `@Transactional(rollbackFor = Exception.class)`.
- A write made inside an open transaction is invisible to everyone else until commit, and that includes progress updates. That's why `updateProgress` uses `REQUIRES_NEW`.
- `@Async` and `@Transactional` only work when the method is called from **another** bean: Spring adds them through a proxy, and a call inside the same class skips it. That's why the background job is its own class (`ImportJob`).
- Spring already writes an upload to a temp file of its own, but it **deletes that file when the request ends**. The request returns `202` straight away while the import keeps reading for minutes, so it would lose its file halfway. That's why the controller first copies the upload to a temp file we own (`transferTo`), and the import deletes it when it's done.
- A crash kills an import without warning: the database rolls its data back, but its row would stay `RUNNING` forever, since nobody is left to write `FAILED`. An import only lives in the backend's memory, so right after a start any `RUNNING` row must be a leftover. The cleanup runs on Spring's `ApplicationReadyEvent` (`@EventListener`), the last startup event, when the migrations and every bean are ready.
- A `401` normally carries the header `WWW-Authenticate: Basic`, which makes the browser open its own login window on top of our login page. That's why the backend answers with a plain `401`, without that header. `curl -u` still works, because it sends the login without being asked.
- nginx refuses any upload above 1 MB by default (`413`), so the 330 MB file would never reach the backend. It also stores the whole upload before passing it on. That's why `nginx.conf` sets `client_max_body_size 500m` and `proxy_request_buffering off`.

## AI tools

I used Claude Code to restate the assignment, profile the CSV files, plan and guide me through the development, explain concepts, review my work, apply small fixes and write unit tests efficiently.
I also had it write this README, following my instructions and the structure I asked for, and then reviewed and edited it myself.
