# Stream Platform

Mikroservis mimarisine dayalı bir video streaming platformu.

## Mimari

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

## Modüller

| Modül | Dil | Port | Açıklama |
|-------|-----|------|----------|
| **common** | Java 21 | - | Ortak entity, repository ve servisler (audit) |
| **user-service** | Java 21 | 8081 | Kullanıcı yönetimi, JWT auth, rol bazlı erişim |
| **api-gateway** | Java 21 | 8080 | API yönlendirme katmanı |
| **movie-service** | Go 1.23 | 50051 | Video yükleme, FFmpeg transkoding, HLS streaming |

## Teknoloji Stack

- **Java 21** + Spring Boot 4.0.5
- **Go 1.23** + gRPC
- **Veritabanı:** PostgreSQL 17, JPA/Hibernate
- **Kimlik Doğrulama:** JWT (jjwt 0.12.6)
- **Güvenlik:** Spring Security, BCrypt
- **Nesne Depolama:** MinIO
- **Video İşleme:** FFmpeg (360p, 480p, 720p, 1080p, 4K)
- **Konteyner:** Docker, Docker Compose

## Ön Gereksinimler

- Java 21+
- Maven 3.9+
- Go 1.23+ (movie-service için)
- Docker & Docker Compose
- FFmpeg (movie-service local çalıştırma için)

## Hızlı Başlangıç

### Docker Compose ile (Önerilen)

```bash
docker compose up --build
```

Bu komut tüm servisleri ayağa kaldırır:
- API Gateway: http://localhost:8080
- User Service: http://localhost:8081
- MinIO Console: http://localhost:9001 (minioadmin/minioadmin)
- Movie Service (gRPC): localhost:50051

### Local Geliştirme

```bash
# Java servislerini derle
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

| Method | Path | Açıklama | Auth |
|--------|------|----------|------|
| POST | `/api/auth/register` | Yeni kullanıcı kaydı | Yok |
| POST | `/api/auth/login` | Giriş yapma | Yok |

### Users (`/api/users`)

| Method | Path | Açıklama | Auth |
|--------|------|----------|------|
| GET | `/api/users/me` | Profil bilgileri | JWT |
| GET | `/api/users` | Tüm kullanıcılar | ADMIN |
| DELETE | `/api/users/{id}` | Kullanıcı deaktif etme | ADMIN |

### Movie Service (gRPC)

| RPC | Açıklama |
|-----|----------|
| `CreateMovie` | Film metadata oluştur |
| `GetMovie` | Film bilgisi getir |
| `ListMovies` | Film listesi |
| `UploadVideo` | Video yükle (streaming) |
| `GetStreamURL` | HLS stream URL al |

## API Kullanım Örnekleri

```bash
# Kayıt
curl -X POST http://localhost:8081/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"user@test.com","password":"123456","name":"Test User"}'

# Giriş
curl -X POST http://localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@test.com","password":"123456"}'

# Profil (JWT token ile)
curl http://localhost:8081/api/users/me \
  -H "Authorization: Bearer <TOKEN>"
```

## Proje Yapısı

```
stream-platform/
├── common/                     # Ortak kütüphane
│   └── src/main/java/com/opcd/common/
│       ├── entity/             # AuditHistory
│       ├── repository/         # AuditHistoryRepository
│       └── service/            # AuditService
├── user-service/               # Kullanıcı servisi
│   └── src/main/java/com/opcd/user/
│       ├── config/             # Security, JWT filter, properties
│       ├── controller/         # Auth, User REST controller
│       ├── dto/                # Request/Response DTO'lar
│       ├── entity/             # User, Role
│       ├── repository/         # UserRepository
│       └── service/            # UserService, JwtService
├── api-gateway/                # API Gateway
│   └── src/main/java/com/opcd/gateway/
├── movie-service/              # Video servisi (Go)
│   ├── cmd/server/             # Giriş noktası
│   ├── config/                 # Konfigürasyon
│   ├── internal/
│   │   ├── handler/            # gRPC handler
│   │   ├── model/              # Movie model
│   │   ├── repository/         # MinIO + in-memory repo
│   │   └── service/            # Movie service, transcoder
│   └── proto/                  # Protobuf tanımları
├── docker-compose.yml
└── pom.xml                     # Parent POM
```

## Testler

```bash
# Tüm testleri çalıştır
./mvnw test

# Sadece user-service testleri
./mvnw test -pl user-service
```

## Loglama

Proje Logback kullanmaktadır. Her servisin `src/main/resources/logback-spring.xml` dosyasında yapılandırması bulunur.

- **Console çıktısı:** Renkli, pattern formatında
- **Dosya çıktısı:** `logs/` dizininde, günlük rolling ile
- **Profil desteği:** `docker` profilinde sadece console, varsayılanda console + dosya
- **Log seviyeleri:** Servis kodları DEBUG, framework INFO

## Geliştirme Araçları

- **PostgreSQL:** localhost:5432 (userdb, postgres/postgres)
- **MinIO Console:** http://localhost:9001