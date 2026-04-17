package com.opcd.catalog.search;

import com.opcd.catalog.entity.Category;
import com.opcd.catalog.entity.Movie;
import com.opcd.catalog.entity.MovieStatus;
import com.opcd.catalog.repository.MovieRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.TotalHitsRelation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import org.springframework.data.elasticsearch.core.query.Query;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    @Mock
    private MovieSearchRepository movieSearchRepository;

    @Mock
    private MovieRepository movieRepository;

    @Mock
    private ElasticsearchOperations elasticsearchOperations;

    private SearchService searchService;

    @BeforeEach
    void setUp() {
        searchService = new SearchService(movieSearchRepository, movieRepository, elasticsearchOperations);
    }

    @Test
    void index_savesDocumentToRepository() {
        var movie = createTestMovie();

        searchService.index(movie);

        ArgumentCaptor<MovieDocument> captor = ArgumentCaptor.forClass(MovieDocument.class);
        verify(movieSearchRepository).save(captor.capture());
        var doc = captor.getValue();
        assertThat(doc.getId()).isEqualTo(1L);
        assertThat(doc.getTitle()).isEqualTo("Test Movie");
        assertThat(doc.getGenre()).isEqualTo("Action");
        assertThat(doc.getDirector()).isEqualTo("Director");
        assertThat(doc.getReleaseYear()).isEqualTo(2024);
        assertThat(doc.getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    void delete_removesDocumentFromRepository() {
        searchService.delete(1L);

        verify(movieSearchRepository).deleteById(1L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void search_withQueryAndFilters_returnsResults() {
        var doc = new MovieDocument();
        doc.setId(1L);
        doc.setTitle("Test Movie");
        doc.setGenre("Action");
        doc.setReleaseYear(2024);
        doc.setRating(8.5);

        SearchHit<MovieDocument> searchHit = new SearchHit<>(
                "movies", "1", null, 1.0f, null, null, null, null, null, null, doc
        );
        SearchHits<MovieDocument> searchHits = mock(SearchHits.class);
        when(searchHits.getSearchHits()).thenReturn(List.of(searchHit));
        when(elasticsearchOperations.search(any(Query.class), eq(MovieDocument.class))).thenReturn(searchHits);

        var result = searchService.search("Test", "Action", 2020, 2025, 7.0, PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().title()).isEqualTo("Test Movie");
        verify(elasticsearchOperations).search(any(Query.class), eq(MovieDocument.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void autocomplete_returnsMatchingTitles() {
        var doc = new MovieDocument();
        doc.setTitle("Batman Begins");

        SearchHit<MovieDocument> searchHit = new SearchHit<>(
                "movies", "1", null, 1.0f, null, null, null, null, null, null, doc
        );
        SearchHits<MovieDocument> searchHits = mock(SearchHits.class);
        when(searchHits.getSearchHits()).thenReturn(List.of(searchHit));
        when(elasticsearchOperations.search(any(Query.class), eq(MovieDocument.class))).thenReturn(searchHits);

        var results = searchService.autocomplete("bat");

        assertThat(results).containsExactly("Batman Begins");
    }

    @Test
    void autocomplete_withBlankPrefix_returnsEmptyList() {
        var results = searchService.autocomplete("");

        assertThat(results).isEmpty();
        verifyNoInteractions(elasticsearchOperations);
    }

    @Test
    void reindexAll_indexesAllMoviesFromDatabase() {
        var movie = createTestMovie();
        when(movieRepository.findAll()).thenReturn(List.of(movie));

        searchService.reindexAll();

        verify(movieSearchRepository).saveAll(anyList());
    }

    private Movie createTestMovie() {
        var movie = new Movie();
        movie.setId(1L);
        movie.setTitle("Test Movie");
        movie.setDescription("A test movie description");
        movie.setGenre("Action");
        movie.setDirector("Director");
        movie.setCast("Actor1, Actor2");
        movie.setReleaseYear(2024);
        movie.setRating(8.5);
        movie.setViewCount(1000L);
        movie.setStatus(MovieStatus.PUBLISHED);
        movie.setCategories(Set.of());
        movie.setCreatedAt(LocalDateTime.now());
        return movie;
    }
}
