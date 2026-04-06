package config

import "os"

type Config struct {
	GRPCPort       string
	MinioEndpoint  string
	MinioAccessKey string
	MinioSecretKey string
	MinioBucket    string
	MinioUseSSL    bool
	FFmpegPath     string
}

func Load() *Config {
	return &Config{
		GRPCPort:       getEnv("GRPC_PORT", ":50051"),
		MinioEndpoint:  getEnv("MINIO_ENDPOINT", "localhost:9000"),
		MinioAccessKey: getEnv("MINIO_ACCESS_KEY", "minioadmin"),
		MinioSecretKey: getEnv("MINIO_SECRET_KEY", "minioadmin"),
		MinioBucket:    getEnv("MINIO_BUCKET", "videos"),
		MinioUseSSL:    false,
		FFmpegPath:     getEnv("FFMPEG_PATH", "ffmpeg"),
	}
}

func getEnv(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}