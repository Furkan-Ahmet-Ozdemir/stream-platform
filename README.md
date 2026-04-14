# Stream Platform

A microservices-based video streaming platform.

## Architecture

```
                    ┌──────────────┐
                    │  API Gateway │ :8080
                    │  JWT + Rate  │
                    │  Limiting    │
                    └──────┬───────┘
                           │
         ┌─────────────────┼─────────────────┐
         │                 │                  │
┌────────▼────────┐ ┌──────▼───────┐ ┌───────▼──────────┐
│  User Service   │ │ Catalog Svc  │ │  Movie Service   │
│  (Spring Boot)  │ │ (Spring Boot)│ │  (Go / gRPC)     │
│  :8081          │ │ :8082        │ │  :50051           │
└────────┬────────┘ └──────┬───────┘ └───────┬──────────┘
         │                 │                  │
         │           ┌─────▼─────┐    ┌───────▼──────────┐
         │           │  Kafka    │    │   MinIO (S3)     │
         │           │  :9092    │    │   :9000 / :9001  │
         │           └───────────┘    └──────────────────┘
         │                 │
┌────────▼─────────────────▼───┐     ┌───────────────────┐
│       PostgreSQL :5432       │     │   Redis :6379     │
│  userdb | catalogdb | moviedb│     └───────────────────┘
└──────────────────────────────┘
```

## Modules

| Module | Language | Port | Description |
|--------|----------|------|-------------|
| **common** | Java 21 | - | Shared entities, repositories and services (audit) |
| **user-service** | Java 21 | 8081 | User management, JWT auth (access + refresh tokens), RBAC, brute-force protection |
| **catalog-service** | Java 21 | 8082 | Movie CRUD, categories, ratings, watch history, watchlist |
| **api-gateway** | Java 21 | 8080 | REST proxy, JWT pre-validation, rate limiting, security headers, CORS |
| **movie-service** | Go 1.23 | 50051 | Video upload, parallel FFmpeg transcoding, HLS streaming, thumbnails, subtitles |

## Tech Stack

- **Java 21** + Spring Boot 4.0.5
- **Go 1.23** + gRPC + Protocol Buffers
- **Database:** PostgreSQL 17, JPA/Hibernate
- **Authentication:** JWT (jjwt 0.12.6), access + refresh tokens
- **Security:** Spring Security, BCrypt, rate limiting, account lockout
- **Object Storage:** MinIO (S3-compatible)
- **Video Processing:** FFmpeg (360p, 480p, 720p, 1080p, 4K), parallel transcoding
- **Messaging:** Apache Kafka (event-driven architecture)
- **Caching:** Redis 7
- **Containerization:** Docker, Docker Compose

## Prerequisites

- Java 21+
- Maven 3.9+
- Go 1.23+ (for movie-service)
- Docker & Docker Compose
- FFmpeg (for running movie-service locally)
- protoc + protoc-gen-go + protoc-gen-go-grpc (for proto generation)

## Quick Start

### With Docker Compose (Recommended)

```bash
docker compose up --build
```

This starts all services:
- API Gateway: http://localhost:8080
- User Service: http://localhost:8081
- Catalog Service: http://localhost:8082
- Movie Service (gRPC): localhost:50051
- MinIO Console: http://localhost:9001 (minioadmin/minioadmin)
- Kafka: localhost:9092
- Redis: localhost:6379

### Local Development

```bash
# Build Java services
./mvnw clean install

# User Service
cd user-service && ../mvnw spring-boot:run

# Catalog Service
cd catalog-service && ../mvnw spring-boot:run

# API Gateway
cd api-gateway && ../mvnw spring-boot:run

# Movie Service (generate proto first)
cd movie-service && make build && go run cmd/server/main.go
```

## API Endpoints

All REST endpoints are accessible through the API Gateway at port 8080.

### Gateway

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| GET | `/api/health` | Health check for all downstream services | None |

### Auth (`/api/auth`)

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| POST | `/api/auth/register` | Register a new user | None |
| POST | `/api/auth/login` | Login | None |
| POST | `/api/auth/refresh` | Refresh JWT token | None |
| POST | `/api/auth/logout` | Logout (revoke refresh token) | None |
| POST | `/api/auth/change-password` | Change password | JWT |

### Users (`/api/users`)

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| GET | `/api/users/me` | Get current user profile | JWT |
| GET | `/api/users` | List all users | ADMIN |
| DELETE | `/api/users/{id}` | Deactivate a user | ADMIN |

### Movies (`/api/movies`)

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| POST | `/api/movies` | Create movie | ADMIN |
| GET | `/api/movies` | List movies (paginated, ?genre=) | None |
| GET | `/api/movies/{id}` | Get movie details | None |
| PUT | `/api/movies/{id}` | Update movie | ADMIN |
| DELETE | `/api/movies/{id}` | Delete movie | ADMIN |
| GET | `/api/movies/search?q=` | Search movies | None |
| GET | `/api/movies/trending` | Trending movies | None |
| POST | `/api/movies/{id}/ratings` | Rate a movie | JWT |
| GET | `/api/movies/{id}/ratings` | List ratings | None |

### Categories (`/api/categories`)

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| POST | `/api/categories` | Create category | ADMIN |
| GET | `/api/categories` | List categories | None |
| GET | `/api/categories/{slug}/movies` | Movies by category | None |

### User Content (`/api/users/me`)

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| GET | `/api/users/me/history` | Watch history | JWT |
| POST | `/api/users/me/history` | Add watch entry | JWT |
| GET | `/api/users/me/watchlist` | Get watchlist | JWT |
| POST | `/api/users/me/watchlist/{movieId}` | Add to watchlist | JWT |
| DELETE | `/api/users/me/watchlist/{movieId}` | Remove from watchlist | JWT |

### Movie Service (gRPC :50051)

| RPC | Description | Auth |
|-----|-------------|------|
| `CreateMovie` | Create movie metadata | ADMIN |
| `GetMovie` | Get movie details | JWT |
| `ListMovies` | List movies (paginated) | JWT |
| `UploadVideo` | Upload video (client streaming) | ADMIN |
| `GetStreamURL` | Get HLS stream URL + qualities + subtitles | JWT |
| `UploadSubtitle` | Upload subtitle file (client streaming) | ADMIN |
| `GetThumbnails` | Get auto-generated thumbnail URLs | JWT |

## API Usage Examples

```bash
# Register
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"user@test.com","password":"Test1234","name":"Test User"}'

# Login
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@test.com","password":"Test1234"}'

# Refresh token
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{"refreshToken":"<REFRESH_TOKEN>"}'

# Profile
curl http://localhost:8080/api/users/me \
  -H "Authorization: Bearer <TOKEN>"

# List movies
curl http://localhost:8080/api/movies?page=0&size=20

# Search movies
curl http://localhost:8080/api/movies/search?q=inception

# Health check
curl http://localhost:8080/api/health
```

## Kafka Event Topics

| Topic | Producer | Consumer | Description |
|-------|----------|----------|-------------|
| `user.registered` | user-service | notification-service | New user registered |
| `user.login` | user-service | analytics-service | User logged in |
| `movie.created` | catalog-service | search-service | Movie created |
| `movie.updated` | catalog-service | search-service | Movie updated |
| `video.uploaded` | movie-service | movie-service | Video upload started |
| `video.transcoded` | movie-service | catalog-service | Transcoding completed |
| `video.failed` | movie-service | catalog-service | Transcoding failed |
| `user.watch.started` | catalog-service | analytics-service | User started watching |

## Project Structure

```
stream-platform/
├── common/                     # Shared library
│   └── src/main/java/com/opcd/common/
│       ├── entity/             # AuditHistory
│       ├── repository/         # AuditHistoryRepository
│       └── service/            # AuditService
├── user-service/               # User & auth service
│   └── src/main/java/com/opcd/user/
│       ├── config/             # Security, JWT filter, properties
│       ├── controller/         # Auth, User REST controllers
│       ├── dto/                # Request/Response DTOs (with validation)
│       ├── entity/             # User, Role, RefreshToken
│       ├── event/              # Kafka event publisher
│       ├── repository/         # UserRepository, RefreshTokenRepository
│       └── service/            # UserService, JwtService
├── catalog-service/            # Movie catalog service
│   └── src/main/java/com/opcd/catalog/
│       ├── config/             # Security, JWT filter, JPA config
│       ├── controller/         # Movie, Category, Rating, UserContent controllers
│       ├── dto/                # Request/Response DTOs
│       ├── entity/             # Movie, Category, Rating, WatchHistory, Watchlist
│       ├── event/              # Kafka producer + consumer
│       ├── repository/         # JPA repositories
│       └── service/            # MovieService, CategoryService, RatingService, etc.
├── api-gateway/                # API Gateway
│   └── src/main/java/com/opcd/gateway/
│       ├── config/             # JWT validation, rate limiting, security headers, CORS
│       └── controller/         # ProxyController, HealthController
├── movie-service/              # Video streaming service (Go)
│   ├── cmd/server/             # Entry point
│   ├── config/                 # Configuration
│   ├── internal/
│   │   ├── auth/               # JWT interceptor for gRPC
│   │   ├── event/              # Kafka event producer
│   │   ├── handler/            # gRPC handler
│   │   ├── model/              # Movie model, quality presets
│   │   ├── repository/         # MinIO, PostgreSQL, in-memory repos
│   │   └── service/            # MovieService, Transcoder, SubtitleService
│   ├── proto/                  # Protobuf definitions
│   └── Makefile                # Proto generation, build
├── docker-compose.yml          # Full stack orchestration
├── init-db.sql                 # Database initialization
├── ROADMAP.md                  # System design & development roadmap
└── pom.xml                     # Parent POM
```

## Tests

```bash
# Run all Java tests
./mvnw test

# Run specific module tests
./mvnw test -pl user-service
./mvnw test -pl catalog-service
./mvnw test -pl api-gateway

# Run Go tests
cd movie-service && go test ./...
```

## Infrastructure

| Service | Port | Credentials |
|---------|------|-------------|
| PostgreSQL | 5432 | postgres/postgres |
| MinIO API | 9000 | minioadmin/minioadmin |
| MinIO Console | 9001 | minioadmin/minioadmin |
| Kafka | 9092 | - |
| Redis | 6379 | - |
| API Gateway | 8080 | - |
| User Service | 8081 | - |
| Catalog Service | 8082 | - |
| Movie Service (gRPC) | 50051 | - |

## Security Features

- **JWT Authentication:** Access tokens (15 min) + refresh tokens (7 days)
- **Token Rotation:** New refresh token issued on each refresh
- **Password Policy:** Min 8 chars, uppercase + lowercase + digit required
- **Brute-Force Protection:** 5 failed attempts = 15 min account lockout
- **Rate Limiting:** 100 req/min (authenticated), 20 req/min (anonymous)
- **Security Headers:** X-Content-Type-Options, X-Frame-Options, HSTS, CSP
- **gRPC Auth:** JWT interceptor with role-based access control

## Roadmap

See [ROADMAP.md](ROADMAP.md) for the complete system design and phased development plan.
