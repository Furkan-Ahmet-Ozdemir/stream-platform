package repository

import (
	"context"
	"fmt"
	"io"
	"log"
	"time"

	"github.com/minio/minio-go/v7"
	"github.com/minio/minio-go/v7/pkg/credentials"
	"github.com/opcd/movie-service/config"
)

type MinioRepository struct {
	client *minio.Client
	bucket string
}

func NewMinioRepository(cfg *config.Config) (*MinioRepository, error) {
	client, err := minio.New(cfg.MinioEndpoint, &minio.Options{
		Creds:  credentials.NewStaticV4(cfg.MinioAccessKey, cfg.MinioSecretKey, ""),
		Secure: cfg.MinioUseSSL,
	})
	if err != nil {
		return nil, fmt.Errorf("minio connection failed: %w", err)
	}

	ctx := context.Background()
	exists, err := client.BucketExists(ctx, cfg.MinioBucket)
	if err != nil {
		return nil, fmt.Errorf("bucket check failed: %w", err)
	}
	if !exists {
		if err := client.MakeBucket(ctx, cfg.MinioBucket, minio.MakeBucketOptions{}); err != nil {
			return nil, fmt.Errorf("bucket creation failed: %w", err)
		}
		log.Printf("bucket '%s' created", cfg.MinioBucket)
	}

	return &MinioRepository{client: client, bucket: cfg.MinioBucket}, nil
}

func (r *MinioRepository) Upload(ctx context.Context, objectName string, reader io.Reader, size int64, contentType string) error {
	_, err := r.client.PutObject(ctx, r.bucket, objectName, reader, size, minio.PutObjectOptions{
		ContentType: contentType,
	})
	return err
}

func (r *MinioRepository) UploadFile(ctx context.Context, objectName, filePath, contentType string) error {
	_, err := r.client.FPutObject(ctx, r.bucket, objectName, filePath, minio.PutObjectOptions{
		ContentType: contentType,
	})
	return err
}

func (r *MinioRepository) GetObject(ctx context.Context, objectName string) (io.ReadCloser, error) {
	return r.client.GetObject(ctx, r.bucket, objectName, minio.GetObjectOptions{})
}

func (r *MinioRepository) GetPresignedURL(ctx context.Context, objectName string) (string, error) {
	return r.GetPresignedURLWithExpiry(ctx, objectName, 24*60*60)
}

func (r *MinioRepository) GetPresignedURLWithExpiry(ctx context.Context, objectName string, expirySec int) (string, error) {
	url, err := r.client.PresignedGetObject(ctx, r.bucket, objectName, time.Duration(expirySec)*time.Second, nil)
	if err != nil {
		return "", err
	}
	return url.String(), nil
}

func (r *MinioRepository) ListObjects(ctx context.Context, prefix string) []string {
	var objects []string
	for obj := range r.client.ListObjects(ctx, r.bucket, minio.ListObjectsOptions{Prefix: prefix, Recursive: true}) {
		if obj.Err != nil {
			continue
		}
		objects = append(objects, obj.Key)
	}
	return objects
}