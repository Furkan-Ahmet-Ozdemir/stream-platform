package com.opcd.catalog.dto;

import com.opcd.catalog.entity.MovieStatus;

public record UpdateMovieRequest(
        String title,
        String description,
        String genre,
        Integer releaseYear,
        String posterUrl,
        String trailerUrl,
        Integer duration,
        String director,
        String cast,
        MovieStatus status
) {}
