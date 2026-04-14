package config

import (
	"os"
	"strconv"
)

type Config struct {
	GRPCPort       string
	MinioEndpoint  string
	MinioAccessKey string
	MinioSecretKey string
	MinioBucket    string
	MinioUseSSL    bool
	FFmpegPath       string
	MaxRetries       int
	SegmentSeconds   int
	MaxFileSizeMB    int
	DevMode          bool
	DBHost           string
	DBPort         string
	DBUser         string
	DBPassword     string
	DBName         string
	UsePostgres    bool
	JWTSecret      string
}

func Load() *Config {
	return &Config{
		GRPCPort:       getEnv("GRPC_PORT", ":50051"),
		MinioEndpoint:  getEnv("MINIO_ENDPOINT", "localhost:9000"),
		MinioAccessKey: getEnv("MINIO_ACCESS_KEY", "minioadmin"),
		MinioSecretKey: getEnv("MINIO_SECRET_KEY", "minioadmin"),
		MinioBucket:    getEnv("MINIO_BUCKET", "videos"),
		MinioUseSSL:    false,
		FFmpegPath:       getEnv("FFMPEG_PATH", "ffmpeg"),
		MaxRetries:       getEnvInt("MAX_RETRIES", 3),
		SegmentSeconds:   getEnvInt("SEGMENT_SECONDS", 10),
		MaxFileSizeMB:    getEnvInt("MAX_FILE_SIZE_MB", 10240),
		DevMode:          getEnv("DEV_MODE", "false") == "true",
		DBHost:           getEnv("DB_HOST", "localhost"),
		DBPort:         getEnv("DB_PORT", "5432"),
		DBUser:         getEnv("DB_USER", "postgres"),
		DBPassword:     getEnv("DB_PASSWORD", "postgres"),
		DBName:         getEnv("DB_NAME", "moviedb"),
		UsePostgres:    getEnv("USE_POSTGRES", "true") == "true",
		JWTSecret:      getEnv("JWT_SECRET", "my-super-secret-key-that-is-at-least-256-bits-long-for-hmac-sha"),
	}
}

func getEnv(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}

func getEnvInt(key string, fallback int) int {
	if v := os.Getenv(key); v != "" {
		if i, err := strconv.Atoi(v); err == nil {
			return i
		}
	}
	return fallback
}