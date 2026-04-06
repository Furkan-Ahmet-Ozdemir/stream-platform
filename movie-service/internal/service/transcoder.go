package service

import (
	"context"
	"fmt"
	"log"
	"os"
	"os/exec"
	"path/filepath"

	"github.com/opcd/movie-service/internal/model"
	"github.com/opcd/movie-service/internal/repository"
)

type Transcoder struct {
	ffmpegPath string
	minioRepo  *repository.MinioRepository
	movieRepo  *repository.MovieRepository
}

func NewTranscoder(ffmpegPath string, minioRepo *repository.MinioRepository, movieRepo *repository.MovieRepository) *Transcoder {
	return &Transcoder{
		ffmpegPath: ffmpegPath,
		minioRepo:  minioRepo,
		movieRepo:  movieRepo,
	}
}

// TranscodeAsync starts transcoding in a goroutine: splits video into 5 qualities + HLS segments
func (t *Transcoder) TranscodeAsync(movieID, inputPath string) {
	go func() {
		t.movieRepo.UpdateStatus(movieID, "processing")

		if err := t.transcode(movieID, inputPath); err != nil {
			log.Printf("transcoding failed for %s: %v", movieID, err)
			t.movieRepo.UpdateStatus(movieID, "failed")
			return
		}

		t.movieRepo.UpdateStatus(movieID, "ready")
		log.Printf("transcoding completed for %s", movieID)

		os.Remove(inputPath)
	}()
}

func (t *Transcoder) transcode(movieID, inputPath string) error {
	tmpDir, err := os.MkdirTemp("", "transcode-"+movieID)
	if err != nil {
		return fmt.Errorf("temp dir creation failed: %w", err)
	}
	defer os.RemoveAll(tmpDir)

	var masterPlaylist string
	masterPlaylist = "#EXTM3U\n#EXT-X-VERSION:3\n"

	for _, q := range model.Qualities {
		log.Printf("[%s] transcoding %s...", movieID, q.Name)

		qualityDir := filepath.Join(tmpDir, q.Name)
		if err := os.MkdirAll(qualityDir, 0755); err != nil {
			return err
		}

		playlistPath := filepath.Join(qualityDir, "stream.m3u8")
		segmentPattern := filepath.Join(qualityDir, "segment-%03d.ts")

		args := []string{
			"-i", inputPath,
			"-vf", fmt.Sprintf("scale=%d:%d", q.Width, q.Height),
			"-c:v", "libx264",
			"-b:v", q.VideoBitrate,
			"-c:a", "aac",
			"-b:a", q.AudioBitrate,
			"-preset", "fast",
			"-hls_time", "10",
			"-hls_list_size", "0",
			"-hls_segment_filename", segmentPattern,
			"-f", "hls",
			playlistPath,
		}

		cmd := exec.Command(t.ffmpegPath, args...)
		cmd.Stdout = os.Stdout
		cmd.Stderr = os.Stderr

		if err := cmd.Run(); err != nil {
			return fmt.Errorf("ffmpeg failed for %s: %w", q.Name, err)
		}

		// Upload segments and playlist to MinIO
		if err := t.uploadQuality(movieID, q.Name, qualityDir); err != nil {
			return fmt.Errorf("upload failed for %s: %w", q.Name, err)
		}

		bandwidth := parseBitrate(q.VideoBitrate) + parseBitrate(q.AudioBitrate)
		masterPlaylist += fmt.Sprintf("#EXT-X-STREAM-INF:BANDWIDTH=%d,RESOLUTION=%dx%d\n%s/stream.m3u8\n",
			bandwidth, q.Width, q.Height, q.Name)
	}

	// Upload master playlist
	masterPath := filepath.Join(tmpDir, "master.m3u8")
	if err := os.WriteFile(masterPath, []byte(masterPlaylist), 0644); err != nil {
		return err
	}

	objectName := fmt.Sprintf("%s/master.m3u8", movieID)
	return t.minioRepo.UploadFile(context.Background(), objectName, masterPath, "application/vnd.apple.mpegurl")
}

func (t *Transcoder) uploadQuality(movieID, qualityName, dir string) error {
	ctx := context.Background()

	entries, err := os.ReadDir(dir)
	if err != nil {
		return err
	}

	for _, entry := range entries {
		if entry.IsDir() {
			continue
		}

		filePath := filepath.Join(dir, entry.Name())
		objectName := fmt.Sprintf("%s/%s/%s", movieID, qualityName, entry.Name())

		contentType := "video/MP2T"
		if filepath.Ext(entry.Name()) == ".m3u8" {
			contentType = "application/vnd.apple.mpegurl"
		}

		if err := t.minioRepo.UploadFile(ctx, objectName, filePath, contentType); err != nil {
			return fmt.Errorf("upload %s failed: %w", objectName, err)
		}
		log.Printf("[%s] uploaded %s", movieID, objectName)
	}

	return nil
}

func parseBitrate(s string) int {
	var val int
	fmt.Sscanf(s, "%dk", &val)
	return val * 1000
}