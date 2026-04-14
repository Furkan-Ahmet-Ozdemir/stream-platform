package service

import (
	"context"
	"fmt"
	"log"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"sync"

	"github.com/opcd/movie-service/internal/model"
	"github.com/opcd/movie-service/internal/repository"
)

type TranscoderConfig struct {
	FFmpegPath     string
	MaxRetries     int
	SegmentSeconds int
	MaxFileSizeBytes int64
	DevMode        bool // dev mode: only 360p
}

type Transcoder struct {
	cfg       TranscoderConfig
	minioRepo *repository.MinioRepository
	movieRepo repository.MovieStore
}

func NewTranscoder(cfg TranscoderConfig, minioRepo *repository.MinioRepository, movieRepo repository.MovieStore) *Transcoder {
	if cfg.MaxRetries <= 0 {
		cfg.MaxRetries = 3
	}
	if cfg.SegmentSeconds <= 0 {
		cfg.SegmentSeconds = 10
	}
	if cfg.MaxFileSizeBytes <= 0 {
		cfg.MaxFileSizeBytes = 10 * 1024 * 1024 * 1024 // 10GB
	}
	return &Transcoder{cfg: cfg, minioRepo: minioRepo, movieRepo: movieRepo}
}

func (t *Transcoder) TranscodeAsync(movieID, inputPath string) {
	go func() {
		t.movieRepo.UpdateStatus(movieID, "processing")

		var err error
		for attempt := 1; attempt <= t.cfg.MaxRetries; attempt++ {
			err = t.transcode(movieID, inputPath)
			if err == nil {
				break
			}
			log.Printf("[%s] transcoding attempt %d/%d failed: %v", movieID, attempt, t.cfg.MaxRetries, err)
		}

		if err != nil {
			log.Printf("transcoding failed for %s after %d attempts: %v", movieID, t.cfg.MaxRetries, err)
			t.movieRepo.UpdateStatus(movieID, "failed")
			os.Remove(inputPath)
			return
		}

		t.movieRepo.UpdateStatus(movieID, "ready")
		log.Printf("transcoding completed for %s", movieID)
		os.Remove(inputPath)
	}()
}

func (t *Transcoder) ValidateVideoFile(inputPath string) error {
	info, err := os.Stat(inputPath)
	if err != nil {
		return fmt.Errorf("file stat failed: %w", err)
	}
	if info.Size() > t.cfg.MaxFileSizeBytes {
		return fmt.Errorf("file size %d exceeds limit %d bytes", info.Size(), t.cfg.MaxFileSizeBytes)
	}

	cmd := exec.Command(t.cfg.FFmpegPath, "-v", "error", "-i", inputPath, "-f", "null", "-t", "1", "-")
	output, err := cmd.CombinedOutput()
	if err != nil {
		return fmt.Errorf("invalid video file: %s", strings.TrimSpace(string(output)))
	}
	return nil
}

func (t *Transcoder) transcode(movieID, inputPath string) error {
	tmpDir, err := os.MkdirTemp("", "transcode-"+movieID)
	if err != nil {
		return fmt.Errorf("temp dir creation failed: %w", err)
	}
	defer os.RemoveAll(tmpDir)

	qualities := t.getQualities()

	// Parallel transcoding
	type result struct {
		quality model.Quality
		err     error
	}

	results := make(chan result, len(qualities))
	var wg sync.WaitGroup

	for _, q := range qualities {
		wg.Add(1)
		go func(quality model.Quality) {
			defer wg.Done()
			log.Printf("[%s] transcoding %s...", movieID, quality.Name)

			qualityDir := filepath.Join(tmpDir, quality.Name)
			if mkErr := os.MkdirAll(qualityDir, 0755); mkErr != nil {
				results <- result{quality, mkErr}
				return
			}

			if tErr := t.transcodeQuality(inputPath, qualityDir, quality); tErr != nil {
				results <- result{quality, tErr}
				return
			}

			if uErr := t.uploadQuality(movieID, quality.Name, qualityDir); uErr != nil {
				results <- result{quality, uErr}
				return
			}

			results <- result{quality, nil}
		}(q)
	}

	wg.Wait()
	close(results)

	var failedQualities []string
	successQualities := make([]model.Quality, 0)
	for r := range results {
		if r.err != nil {
			log.Printf("[%s] quality %s failed: %v", movieID, r.quality.Name, r.err)
			failedQualities = append(failedQualities, r.quality.Name)
		} else {
			successQualities = append(successQualities, r.quality)
		}
	}

	if len(successQualities) == 0 {
		return fmt.Errorf("all quality transcodes failed")
	}

	// Generate master playlist
	masterPlaylist := "#EXTM3U\n#EXT-X-VERSION:3\n"
	for _, q := range successQualities {
		bandwidth := parseBitrate(q.VideoBitrate) + parseBitrate(q.AudioBitrate)
		masterPlaylist += fmt.Sprintf("#EXT-X-STREAM-INF:BANDWIDTH=%d,RESOLUTION=%dx%d\n%s/stream.m3u8\n",
			bandwidth, q.Width, q.Height, q.Name)
	}

	masterPath := filepath.Join(tmpDir, "master.m3u8")
	if err := os.WriteFile(masterPath, []byte(masterPlaylist), 0644); err != nil {
		return err
	}

	objectName := fmt.Sprintf("%s/master.m3u8", movieID)
	if err := t.minioRepo.UploadFile(context.Background(), objectName, masterPath, "application/vnd.apple.mpegurl"); err != nil {
		return err
	}

	// Generate thumbnails
	t.generateThumbnails(movieID, inputPath, tmpDir)

	if len(failedQualities) > 0 {
		log.Printf("[%s] warning: some qualities failed: %v", movieID, failedQualities)
	}
	return nil
}

func (t *Transcoder) transcodeQuality(inputPath, qualityDir string, q model.Quality) error {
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
		"-hls_time", strconv.Itoa(t.cfg.SegmentSeconds),
		"-hls_list_size", "0",
		"-hls_segment_filename", segmentPattern,
		"-f", "hls",
		playlistPath,
	}

	cmd := exec.Command(t.cfg.FFmpegPath, args...)
	cmd.Stdout = os.Stdout
	cmd.Stderr = os.Stderr

	if err := cmd.Run(); err != nil {
		return fmt.Errorf("ffmpeg failed for %s: %w", q.Name, err)
	}
	return nil
}

func (t *Transcoder) generateThumbnails(movieID, inputPath, tmpDir string) {
	thumbDir := filepath.Join(tmpDir, "thumbnails")
	if err := os.MkdirAll(thumbDir, 0755); err != nil {
		log.Printf("[%s] thumbnail dir creation failed: %v", movieID, err)
		return
	}

	// Extract thumbnails at 10%, 25%, 50%, 75% and 90% of video duration
	duration := t.getVideoDuration(inputPath)
	if duration <= 0 {
		log.Printf("[%s] could not determine video duration for thumbnails", movieID)
		return
	}

	percentages := []float64{0.10, 0.25, 0.50, 0.75, 0.90}
	ctx := context.Background()

	for _, pct := range percentages {
		timestamp := int(float64(duration) * pct)
		thumbFile := filepath.Join(thumbDir, fmt.Sprintf("thumb-%d.jpg", timestamp))

		args := []string{
			"-ss", strconv.Itoa(timestamp),
			"-i", inputPath,
			"-vframes", "1",
			"-q:v", "2",
			"-vf", "scale=320:-1",
			thumbFile,
		}

		cmd := exec.Command(t.cfg.FFmpegPath, args...)
		if err := cmd.Run(); err != nil {
			log.Printf("[%s] thumbnail generation at %ds failed: %v", movieID, timestamp, err)
			continue
		}

		objectName := fmt.Sprintf("%s/thumbnails/thumb-%d.jpg", movieID, timestamp)
		if err := t.minioRepo.UploadFile(ctx, objectName, thumbFile, "image/jpeg"); err != nil {
			log.Printf("[%s] thumbnail upload failed: %v", movieID, err)
		}
	}

	log.Printf("[%s] thumbnails generated", movieID)
}

func (t *Transcoder) getVideoDuration(inputPath string) int {
	cmd := exec.Command(t.cfg.FFmpegPath,
		"-i", inputPath,
		"-v", "quiet",
		"-show_entries", "format=duration",
		"-of", "default=noprint_wrappers=1:nokey=1",
	)
	// Use ffprobe if available, fallback to parsing ffmpeg output
	probeCmd := exec.Command("ffprobe",
		"-v", "quiet",
		"-show_entries", "format=duration",
		"-of", "default=noprint_wrappers=1:nokey=1",
		inputPath,
	)

	output, err := probeCmd.Output()
	if err != nil {
		// Fallback: try with ffmpeg stderr parsing
		return 60 // default 60 seconds if can't determine
	}

	durationStr := strings.TrimSpace(string(output))
	duration, err := strconv.ParseFloat(durationStr, 64)
	if err != nil {
		return 60
	}
	return int(duration)
}

func (t *Transcoder) getQualities() []model.Quality {
	if t.cfg.DevMode {
		return []model.Quality{model.Qualities[0]} // 360p only
	}
	return model.Qualities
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
