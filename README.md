# Objective Platform Assignment
Java 21, Spring Boot 4.1, PostgreSQL 16, React, Docker Compose.

## How to run

```bash
docker compose up --build
```

The backend runs on http://localhost:8080. Database settings are in `.env` (committed intentionally - local values only).

To start from an empty database and after changing the credentials in `.env`:

```
docker compose down -v
```

For SQL access:

```
docker compose exec database psql -U objectiveplatform_user objectiveplatform_db`
```

**Importing a file:** TODO

**Users:** TODO

**Tests:** 

```
cd backend && ./mvnw test
```

## Measurements

TODO: import time, peak memory, and summary / first page / last page response times for Aster Foods, with `spend-full.csv`.

## Database

TODO

## Decisions

TODO: the three most important, what's missing, and what I added.

## At scale

TODO: 200 clients, 2 billion rows, a new file every hour, two backends.

## Food for thought

- Postgres only creates the user from `POSTGRES_USER` / `POSTGRES_PASSWORD` when its volume is empty, so changing them later does nothing until you reset the volume.

## AI tools

I used Claude Code to restate the assignment, profile the CSV files, plan and guide me through the development, explain concepts, review my work and apply small fixes.
I also had it write this README, following my instructions and the structure I asked for, and then reviewed and edited it myself.
