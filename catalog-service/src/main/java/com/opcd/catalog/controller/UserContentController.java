package com.opcd.catalog.controller;

import com.opcd.catalog.dto.PageResponse;
import com.opcd.catalog.dto.WatchHistoryRequest;
import com.opcd.catalog.dto.WatchHistoryResponse;
import com.opcd.catalog.service.WatchHistoryService;
import com.opcd.catalog.service.WatchlistService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me")
public class UserContentController {

    private final WatchHistoryService watchHistoryService;
    private final WatchlistService watchlistService;

    public UserContentController(WatchHistoryService watchHistoryService, WatchlistService watchlistService) {
        this.watchHistoryService = watchHistoryService;
        this.watchlistService = watchlistService;
    }

    @GetMapping("/history")
    public ResponseEntity<PageResponse<WatchHistoryResponse>> getWatchHistory(
            Authentication auth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long userId = extractUserId(auth);
        return ResponseEntity.ok(watchHistoryService.getWatchHistory(userId, PageRequest.of(page, size)));
    }

    @PostMapping("/history")
    public ResponseEntity<WatchHistoryResponse> addWatchHistory(
            @Valid @RequestBody WatchHistoryRequest request, Authentication auth) {
        Long userId = extractUserId(auth);
        return ResponseEntity.ok(watchHistoryService.addWatchHistory(userId, request));
    }

    @GetMapping("/watchlist")
    public ResponseEntity<?> getWatchlist(Authentication auth,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        Long userId = extractUserId(auth);
        return ResponseEntity.ok(watchlistService.getWatchlist(userId, PageRequest.of(page, size)));
    }

    @PostMapping("/watchlist/{movieId}")
    public ResponseEntity<Void> addToWatchlist(@PathVariable Long movieId, Authentication auth) {
        Long userId = extractUserId(auth);
        watchlistService.addToWatchlist(userId, movieId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/watchlist/{movieId}")
    public ResponseEntity<Void> removeFromWatchlist(@PathVariable Long movieId, Authentication auth) {
        Long userId = extractUserId(auth);
        watchlistService.removeFromWatchlist(userId, movieId);
        return ResponseEntity.noContent().build();
    }

    private Long extractUserId(Authentication auth) {
        if (auth.getDetails() instanceof Long userId) {
            return userId;
        }
        throw new IllegalStateException("User ID not found in authentication");
    }
}
