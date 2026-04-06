package service

import (
	"context"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"strings"

	"github.com/google/uuid"
	"github.com/opcd/movie-service/internal/model"
	"github.com/opcd/movie-service/internal/repository"
)

type MovieService struct {
	movieRepo  *repository.MovieRepository
	minioRepo  *repository.MinioRepository
	transcoder *Transcoder
}

func NewMovieService(movieRepo *repository.MovieRepository, minioRepo *repository.MinioRepository, transcoder *Transcoder) *MovieService {
	return &MovieService{
		movieRepo:  movieRepo,
		minioRepo:  minioRepo,
		transcoder: transcoder,
	}
}

func (s *MovieService) CreateMovie(title, description, genre string, releaseYear int32) *model.Movie {
	movie := &model.Movie{
		ID:          uuid.NewString(),
		Title:       title,
		Description: description,
		Genre:       genre,
		ReleaseYear: releaseYear,
		Status:      "pending",
	}
	s.movieRepo.Save(movie)
	return movie
}

func (s *MovieService) UploadAndTranscode(movieID string, videoData io.Reader) error {
	movie, ok := s.movieRepo.FindByID(movieID)
	if !ok {
		return fmt.Errorf("movie %s not found", movieID)
	}
	if movie.Status != "pending" {
		return fmt.Errorf("movie %s is already %s", movieID, movie.Status)
	}

	tmpFile, err := os.CreateTemp("", "upload-*.mp4")
	if err != nil {
		return fmt.Errorf("temp file creation failed: %w", err)
	}

	if _, err := io.Copy(tmpFile, videoData); err != nil {
		tmpFile.Close()
		os.Remove(tmpFile.Name())
		return fmt.Errorf("file write failed: %w", err)
	}
	tmpFile.Close()

	s.transcoder.TranscodeAsync(movieID, tmpFile.Name())
	return nil
}

func (s *MovieService) GetMovie(id string) (*model.Movie, error) {
	movie, ok := s.movieRepo.FindByID(id)
	if !ok {
		return nil, fmt.Errorf("movie %s not found", id)
	}
	return movie, nil
}

func (s *MovieService) ListMovies(page, size int) ([]*model.Movie, int) {
	return s.movieRepo.FindAll(page, size)
}

func (s *MovieService) GetMasterPlaylistURL(ctx context.Context, movieID string) (string, error) {
	movie, ok := s.movieRepo.FindByID(movieID)
	if !ok {
		return "", fmt.Errorf("movie %s not found", movieID)
	}
	if movie.Status != "ready" {
		return "", fmt.Errorf("movie %s is not ready (status: %s)", movieID, movie.Status)
	}

	objectName := fmt.Sprintf("%s/master.m3u8", movieID)
	return s.minioRepo.GetPresignedURL(ctx, objectName)
}

func (s *MovieService) GetSegment(ctx context.Context, movieID, quality, segmentName string) (io.ReadCloser, error) {
	objectName := filepath.Join(movieID, quality, segmentName)
	return s.minioRepo.GetObject(ctx, objectName)
}

func (s *MovieService) GetPlaylist(ctx context.Context, movieID, quality string) (io.ReadCloser, error) {
	objectName := fmt.Sprintf("%s/%s/stream.m3u8", movieID, quality)
	return s.minioRepo.GetObject(ctx, objectName)
}

func (s *MovieService) GetAvailableQualities(ctx context.Context, movieID string) []string {
	objects := s.minioRepo.ListObjects(ctx, movieID+"/")
	qualitySet := make(map[string]bool)
	for _, obj := range objects {
		parts := strings.Split(obj, "/")
		if len(parts) >= 2 {
			qualitySet[parts[1]] = true
		}
	}

	var qualities []string
	for q := range qualitySet {
		if q != "master.m3u8" {
			qualities = append(qualities, q)
		}
	}
	return qualities
}
