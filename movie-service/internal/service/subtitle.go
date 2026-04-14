package service

import (
	"context"
	"fmt"
	"io"
	"log"
	"strings"

	"github.com/opcd/movie-service/internal/repository"
)

type SubtitleService struct {
	minioRepo *repository.MinioRepository
}

func NewSubtitleService(minioRepo *repository.MinioRepository) *SubtitleService {
	return &SubtitleService{minioRepo: minioRepo}
}

func (s *SubtitleService) UploadSubtitle(ctx context.Context, movieID, language string, data io.Reader, size int64) error {
	objectName := fmt.Sprintf("%s/subtitles/%s.vtt", movieID, language)
	if err := s.minioRepo.Upload(ctx, objectName, data, size, "text/vtt"); err != nil {
		return fmt.Errorf("subtitle upload failed: %w", err)
	}
	log.Printf("[%s] subtitle uploaded for language: %s", movieID, language)
	return nil
}

func (s *SubtitleService) GetSubtitle(ctx context.Context, movieID, language string) (io.ReadCloser, error) {
	objectName := fmt.Sprintf("%s/subtitles/%s.vtt", movieID, language)
	return s.minioRepo.GetObject(ctx, objectName)
}

func (s *SubtitleService) ListSubtitleLanguages(ctx context.Context, movieID string) []string {
	prefix := fmt.Sprintf("%s/subtitles/", movieID)
	objects := s.minioRepo.ListObjects(ctx, prefix)

	var languages []string
	for _, obj := range objects {
		parts := strings.Split(obj, "/")
		if len(parts) >= 3 {
			name := parts[len(parts)-1]
			lang := strings.TrimSuffix(name, ".vtt")
			if lang != "" {
				languages = append(languages, lang)
			}
		}
	}
	return languages
}
