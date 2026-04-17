package com.opcd.catalog.search;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.opcd.catalog.dto.SearchResponse;
import com.opcd.catalog.entity.Movie;
import com.opcd.catalog.repository.MovieRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private final MovieSearchRepository movieSearchRepository;
    private final MovieRepository movieRepository;
    private final ElasticsearchOperations elasticsearchOperations;

    public SearchService(MovieSearchRepository movieSearchRepository,
                         MovieRepository movieRepository,
                         ElasticsearchOperations elasticsearchOperations) {
        this.movieSearchRepository = movieSearchRepository;
        this.movieRepository = movieRepository;
        this.elasticsearchOperations = elasticsearchOperations;
    }

    public void index(Movie movie) {
        movieSearchRepository.save(MovieDocument.from(movie));
        log.info("Indexed movie id={}", movie.getId());
    }

    public void delete(Long movieId) {
        movieSearchRepository.deleteById(movieId);
        log.info("Deleted movie id={} from index", movieId);
    }

    public Page<SearchResponse> search(String query, String genre, Integer yearFrom, Integer yearTo,
                                        Double minRating, Pageable pageable) {
        var boolBuilder = new BoolQuery.Builder();

        if (query != null && !query.isBlank()) {
            boolBuilder.must(Query.of(q -> q.multiMatch(mm -> mm
                    .query(query)
                    .fields("title^3", "description", "director", "cast")
            )));
        }

        if (genre != null && !genre.isBlank()) {
            boolBuilder.filter(Query.of(q -> q.term(t -> t
                    .field("genre")
                    .value(genre)
            )));
        }

        if (yearFrom != null) {
            boolBuilder.filter(Query.of(q -> q.range(r -> r
                    .number(n -> n.field("releaseYear").gte((double) yearFrom))
            )));
        }

        if (yearTo != null) {
            boolBuilder.filter(Query.of(q -> q.range(r -> r
                    .number(n -> n.field("releaseYear").lte((double) yearTo))
            )));
        }

        if (minRating != null) {
            boolBuilder.filter(Query.of(q -> q.range(r -> r
                    .number(n -> n.field("rating").gte(minRating))
            )));
        }

        var nativeQuery = NativeQuery.builder()
                .withQuery(Query.of(q -> q.bool(boolBuilder.build())))
                .withPageable(pageable)
                .build();

        SearchHits<MovieDocument> hits = elasticsearchOperations.search(nativeQuery, MovieDocument.class);
        List<SearchResponse> results = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .map(SearchResponse::from)
                .toList();

        return PageableExecutionUtils.getPage(results, pageable, hits::getTotalHits);
    }

    public List<String> autocomplete(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return List.of();
        }

        var nativeQuery = NativeQuery.builder()
                .withQuery(Query.of(q -> q.prefix(p -> p
                        .field("title")
                        .value(prefix.toLowerCase())
                )))
                .withMaxResults(10)
                .build();

        SearchHits<MovieDocument> hits = elasticsearchOperations.search(nativeQuery, MovieDocument.class);
        return hits.getSearchHits().stream()
                .map(hit -> hit.getContent().getTitle())
                .toList();
    }

    public void reindexAll() {
        log.info("Starting full reindex of movies");
        List<Movie> allMovies = movieRepository.findAll();
        List<MovieDocument> documents = allMovies.stream()
                .map(MovieDocument::from)
                .toList();
        movieSearchRepository.saveAll(documents);
        log.info("Reindexed {} movies", documents.size());
    }
}
