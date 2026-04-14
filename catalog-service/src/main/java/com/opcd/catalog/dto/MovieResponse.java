package com.opcd.catalog.dto;

import com.opcd.catalog.entity.Movie;
import com.opcd.catalog.entity.MovieStatus;

import java.time.LocalDateTime;
import java.util.List;

public record MovieResponse(
        Long id,
        String title,
        String description,
        String genre,
        Integer releaseYear,
        String posterUrl,
        String trailerUrl,
        Integer duration,
        String director,
        String cast,
        Double rating,
        Long viewCount,
        MovieStatus status,
        String streamServiceId,
        List<CategoryResponse> categories,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static MovieResponse from(Movie movie) {
        List<CategoryResponse> categoryResponses = movie.getCategories().stream()
                .map(CategoryResponse::from)
                .toList();

        return new MovieResponse(
                movie.getId(),
                movie.getTitle(),
                movie.getDescription(),
                movie.getGenre(),
                movie.getReleaseYear(),
                movie.getPosterUrl(),
                movie.getTrailerUrl(),
                movie.getDuration(),
                movie.getDirector(),
                movie.getCast(),
                movie.getRating(),
                movie.getViewCount(),
                movie.getStatus(),
                movie.getStreamServiceId(),
                categoryResponses,
                movie.getCreatedAt(),
                movie.getUpdatedAt()
        );
    }
}
