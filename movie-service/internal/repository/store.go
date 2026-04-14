package repository

import "github.com/opcd/movie-service/internal/model"

type MovieStore interface {
	Save(movie *model.Movie)
	FindByID(id string) (*model.Movie, bool)
	FindAll(page, size int) ([]*model.Movie, int)
	UpdateStatus(id, status string)
}
