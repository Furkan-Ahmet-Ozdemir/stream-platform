package com.opcd.catalog.service;

import com.opcd.catalog.dto.CreateRatingRequest;
import com.opcd.catalog.dto.PageResponse;
import com.opcd.catalog.dto.RatingResponse;
import com.opcd.catalog.entity.Rating;
import com.opcd.catalog.repository.MovieRepository;
import com.opcd.catalog.repository.RatingRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class RatingService {

    private final RatingRepository ratingRepository;
    private final MovieRepository movieRepository;

    public RatingService(RatingRepository ratingRepository, MovieRepository movieRepository) {
        this.ratingRepository = ratingRepository;
        this.movieRepository = movieRepository;
    }

    @Transactional
    public RatingResponse rateMovie(Long movieId, Long userId, CreateRatingRequest request) {
        var movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new IllegalArgumentException("Movie not found"));

        var rating = ratingRepository.findByMovieIdAndUserId(movieId, userId)
                .orElse(new Rating());

        rating.setMovieId(movieId);
        rating.setUserId(userId);
        rating.setScore(request.score());
        rating.setReview(request.review());
        if (rating.getCreatedAt() == null) {
            rating.setCreatedAt(LocalDateTime.now());
        }

        ratingRepository.save(rating);

        Double avgScore = ratingRepository.findAverageScoreByMovieId(movieId);
        if (avgScore != null) {
            movie.setRating(avgScore);
            movieRepository.save(movie);
        }

        return RatingResponse.from(rating);
    }

    public PageResponse<RatingResponse> getRatings(Long movieId, Pageable pageable) {
        var page = ratingRepository.findByMovieId(movieId, pageable);
        return PageResponse.from(page, RatingResponse::from);
    }
}
