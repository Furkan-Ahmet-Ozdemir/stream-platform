package main

import (
	"log"
	"net"

	"google.golang.org/grpc"

	"github.com/opcd/movie-service/config"
	"github.com/opcd/movie-service/internal/auth"
	"github.com/opcd/movie-service/internal/handler"
	"github.com/opcd/movie-service/internal/repository"
	"github.com/opcd/movie-service/internal/service"
	pb "github.com/opcd/movie-service/proto"
)

func main() {
	cfg := config.Load()

	minioRepo, err := repository.NewMinioRepository(cfg)
	if err != nil {
		log.Fatalf("failed to connect to MinIO: %v", err)
	}
	log.Println("connected to MinIO")

	var movieRepo repository.MovieStore
	if cfg.UsePostgres {
		pgRepo, err := repository.NewPostgresMovieRepository(cfg)
		if err != nil {
			log.Fatalf("failed to connect to PostgreSQL: %v", err)
		}
		movieRepo = pgRepo
		log.Println("connected to PostgreSQL")
	} else {
		movieRepo = repository.NewMovieRepository()
		log.Println("using in-memory movie repository")
	}

	transcoderCfg := service.TranscoderConfig{
		FFmpegPath:       cfg.FFmpegPath,
		MaxRetries:       cfg.MaxRetries,
		SegmentSeconds:   cfg.SegmentSeconds,
		MaxFileSizeBytes: int64(cfg.MaxFileSizeMB) * 1024 * 1024,
		DevMode:          cfg.DevMode,
	}

	transcoder := service.NewTranscoder(transcoderCfg, minioRepo, movieRepo)
	subtitleService := service.NewSubtitleService(minioRepo)
	movieService := service.NewMovieService(movieRepo, minioRepo, transcoder)
	grpcHandler := handler.NewGRPCHandler(movieService, subtitleService)

	lis, err := net.Listen("tcp", cfg.GRPCPort)
	if err != nil {
		log.Fatalf("failed to listen: %v", err)
	}

	s := grpc.NewServer(
		grpc.UnaryInterceptor(auth.UnaryAuthInterceptor(cfg.JWTSecret)),
		grpc.StreamInterceptor(auth.StreamAuthInterceptor(cfg.JWTSecret)),
	)
	pb.RegisterMovieServiceServer(s, grpcHandler)

	log.Printf("movie-service gRPC server started on %s", cfg.GRPCPort)
	if cfg.DevMode {
		log.Println("DEV MODE: transcoding 360p only")
	} else {
		log.Println("transcoding qualities: 360p, 480p, 720p, 1080p, 4k")
	}
	if err := s.Serve(lis); err != nil {
		log.Fatalf("failed to serve: %v", err)
	}
}
