package com.opcd.catalog.dto;

import com.opcd.catalog.entity.Rating;

import java.time.LocalDateTime;

public record RatingResponse(
        Long id,
        Long movieId,
        Long userId,
        Integer score,
        String review,
        LocalDateTime createdAt
) {
    public static RatingResponse from(Rating rating) {
        return new RatingResponse(
                rating.getId(),
                rating.getMovieId(),
                rating.getUserId(),
                rating.getScore(),
                rating.getReview(),
                rating.getCreatedAt()
        );
    }
}
