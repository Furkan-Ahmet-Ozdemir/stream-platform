package com.opcd.catalog.repository;

import com.opcd.catalog.entity.Movie;
import com.opcd.catalog.entity.MovieStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MovieRepository extends JpaRepository<Movie, Long> {

    Page<Movie> findByStatus(MovieStatus status, Pageable pageable);

    Page<Movie> findByGenreIgnoreCase(String genre, Pageable pageable);

    Page<Movie> findByTitleContainingIgnoreCase(String query, Pageable pageable);

    Page<Movie> findByOrderByViewCountDesc(Pageable pageable);

    @Query("SELECT m FROM Movie m JOIN m.categories c WHERE c.slug = :slug")
    Page<Movie> findByCategorySlug(String slug, Pageable pageable);
}
