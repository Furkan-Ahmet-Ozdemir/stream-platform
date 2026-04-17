package com.opcd.catalog.dto;

import com.opcd.catalog.search.MovieDocument;

import java.time.LocalDateTime;
import java.util.List;

public record SearchResponse(
        Long id,
        String title,
        String description,
        String genre,
        Integer releaseYear,
        String director,
        String cast,
        Double rating,
        Long viewCount,
        String status,
        List<String> categories,
        LocalDateTime createdAt
) {
    public static SearchResponse from(MovieDocument doc) {
        return new SearchResponse(
                doc.getId(),
                doc.getTitle(),
                doc.getDescription(),
                doc.getGenre(),
                doc.getReleaseYear(),
                doc.getDirector(),
                doc.getCast(),
                doc.getRating(),
                doc.getViewCount(),
                doc.getStatus(),
                doc.getCategories(),
                doc.getCreatedAt()
        );
    }
}
