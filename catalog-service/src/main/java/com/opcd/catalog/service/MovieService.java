package com.opcd.catalog.service;

import com.opcd.catalog.dto.*;
import com.opcd.catalog.entity.Movie;
import com.opcd.catalog.entity.MovieStatus;
import com.opcd.catalog.event.EventPublisher;
import com.opcd.catalog.repository.CategoryRepository;
import com.opcd.catalog.repository.MovieRepository;
import com.opcd.catalog.search.SearchService;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final CategoryRepository categoryRepository;
    private final EventPublisher eventPublisher;
    private final SearchService searchService;

    public MovieService(MovieRepository movieRepository, CategoryRepository categoryRepository,
                        EventPublisher eventPublisher, SearchService searchService) {
        this.movieRepository = movieRepository;
        this.categoryRepository = categoryRepository;
        this.eventPublisher = eventPublisher;
        this.searchService = searchService;
    }

    @Transactional
    public MovieResponse createMovie(CreateMovieRequest request) {
        var movie = new Movie();
        movie.setTitle(request.title());
        movie.setDescription(request.description());
        movie.setGenre(request.genre());
        movie.setReleaseYear(request.releaseYear());
        movie.setPosterUrl(request.posterUrl());
        movie.setTrailerUrl(request.trailerUrl());
        movie.setDuration(request.duration());
        movie.setDirector(request.director());
        movie.setCast(request.cast());
        movie.setStreamServiceId(request.streamServiceId());
        movie.setStatus(MovieStatus.DRAFT);

        var saved = movieRepository.save(movie);
        eventPublisher.publishMovieCreated(saved.getId(), saved.getTitle());
        searchService.index(saved);
        return MovieResponse.from(saved);
    }

    public MovieResponse getMovie(Long id) {
        var movie = movieRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Movie not found"));
        return MovieResponse.from(movie);
    }

    public PageResponse<MovieResponse> listMovies(String genre, Pageable pageable) {
        var page = (genre != null && !genre.isBlank())
                ? movieRepository.findByGenreIgnoreCase(genre, pageable)
                : movieRepository.findByStatus(MovieStatus.PUBLISHED, pageable);
        return PageResponse.from(page, MovieResponse::from);
    }

    @Transactional
    public MovieResponse updateMovie(Long id, UpdateMovieRequest request) {
        var movie = movieRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Movie not found"));

        if (request.title() != null) movie.setTitle(request.title());
        if (request.description() != null) movie.setDescription(request.description());
        if (request.genre() != null) movie.setGenre(request.genre());
        if (request.releaseYear() != null) movie.setReleaseYear(request.releaseYear());
        if (request.posterUrl() != null) movie.setPosterUrl(request.posterUrl());
        if (request.trailerUrl() != null) movie.setTrailerUrl(request.trailerUrl());
        if (request.duration() != null) movie.setDuration(request.duration());
        if (request.director() != null) movie.setDirector(request.director());
        if (request.cast() != null) movie.setCast(request.cast());
        if (request.status() != null) movie.setStatus(request.status());

        var saved = movieRepository.save(movie);
        eventPublisher.publishMovieUpdated(saved.getId(), saved.getTitle());
        searchService.index(saved);
        return MovieResponse.from(saved);
    }

    @Transactional
    public void deleteMovie(Long id) {
        if (!movieRepository.existsById(id)) {
            throw new IllegalArgumentException("Movie not found");
        }
        movieRepository.deleteById(id);
        searchService.delete(id);
    }

    public PageResponse<MovieResponse> searchMovies(String query, Pageable pageable) {
        var page = movieRepository.findByTitleContainingIgnoreCase(query, pageable);
        return PageResponse.from(page, MovieResponse::from);
    }

    public PageResponse<MovieResponse> getTrendingMovies(Pageable pageable) {
        var page = movieRepository.findByOrderByViewCountDesc(pageable);
        return PageResponse.from(page, MovieResponse::from);
    }

    public PageResponse<MovieResponse> getMoviesByCategory(String slug, Pageable pageable) {
        var page = movieRepository.findByCategorySlug(slug, pageable);
        return PageResponse.from(page, MovieResponse::from);
    }

    @Transactional
    public void incrementViewCount(Long movieId) {
        var movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new IllegalArgumentException("Movie not found"));
        movie.setViewCount(movie.getViewCount() + 1);
        movieRepository.save(movie);
    }
}
