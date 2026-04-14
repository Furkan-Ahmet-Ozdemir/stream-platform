package com.opcd.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateMovieRequest(
        @NotBlank(message = "Title is required") String title,
        String description,
        String genre,
        @NotNull(message = "Release year is required") Integer releaseYear,
        String posterUrl,
        String trailerUrl,
        Integer duration,
        String director,
        String cast,
        String streamServiceId
) {}
