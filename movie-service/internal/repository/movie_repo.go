package repository

import (
	"sync"
	"time"

	"github.com/opcd/movie-service/internal/model"
)

type MovieRepository struct {
	mu     sync.RWMutex
	movies map[string]*model.Movie
}

func NewMovieRepository() *MovieRepository {
	return &MovieRepository{
		movies: make(map[string]*model.Movie),
	}
}

func (r *MovieRepository) Save(movie *model.Movie) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if movie.CreatedAt.IsZero() {
		movie.CreatedAt = time.Now()
	}
	r.movies[movie.ID] = movie
}

func (r *MovieRepository) FindByID(id string) (*model.Movie, bool) {
	r.mu.RLock()
	defer r.mu.RUnlock()
	m, ok := r.movies[id]
	return m, ok
}

func (r *MovieRepository) FindAll(page, size int) ([]*model.Movie, int) {
	r.mu.RLock()
	defer r.mu.RUnlock()

	all := make([]*model.Movie, 0, len(r.movies))
	for _, m := range r.movies {
		all = append(all, m)
	}

	total := len(all)
	start := page * size
	if start >= total {
		return nil, total
	}
	end := start + size
	if end > total {
		end = total
	}
	return all[start:end], total
}

func (r *MovieRepository) UpdateStatus(id, status string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if m, ok := r.movies[id]; ok {
		m.Status = status
	}
}