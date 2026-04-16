# Operations Guide — Stream Platform

## Prerequisites

| Tool | Version | Check |
|------|---------|-------|
| Docker | 24+ | `docker --version` |
| Docker Compose | 2.20+ | `docker compose version` |
| Java | 21 | `java -version` |
| Go | 1.23 | `go version` |
| Maven Wrapper | (bundled) | `./mvnw --version` |
| protoc | 3.x+ | `protoc --version` |
| FFmpeg | 6+ | `ffmpeg -version` |

> macOS: if default Java is not 21, set `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` before running Maven.

---

## Quick Start (Docker Compose)

```bash
# Start everything (first run builds images ~5 min)
docker compose up --build -d

# Watch logs
docker compose logs -f

# Stop everything
docker compose down

# Full reset (destroy data volumes)
docker compose down -v
```

### Startup Order

Docker Compose handles this via `depends_on` + healthchecks:

```
postgres, zookeeper, redis, minio  (infrastructure — start first)
        │
        ├── kafka  (waits for zookeeper healthy)
        │
        ├── user-service     (waits for postgres + kafka healthy)
        ├── catalog-service  (waits for postgres + kafka healthy)
        ├── movie-service    (waits for postgres + minio healthy)
        │
        └── api-gateway      (waits for user/catalog/movie services)
```

### Verify Services Are Running

```bash
# All containers should be "Up" or "Up (healthy)"
docker compose ps

# Quick health check via gateway
curl http://localhost:8080/api/health

# Individual service health
curl http://localhost:8081/actuator/health   # user-service
curl http://localhost:8082/actuator/health   # catalog-service
```

---

## Service Ports

| Service | Port | Protocol |
|---------|------|----------|
| API Gateway | 8080 | HTTP |
| User Service | 8081 | HTTP |
| Catalog Service | 8082 | HTTP |
| Movie Service | 50051 | gRPC |
| PostgreSQL | 5432 | TCP |
| MinIO API | 9000 | HTTP |
| MinIO Console | 9001 | HTTP |
| Kafka | 9092 | TCP |
| Redis | 6379 | TCP |

---

## Local Development (Without Docker)

### 1. Start Infrastructure Only

```bash
docker compose up -d postgres minio zookeeper kafka redis
```

Wait until all are healthy:
```bash
docker compose ps
```

### 2. Run Java Services

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)

# Terminal 1 — user-service (H2 in-memory DB)
cd user-service && ../mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Terminal 2 — catalog-service (H2 in-memory DB)
cd catalog-service && ../mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Terminal 3 — api-gateway
cd api-gateway && ../mvnw spring-boot:run
```

For PostgreSQL instead of H2, use `prod` profile:
```bash
cd user-service && ../mvnw spring-boot:run -Dspring-boot.run.profiles=prod
```

### 3. Run Go Service

```bash
cd movie-service

# With in-memory store (no PostgreSQL needed)
export MINIO_ENDPOINT=localhost:9000
export MINIO_ACCESS_KEY=minioadmin
export MINIO_SECRET_KEY=minioadmin
export JWT_SECRET=my-super-secret-key-that-is-at-least-256-bits-long-for-hmac-sha
go run cmd/server/main.go

# With PostgreSQL
export USE_POSTGRES=true
export DB_HOST=localhost DB_PORT=5432 DB_USER=postgres DB_PASSWORD=postgres DB_NAME=moviedb
go run cmd/server/main.go
```

---

## Build Commands

```bash
# Java — build all modules
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./mvnw clean install

# Java — run tests
./mvnw test                     # all modules
./mvnw test -pl user-service    # single module
./mvnw test -pl api-gateway
./mvnw test -pl catalog-service

# Go — build
cd movie-service && go build ./...

# Go — tests
cd movie-service && go test ./...

# Protobuf — regenerate Go code
cd movie-service && make proto

# Protobuf — full build (proto + tidy + build)
cd movie-service && make build
```

---

## Environment Variables

### user-service
| Variable | Default | Description |
|----------|---------|-------------|
| `SPRING_PROFILES_ACTIVE` | - | `dev` (H2), `prod` (PostgreSQL) |
| `DB_HOST` | localhost | PostgreSQL host |
| `DB_PORT` | 5432 | PostgreSQL port |
| `DB_NAME` | userdb | Database name |
| `DB_USERNAME` | postgres | DB user |
| `DB_PASSWORD` | postgres | DB password |
| `JWT_SECRET` | (default key) | HMAC-SHA256 secret (min 256 bits) |
| `JWT_ACCESS_EXPIRATION_MS` | 900000 | Access token TTL (15 min) |
| `JWT_REFRESH_EXPIRATION_MS` | 604800000 | Refresh token TTL (7 days) |
| `KAFKA_BOOTSTRAP_SERVERS` | localhost:9092 | Kafka brokers |

### catalog-service
| Variable | Default | Description |
|----------|---------|-------------|
| `SPRING_PROFILES_ACTIVE` | - | `dev` (H2), `prod` (PostgreSQL) |
| `DB_HOST` | localhost | PostgreSQL host |
| `DB_NAME` | catalogdb | Database name |
| `JWT_SECRET` | (default key) | Must match user-service |
| `KAFKA_BOOTSTRAP_SERVERS` | localhost:9092 | Kafka brokers |

### api-gateway
| Variable | Default | Description |
|----------|---------|-------------|
| `USER_SERVICE_URL` | http://localhost:8081 | User service base URL |
| `CATALOG_SERVICE_URL` | http://localhost:8082 | Catalog service base URL |
| `MOVIE_SERVICE_HOST` | localhost | gRPC host |
| `MOVIE_SERVICE_PORT` | 50051 | gRPC port |
| `JWT_SECRET` | (default key) | Must match other services |

### movie-service
| Variable | Default | Description |
|----------|---------|-------------|
| `MINIO_ENDPOINT` | localhost:9000 | MinIO endpoint |
| `MINIO_ACCESS_KEY` | minioadmin | MinIO access key |
| `MINIO_SECRET_KEY` | minioadmin | MinIO secret key |
| `MINIO_BUCKET` | videos | S3 bucket name |
| `FFMPEG_PATH` | ffmpeg | FFmpeg binary path |
| `USE_POSTGRES` | false | Enable PostgreSQL (otherwise in-memory) |
| `DB_HOST` | localhost | PostgreSQL host |
| `DB_NAME` | moviedb | Database name |
| `JWT_SECRET` | (default key) | Must match other services |
| `MAX_RETRIES` | 3 | Transcoding retry count |
| `SEGMENT_SECONDS` | 10 | HLS segment duration |
| `MAX_FILE_SIZE_MB` | 5120 | Upload file size limit |
| `DEV_MODE` | false | Only transcode 360p |

---

## Troubleshooting

### Container won't start / restarts in a loop

```bash
# Check logs for the failing service
docker compose logs user-service --tail=50
docker compose logs catalog-service --tail=50
docker compose logs movie-service --tail=50

# Check if infrastructure is healthy first
docker compose ps postgres kafka minio
```

**Common causes:**
- PostgreSQL not ready yet → services auto-retry via `restart: unless-stopped`
- Kafka not healthy → wait ~30s for broker to start, services will reconnect
- Port already in use → `lsof -i :8080` and kill the process

### "Failed to connect to database" / "Connection refused"

```bash
# Verify PostgreSQL is running and databases exist
docker compose exec postgres psql -U postgres -c "\l"
# Should list: userdb, moviedb, catalogdb

# If databases are missing, recreate
docker compose down -v
docker compose up -d postgres
docker compose exec postgres psql -U postgres -f /docker-entrypoint-initdb.d/init-db.sql
```

> **Note:** `init-db.sql` only runs on first volume creation. If you created the volume before adding the script, run `docker compose down -v` to reset.

### "Kafka broker not available" / "Connection to node -1 could not be established"

```bash
# Check Kafka + Zookeeper status
docker compose logs kafka --tail=20
docker compose logs zookeeper --tail=20

# Verify Kafka is reachable
docker compose exec kafka kafka-broker-api-versions --bootstrap-server localhost:9092

# Full Kafka reset
docker compose down -v
docker compose up -d
```

### "JWT validation failed" / "Invalid token" across services

All services must share the same `JWT_SECRET`. Check docker-compose.yml — every service should have:
```yaml
JWT_SECRET: my-super-secret-key-that-is-at-least-256-bits-long-for-hmac-sha
```

### MinIO "bucket does not exist"

Movie-service auto-creates the `videos` bucket on startup. If it fails:
```bash
# Manual bucket creation via MinIO Console
open http://localhost:9001
# Login: minioadmin / minioadmin
# Create bucket named "videos"
```

### Java build fails with "class file has wrong version"

Wrong Java version. Ensure Java 21 is used:
```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./mvnw clean install
```

### Go build: "cannot find module providing package .../proto"

Protobuf files need to be generated first:
```bash
cd movie-service
make proto    # requires protoc + plugins
go mod tidy
go build ./...
```

Install protoc plugins if missing:
```bash
brew install protobuf
go install google.golang.org/protobuf/cmd/protoc-gen-go@latest
go install google.golang.org/grpc/cmd/protoc-gen-go-grpc@latest
```

### Docker build fails at `COPY go.sum ./`

Run `go mod tidy` in movie-service/ to generate go.sum:
```bash
cd movie-service && go mod tidy
```

### Maven reactor fails with "Could not find artifact"

All module poms must be present. Each Dockerfile copies all `*/pom.xml` files. If you add a new module:
1. Add it to parent `pom.xml` `<modules>`
2. Add its `COPY <module>/pom.xml` line to every Dockerfile's build stage

### Account locked after too many login attempts

Account locks for 15 minutes after 5 failed attempts. To unlock immediately (dev only):
```bash
docker compose exec postgres psql -U postgres -d userdb \
  -c "UPDATE users SET failed_login_attempts = 0, locked_until = NULL WHERE email = 'user@example.com';"
```

### Rate limited by API Gateway

- Authenticated: 100 requests/minute
- Anonymous: 20 requests/minute

Check response headers: `X-RateLimit-Remaining`, `X-RateLimit-Limit`. Wait for the window to reset.

---

## Useful Commands

```bash
# Rebuild a single service without affecting others
docker compose up --build -d user-service

# Enter a container shell
docker compose exec user-service sh
docker compose exec postgres psql -U postgres

# Check Kafka topics
docker compose exec kafka kafka-topics --list --bootstrap-server localhost:9092

# Watch Kafka messages on a topic
docker compose exec kafka kafka-console-consumer \
  --bootstrap-server localhost:9092 \
  --topic user.registered \
  --from-beginning

# Check MinIO bucket contents
docker compose exec minio mc ls local/videos/

# PostgreSQL: connect to a specific database
docker compose exec postgres psql -U postgres -d userdb
docker compose exec postgres psql -U postgres -d catalogdb
docker compose exec postgres psql -U postgres -d moviedb

# View real-time logs for one service
docker compose logs -f api-gateway
```

---

## API Quick Test

```bash
# 1. Register a user
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"Test1234","name":"Test User"}' | jq

# 2. Login
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"Test1234"}' | jq -r '.token')
echo $TOKEN

# 3. Get profile (authenticated)
curl -s http://localhost:8080/api/users/me \
  -H "Authorization: Bearer $TOKEN" | jq

# 4. Create a category (requires ADMIN role)
# First promote user to ADMIN in DB:
# docker compose exec postgres psql -U postgres -d userdb \
#   -c "UPDATE users SET role = 'ADMIN' WHERE email = 'test@example.com';"
# Then re-login and use new token.

# 5. Health check
curl -s http://localhost:8080/api/health | jq
```
