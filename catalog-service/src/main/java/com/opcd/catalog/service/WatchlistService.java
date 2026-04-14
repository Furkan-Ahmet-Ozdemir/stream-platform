package com.opcd.catalog.service;

import com.opcd.catalog.entity.Watchlist;
import com.opcd.catalog.repository.WatchlistRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class WatchlistService {

    private final WatchlistRepository watchlistRepository;

    public WatchlistService(WatchlistRepository watchlistRepository) {
        this.watchlistRepository = watchlistRepository;
    }

    @Transactional
    public void addToWatchlist(Long userId, Long movieId) {
        if (watchlistRepository.existsByUserIdAndMovieId(userId, movieId)) {
            throw new IllegalArgumentException("Movie already in watchlist");
        }
        var entry = new Watchlist();
        entry.setUserId(userId);
        entry.setMovieId(movieId);
        entry.setAddedAt(LocalDateTime.now());
        watchlistRepository.save(entry);
    }

    @Transactional
    public void removeFromWatchlist(Long userId, Long movieId) {
        var entry = watchlistRepository.findByUserIdAndMovieId(userId, movieId)
                .orElseThrow(() -> new IllegalArgumentException("Movie not in watchlist"));
        watchlistRepository.delete(entry);
    }

    public Page<Watchlist> getWatchlist(Long userId, Pageable pageable) {
        return watchlistRepository.findByUserId(userId, pageable);
    }
}
