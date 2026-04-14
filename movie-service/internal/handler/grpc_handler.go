package handler

import (
	"bytes"
	"context"
	"fmt"
	"io"

	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"

	"github.com/opcd/movie-service/internal/auth"
	"github.com/opcd/movie-service/internal/service"
	pb "github.com/opcd/movie-service/proto"
)

type GRPCHandler struct {
	pb.UnimplementedMovieServiceServer
	movieService    *service.MovieService
	subtitleService *service.SubtitleService
}

func NewGRPCHandler(movieService *service.MovieService, subtitleService *service.SubtitleService) *GRPCHandler {
	return &GRPCHandler{movieService: movieService, subtitleService: subtitleService}
}

func (h *GRPCHandler) CreateMovie(ctx context.Context, req *pb.CreateMovieRequest) (*pb.MovieResponse, error) {
	if err := auth.RequireRole(ctx, "ADMIN"); err != nil {
		return nil, err
	}

	if req.Title == "" {
		return nil, status.Error(codes.InvalidArgument, "title is required")
	}
	if req.ReleaseYear < 1888 || req.ReleaseYear > 2100 {
		return nil, status.Error(codes.InvalidArgument, "invalid release year")
	}

	movie := h.movieService.CreateMovie(req.Title, req.Description, req.Genre, req.ReleaseYear)
	return toMovieResponse(movie), nil
}

func (h *GRPCHandler) GetMovie(ctx context.Context, req *pb.GetMovieRequest) (*pb.MovieResponse, error) {
	if req.Id == "" {
		return nil, status.Error(codes.InvalidArgument, "movie id is required")
	}

	movie, err := h.movieService.GetMovie(req.Id)
	if err != nil {
		return nil, status.Error(codes.NotFound, err.Error())
	}
	return toMovieResponse(movie), nil
}

func (h *GRPCHandler) ListMovies(ctx context.Context, req *pb.ListMoviesRequest) (*pb.ListMoviesResponse, error) {
	page := int(req.Page)
	size := int(req.Size)
	if size <= 0 {
		size = 20
	}
	if page < 0 {
		page = 0
	}

	movies, total := h.movieService.ListMovies(page, size)

	var pbMovies []*pb.MovieResponse
	for _, m := range movies {
		pbMovies = append(pbMovies, toMovieResponse(m))
	}

	return &pb.ListMoviesResponse{Movies: pbMovies, Total: int32(total)}, nil
}

func (h *GRPCHandler) UploadVideo(stream pb.MovieService_UploadVideoServer) error {
	if err := auth.RequireRole(stream.Context(), "ADMIN"); err != nil {
		return err
	}

	firstMsg, err := stream.Recv()
	if err != nil {
		return fmt.Errorf("failed to receive metadata: %w", err)
	}

	meta := firstMsg.GetMetadata()
	if meta == nil {
		return status.Error(codes.InvalidArgument, "first message must contain metadata with movie_id")
	}
	movieID := meta.MovieId
	if movieID == "" {
		return status.Error(codes.InvalidArgument, "movie_id is required")
	}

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

	if buf.Len() == 0 {
		return status.Error(codes.InvalidArgument, "no video data received")
	}

	if err := h.movieService.UploadAndTranscode(movieID, &buf); err != nil {
		return err
	}

	return stream.SendAndClose(&pb.UploadVideoResponse{
		MovieId: movieID,
		Status:  "processing",
		Message: "Video upload complete. Transcoding started.",
	})
}

func (h *GRPCHandler) GetStreamURL(ctx context.Context, req *pb.GetStreamURLRequest) (*pb.GetStreamURLResponse, error) {
	if req.MovieId == "" {
		return nil, status.Error(codes.InvalidArgument, "movie_id is required")
	}

	url, err := h.movieService.GetMasterPlaylistURL(ctx, req.MovieId)
	if err != nil {
		return nil, err
	}

	qualities := h.movieService.GetAvailableQualities(ctx, req.MovieId)
	subtitles := h.subtitleService.ListSubtitleLanguages(ctx, req.MovieId)

	return &pb.GetStreamURLResponse{
		MasterPlaylistUrl: url,
		Qualities:         qualities,
		Subtitles:         subtitles,
	}, nil
}

func toMovieResponse(m *service.MovieDTO) *pb.MovieResponse {
	if m == nil {
		return nil
	}
	return &pb.MovieResponse{
		Id:          m.ID,
		Title:       m.Title,
		Description: m.Description,
		Genre:       m.Genre,
		ReleaseYear: m.ReleaseYear,
		Status:      m.Status,
	}
}
