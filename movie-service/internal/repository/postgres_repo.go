package repository

import (
	"database/sql"
	"fmt"
	"time"

	_ "github.com/lib/pq"
	"github.com/opcd/movie-service/config"
	"github.com/opcd/movie-service/internal/model"
)

type PostgresMovieRepository struct {
	db *sql.DB
}

func NewPostgresMovieRepository(cfg *config.Config) (*PostgresMovieRepository, error) {
	dsn := fmt.Sprintf("host=%s port=%s user=%s password=%s dbname=%s sslmode=disable",
		cfg.DBHost, cfg.DBPort, cfg.DBUser, cfg.DBPassword, cfg.DBName)

	db, err := sql.Open("postgres", dsn)
	if err != nil {
		return nil, fmt.Errorf("database connection failed: %w", err)
	}

	if err := db.Ping(); err != nil {
		return nil, fmt.Errorf("database ping failed: %w", err)
	}

	repo := &PostgresMovieRepository{db: db}
	if err := repo.migrate(); err != nil {
		return nil, fmt.Errorf("database migration failed: %w", err)
	}

	return repo, nil
}

func (r *PostgresMovieRepository) migrate() error {
	query := `
	CREATE TABLE IF NOT EXISTS movies (
		id VARCHAR(36) PRIMARY KEY,
		title VARCHAR(255) NOT NULL,
		description TEXT,
		genre VARCHAR(100),
		release_year INTEGER,
		status VARCHAR(20) NOT NULL DEFAULT 'pending',
		created_at TIMESTAMP NOT NULL DEFAULT NOW(),
		updated_at TIMESTAMP NOT NULL DEFAULT NOW()
	)`
	_, err := r.db.Exec(query)
	return err
}

func (r *PostgresMovieRepository) Save(movie *model.Movie) {
	if movie.CreatedAt.IsZero() {
		movie.CreatedAt = time.Now()
	}
	movie.UpdatedAt = time.Now()

	query := `
	INSERT INTO movies (id, title, description, genre, release_year, status, created_at, updated_at)
	VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
	ON CONFLICT (id) DO UPDATE SET
		title = EXCLUDED.title,
		description = EXCLUDED.description,
		genre = EXCLUDED.genre,
		release_year = EXCLUDED.release_year,
		status = EXCLUDED.status,
		updated_at = EXCLUDED.updated_at`

	r.db.Exec(query, movie.ID, movie.Title, movie.Description, movie.Genre,
		movie.ReleaseYear, movie.Status, movie.CreatedAt, movie.UpdatedAt)
}

func (r *PostgresMovieRepository) FindByID(id string) (*model.Movie, bool) {
	query := `SELECT id, title, description, genre, release_year, status, created_at, updated_at
	          FROM movies WHERE id = $1`

	movie := &model.Movie{}
	err := r.db.QueryRow(query, id).Scan(
		&movie.ID, &movie.Title, &movie.Description, &movie.Genre,
		&movie.ReleaseYear, &movie.Status, &movie.CreatedAt, &movie.UpdatedAt,
	)
	if err != nil {
		return nil, false
	}
	return movie, true
}

func (r *PostgresMovieRepository) FindAll(page, size int) ([]*model.Movie, int) {
	var total int
	r.db.QueryRow("SELECT COUNT(*) FROM movies").Scan(&total)

	offset := page * size
	query := `SELECT id, title, description, genre, release_year, status, created_at, updated_at
	          FROM movies ORDER BY created_at DESC LIMIT $1 OFFSET $2`

	rows, err := r.db.Query(query, size, offset)
	if err != nil {
		return nil, total
	}
	defer rows.Close()

	var movies []*model.Movie
	for rows.Next() {
		m := &model.Movie{}
		rows.Scan(&m.ID, &m.Title, &m.Description, &m.Genre,
			&m.ReleaseYear, &m.Status, &m.CreatedAt, &m.UpdatedAt)
		movies = append(movies, m)
	}
	return movies, total
}

func (r *PostgresMovieRepository) UpdateStatus(id, status string) {
	r.db.Exec("UPDATE movies SET status = $1, updated_at = $2 WHERE id = $3",
		status, time.Now(), id)
}

func (r *PostgresMovieRepository) Close() error {
	return r.db.Close()
}
