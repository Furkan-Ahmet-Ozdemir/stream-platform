package com.opcd.catalog.dto;

import com.opcd.catalog.entity.WatchHistory;

import java.time.LocalDateTime;

public record WatchHistoryResponse(
        Long id,
        Long userId,
        Long movieId,
        Integer stoppedAt,
        Integer duration,
        LocalDateTime watchedAt
) {
    public static WatchHistoryResponse from(WatchHistory watchHistory) {
        return new WatchHistoryResponse(
                watchHistory.getId(),
                watchHistory.getUserId(),
                watchHistory.getMovieId(),
                watchHistory.getStoppedAt(),
                watchHistory.getDuration(),
                watchHistory.getWatchedAt()
        );
    }
}
