# Stage 1: Build
FROM golang:1.23-alpine AS build
WORKDIR /src

# Dependencies first (layer caching)
COPY go.mod go.sum ./
RUN go mod download

# Copy source and build
COPY . .
RUN CGO_ENABLED=0 GOOS=linux go build -ldflags="-s -w" -o /movie-service ./cmd/server

# Stage 2: Runtime
FROM alpine:3.21

# Install FFmpeg for transcoding
RUN apk add --no-cache ffmpeg ca-certificates tzdata \
    && addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

COPY --from=build /movie-service .

USER appuser

EXPOSE 50051

HEALTHCHECK --interval=30s --timeout=3s --retries=3 \
    CMD nc -z localhost 50051 || exit 1

ENTRYPOINT ["./movie-service"]
