package com.opcd.catalog.repository;

import com.opcd.catalog.entity.Rating;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface RatingRepository extends JpaRepository<Rating, Long> {

    Page<Rating> findByMovieId(Long movieId, Pageable pageable);

    Optional<Rating> findByMovieIdAndUserId(Long movieId, Long userId);

    @Query("SELECT AVG(r.score) FROM Rating r WHERE r.movieId = :movieId")
    Double findAverageScoreByMovieId(Long movieId);
}
