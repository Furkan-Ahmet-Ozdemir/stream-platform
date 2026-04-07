# Stream Platform

A microservices-based video streaming platform.

## Architecture

```
                    ┌──────────────┐
                    │  API Gateway │ :8080
                    └──────┬───────┘
                           │
              ┌────────────┼────────────┐
              │                         │
     ┌────────▼────────┐     ┌─────────▼─────────┐
     │  User Service   │     │  Movie Service     │
     │  (Spring Boot)  │     │  (Go / gRPC)       │
     │  :8081          │     │  :50051             │
     └────────┬────────┘     └─────────┬──────────┘
              │                        │
     ┌────────▼────────┐     ┌─────────▼──────────┐
     │  PostgreSQL     │     │   MinIO (S3)       │
     │  :5432          │     │   :9000 / :9001    │
     └─────────────────┘     └────────────────────┘
```

## Modules

| Module | Language | Port | Description |
|--------|----------|------|-------------|
| **common** | Java 21 | - | Shared entities, repositories and services (audit) |
| **user-service** | Java 21 | 8081 | User management, JWT auth, role-based access control |
| **api-gateway** | Java 21 | 8080 | API routing layer |
| **movie-service** | Go 1.23 | 50051 | Video upload, FFmpeg transcoding, HLS streaming |

## Tech Stack

- **Java 21** + Spring Boot 4.0.5
- **Go 1.23** + gRPC
- **Database:** PostgreSQL 17, JPA/Hibernate
- **Authentication:** JWT (jjwt 0.12.6)
- **Security:** Spring Security, BCrypt
- **Object Storage:** MinIO
- **Video Processing:** FFmpeg (360p, 480p, 720p, 1080p, 4K)
- **Containerization:** Docker, Docker Compose

## Prerequisites

- Java 21+
- Maven 3.9+
- Go 1.23+ (for movie-service)
- Docker & Docker Compose
- FFmpeg (for running movie-service locally)

## Quick Start

### With Docker Compose (Recommended)

```bash
docker compose up --build
```

This starts all services:
- API Gateway: http://localhost:8080
- User Service: http://localhost:8081
- MinIO Console: http://localhost:9001 (minioadmin/minioadmin)
- Movie Service (gRPC): localhost:50051

### Local Development

```bash
# Build Java services
./mvnw clean install

# User Service
cd user-service && ../mvnw spring-boot:run

# API Gateway
cd api-gateway && ../mvnw spring-boot:run

# Movie Service
cd movie-service && go run cmd/server/main.go
```

## API Endpoints

### Auth (`/api/auth`)

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| POST | `/api/auth/register` | Register a new user | None |
| POST | `/api/auth/login` | Login | None |

### Users (`/api/users`)

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| GET | `/api/users/me` | Get current user profile | JWT |
| GET | `/api/users` | List all users | ADMIN |
| DELETE | `/api/users/{id}` | Deactivate a user | ADMIN |

### Movie Service (gRPC)

| RPC | Description |
|-----|-------------|
| `CreateMovie` | Create movie metadata |
| `GetMovie` | Get movie details |
| `ListMovies` | List movies |
| `UploadVideo` | Upload video (streaming) |
| `GetStreamURL` | Get HLS stream URL |

## API Usage Examples

```bash
# Register
curl -X POST http://localhost:8081/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"user@test.com","password":"123456","name":"Test User"}'

# Login
curl -X POST http://localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@test.com","password":"123456"}'

# Profile (with JWT token)
curl http://localhost:8081/api/users/me \
  -H "Authorization: Bearer <TOKEN>"
```

## Project Structure

```
stream-platform/
├── common/                     # Shared library
│   └── src/main/java/com/opcd/common/
│       ├── entity/             # AuditHistory
│       ├── repository/         # AuditHistoryRepository
│       └── service/            # AuditService
├── user-service/               # User service
│   └── src/main/java/com/opcd/user/
│       ├── config/             # Security, JWT filter, properties
│       ├── controller/         # Auth, User REST controllers
│       ├── dto/                # Request/Response DTOs
│       ├── entity/             # User, Role
│       ├── repository/         # UserRepository
│       └── service/            # UserService, JwtService
├── api-gateway/                # API Gateway
│   └── src/main/java/com/opcd/gateway/
├── movie-service/              # Video service (Go)
│   ├── cmd/server/             # Entry point
│   ├── config/                 # Configuration
│   ├── internal/
│   │   ├── handler/            # gRPC handler
│   │   ├── model/              # Movie model
│   │   ├── repository/         # MinIO + in-memory repo
│   │   └── service/            # Movie service, transcoder
│   └── proto/                  # Protobuf definitions
├── docker-compose.yml
└── pom.xml                     # Parent POM
```

## Tests

```bash
# Run all tests
./mvnw test

# Run only user-service tests
./mvnw test -pl user-service
```

## Logging

The project uses Logback. Each service has its configuration in `src/main/resources/logback-spring.xml`.

- **Console output:** Colored, pattern-formatted
- **File output:** Rolling daily logs in `logs/` directory
- **Profile support:** Console-only in `docker` profile, console + file by default
- **Log levels:** Application code at DEBUG, framework at INFO

## Development Tools

- **PostgreSQL:** localhost:5432 (userdb, postgres/postgres)
- **MinIO Console:** http://localhost:9001
