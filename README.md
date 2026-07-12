# VaultNote

A secure, JWT-authenticated REST API for private note-taking, built with Spring Boot — with a v2 focus on backend concurrency: a hand-rolled thread-safe LRU cache and asynchronous background processing.

Users sign up, log in, and get a JSON Web Token. Every note is scoped to its owner — no one can view, edit, or delete a note that isn't theirs, enforced at the API level.

This project was built to demonstrate core backend fundamentals — REST API design, database persistence, password security, and token-based authentication — and, in this version, real concurrency: safe shared state under multiple threads, and non-blocking background work.

## Features

- User signup and login
- Passwords hashed with BCrypt (never stored in plain text)
- JWT-based authentication — no server-side sessions
- Full notes CRUD (create, read, update, delete)
- Notes are private: every request is scoped to the logged-in user, verified via their token
- **Custom thread-safe LRU cache** — hand-rolled with a doubly-linked list + HashMap (no Caffeine/Redis), sitting in front of `GET /notes/{id}` to skip the DB on repeat reads, with automatic invalidation on update/delete
- **Async post-processing on note creation** — `POST /notes` returns immediately; a background worker computes word count and keyword-based tags without blocking the request

## Tech Stack

- **Java 21**
- **Spring Boot 4** (Web, Security, Data JPA)
- **PostgreSQL**
- **JWT** via `jjwt`
- **Maven**
- **`java.util.concurrent`** — `ReentrantLock`, `ExecutorService`, `CompletableFuture`

## Getting Started

### Prerequisites

- Java 21+
- Maven (or use the included `mvnw` wrapper — no separate install needed)
- PostgreSQL running locally

### 1. Clone the repo

```
git clone https://github.com/YOUR_USERNAME/vaultnote.git
cd vaultnote
```

### 2. Create the database

```
CREATE DATABASE vaultnote;
```

### 3. Configure environment variables

Create a `.env` file in the project root:

```
DB_USERNAME=your_postgres_username
DB_PASSWORD=your_postgres_password
JWT_SECRET=a_long_random_string_at_least_32_characters
```

`.env` is gitignored — never commit real credentials.

### 4. Run the app

```
./run.sh
```

This loads the environment variables from `.env` and starts the app on `http://localhost:8080`.

## API Reference

### Auth

| Method | Endpoint | Body | Description |
|---|---|---|---|
| POST | `/auth/signup` | `{ "username", "password" }` | Create a new account |
| POST | `/auth/login` | `{ "username", "password" }` | Returns a JWT token |

### Notes

All notes endpoints require an `Authorization: Bearer <token>` header.

| Method | Endpoint | Body | Description |
|---|---|---|---|
| POST | `/notes` | `{ "title", "content" }` | Create a note. Returns immediately; word count and tags are filled in asynchronously |
| GET | `/notes` | — | List your notes |
| GET | `/notes/{id}` | — | Get a single note. Served from cache when available |
| PUT | `/notes/{id}` | `{ "title", "content" }` | Update your note (invalidates the cached entry) |
| DELETE | `/notes/{id}` | — | Delete your note (invalidates the cached entry) |

Each note also includes:

| Field | Type | Description |
|---|---|---|
| `processing` | boolean | `true` until the background worker finishes tagging the note |
| `wordCount` | integer | Word count of the note's content, filled in after processing |
| `tags` | string | Comma-separated keyword-based tags (e.g. `"work,travel"`), filled in after processing |

### Example

```
# Sign up
curl -X POST http://localhost:8080/auth/signup \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"1234"}'

# Log in and get a token
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"1234"}'

# Create a note (replace TOKEN with the value returned above)
curl -X POST http://localhost:8080/notes \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer TOKEN" \
  -d '{"title":"First note","content":"Hello world"}'

# Fetch it — note "processing" may briefly be true, then false once tagged
curl http://localhost:8080/notes/1 \
  -H "Authorization: Bearer TOKEN"
```

## How Auth Works

1. User signs up — their password is hashed with BCrypt before it's stored.
2. User logs in — if the password matches the hash, the server issues a signed JWT containing their username and an expiry time.
3. On every subsequent request, the client sends that token in the `Authorization` header.
4. A security filter verifies the token's signature on each request and identifies the user — no database lookup or password required after login.
5. Every notes endpoint uses that verified identity to filter or restrict data, so users can only ever see or modify their own notes.

## How the LRU Cache Works

- Implemented from scratch (`LRUCache.java`, `Node.java`) using a `HashMap` for O(1) key lookup and a doubly-linked list for O(1) reordering — no third-party caching library.
- Protected by a `ReentrantLock` so concurrent reads/writes from multiple request threads can't corrupt the underlying linked list.
- Wired into `GET /notes/{id}`: a cache hit skips the database entirely; a miss loads from the DB and populates the cache.
- `PUT` and `DELETE` explicitly invalidate the corresponding cache entry so stale data is never served after a write.
- Capacity is configurable via `notecache.capacity` in `application.properties`.
- Covered by unit tests, including a concurrent-access stress test running 20 threads against the cache simultaneously (`LRUCacheTest.java`).

## How Async Post-Processing Works

1. `POST /notes` saves the note immediately (with `processing: true`) and returns without waiting.
2. The word count and keyword-based tags are computed on a background thread pool (`ExecutorService` + `CompletableFuture.runAsync`), completely decoupled from the HTTP request/response cycle.
3. Once processing finishes, the note is updated in the database with `processing: false`, its `wordCount`, and its `tags`, and its cache entry (if any) is invalidated so the next `GET` reflects the finished result.
4. Tagging is a simple keyword match against a fixed dictionary of categories (work, food, fitness, shopping, travel) — not machine learning, just word-list matching, which keeps the logic transparent and fast.

## Project Status

This is v2 of VaultNote, building on a complete base implementation of auth and notes CRUD with a focus on concurrency: a hand-rolled thread-safe cache and asynchronous background processing. Planned future work may include refresh tokens, pagination, note sharing, and further automated test coverage.