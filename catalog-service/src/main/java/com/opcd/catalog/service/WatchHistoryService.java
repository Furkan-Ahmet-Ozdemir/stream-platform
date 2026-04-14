package com.opcd.catalog.service;

import com.opcd.catalog.dto.PageResponse;
import com.opcd.catalog.dto.WatchHistoryRequest;
import com.opcd.catalog.dto.WatchHistoryResponse;
import com.opcd.catalog.entity.WatchHistory;
import com.opcd.catalog.repository.WatchHistoryRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class WatchHistoryService {

    private final WatchHistoryRepository watchHistoryRepository;
    private final MovieService movieService;

    public WatchHistoryService(WatchHistoryRepository watchHistoryRepository, MovieService movieService) {
        this.watchHistoryRepository = watchHistoryRepository;
        this.movieService = movieService;
    }

    @Transactional
    public WatchHistoryResponse addWatchHistory(Long userId, WatchHistoryRequest request) {
        var entry = new WatchHistory();
        entry.setUserId(userId);
        entry.setMovieId(request.movieId());
        entry.setStoppedAt(request.stoppedAt());
        entry.setDuration(request.duration());
        entry.setWatchedAt(LocalDateTime.now());

        movieService.incrementViewCount(request.movieId());

        return WatchHistoryResponse.from(watchHistoryRepository.save(entry));
    }

    public PageResponse<WatchHistoryResponse> getWatchHistory(Long userId, Pageable pageable) {
        var page = watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(userId, pageable);
        return PageResponse.from(page, WatchHistoryResponse::from);
    }
}
