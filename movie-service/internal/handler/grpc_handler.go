package handler

import (
	"bytes"
	"context"
	"fmt"
	"io"

	pb "github.com/opcd/movie-service/proto"
	"github.com/opcd/movie-service/internal/service"
)

type GRPCHandler struct {
	pb.UnimplementedMovieServiceServer
	movieService *service.MovieService
}

func NewGRPCHandler(movieService *service.MovieService) *GRPCHandler {
	return &GRPCHandler{movieService: movieService}
}

func (h *GRPCHandler) CreateMovie(ctx context.Context, req *pb.CreateMovieRequest) (*pb.MovieResponse, error) {
	movie := h.movieService.CreateMovie(req.Title, req.Description, req.Genre, req.ReleaseYear)
	return &pb.MovieResponse{
		Id:          movie.ID,
		Title:       movie.Title,
		Description: movie.Description,
		Genre:       movie.Genre,
		ReleaseYear: movie.ReleaseYear,
		Status:      movie.Status,
	}, nil
}

func (h *GRPCHandler) GetMovie(ctx context.Context, req *pb.GetMovieRequest) (*pb.MovieResponse, error) {
	movie, err := h.movieService.GetMovie(req.Id)
	if err != nil {
		return nil, err
	}
	return &pb.MovieResponse{
		Id:          movie.ID,
		Title:       movie.Title,
		Description: movie.Description,
		Genre:       movie.Genre,
		ReleaseYear: movie.ReleaseYear,
		Status:      movie.Status,
	}, nil
}

func (h *GRPCHandler) ListMovies(ctx context.Context, req *pb.ListMoviesRequest) (*pb.ListMoviesResponse, error) {
	movies, total := h.movieService.ListMovies(int(req.Page), int(req.Size))

	var pbMovies []*pb.MovieResponse
	for _, m := range movies {
		pbMovies = append(pbMovies, &pb.MovieResponse{
			Id:          m.ID,
			Title:       m.Title,
			Description: m.Description,
			Genre:       m.Genre,
			ReleaseYear: m.ReleaseYear,
			Status:      m.Status,
		})
	}

	return &pb.ListMoviesResponse{Movies: pbMovies, Total: int32(total)}, nil
}

func (h *GRPCHandler) UploadVideo(stream pb.MovieService_UploadVideoServer) error {
	// First message must contain metadata
	firstMsg, err := stream.Recv()
	if err != nil {
		return fmt.Errorf("failed to receive metadata: %w", err)
	}

	meta := firstMsg.GetMetadata()
	if meta == nil {
		return fmt.Errorf("first message must contain metadata with movie_id")
	}
	movieID := meta.MovieId

	// Read remaining chunks into buffer
	var buf bytes.Buffer
	for {
		msg, err := stream.Recv()
		if err == io.EOF {
			break
		}
		if err != nil {
			return fmt.Errorf("failed to receive chunk: %w", err)
		}
		chunk := msg.GetChunk()
		if chunk != nil {
			buf.Write(chunk)
		}
	}

	// Start transcoding
	if err := h.movieService.UploadAndTranscode(movieID, &buf); err != nil {
		return err
	}

	return stream.SendAndClose(&pb.UploadVideoResponse{
		MovieId: movieID,
		Status:  "processing",
		Message: "Video upload complete. Transcoding started for 5 qualities: 360p, 480p, 720p, 1080p, 4k",
	})
}

func (h *GRPCHandler) GetStreamURL(ctx context.Context, req *pb.GetStreamURLRequest) (*pb.GetStreamURLResponse, error) {
	url, err := h.movieService.GetMasterPlaylistURL(ctx, req.MovieId)
	if err != nil {
		return nil, err
	}

	qualities := h.movieService.GetAvailableQualities(ctx, req.MovieId)

	return &pb.GetStreamURLResponse{
		MasterPlaylistUrl: url,
		Qualities:         qualities,
	}, nil
}
