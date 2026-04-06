package main

import (
	"log"
	"net"

	"google.golang.org/grpc"

	"github.com/opcd/movie-service/config"
	"github.com/opcd/movie-service/internal/handler"
	"github.com/opcd/movie-service/internal/repository"
	"github.com/opcd/movie-service/internal/service"
	pb "github.com/opcd/movie-service/proto"
)

func main() {
	cfg := config.Load()

	// MinIO repository
	minioRepo, err := repository.NewMinioRepository(cfg)
	if err != nil {
		log.Fatalf("failed to connect to MinIO: %v", err)
	}
	log.Println("connected to MinIO")

	// Movie repository (in-memory)
	movieRepo := repository.NewMovieRepository()

	// Transcoder
	transcoder := service.NewTranscoder(cfg.FFmpegPath, minioRepo, movieRepo)

	// Movie service
	movieService := service.NewMovieService(movieRepo, minioRepo, transcoder)

	// gRPC handler
	grpcHandler := handler.NewGRPCHandler(movieService)

	// Start gRPC server
	lis, err := net.Listen("tcp", cfg.GRPCPort)
	if err != nil {
		log.Fatalf("failed to listen: %v", err)
	}

	s := grpc.NewServer()
	pb.RegisterMovieServiceServer(s, grpcHandler)

	log.Printf("movie-service gRPC server started on %s", cfg.GRPCPort)
	log.Println("transcoding qualities: 360p, 480p, 720p, 1080p, 4k")
	if err := s.Serve(lis); err != nil {
		log.Fatalf("failed to serve: %v", err)
	}
}
