package com.opcd.catalog.controller;

import com.opcd.catalog.dto.CreateRatingRequest;
import com.opcd.catalog.dto.PageResponse;
import com.opcd.catalog.dto.RatingResponse;
import com.opcd.catalog.service.RatingService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/movies/{movieId}/ratings")
public class RatingController {

    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    @PostMapping
    public ResponseEntity<RatingResponse> rateMovie(@PathVariable Long movieId,
                                                     @Valid @RequestBody CreateRatingRequest request,
                                                     Authentication auth) {
        Long userId = extractUserId(auth);
        return ResponseEntity.ok(ratingService.rateMovie(movieId, userId, request));
    }

    @GetMapping
    public ResponseEntity<PageResponse<RatingResponse>> getRatings(
            @PathVariable Long movieId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ratingService.getRatings(movieId, PageRequest.of(page, size)));
    }

    private Long extractUserId(Authentication auth) {
        if (auth.getDetails() instanceof Long userId) {
            return userId;
        }
        throw new IllegalStateException("User ID not found in authentication");
    }
}
