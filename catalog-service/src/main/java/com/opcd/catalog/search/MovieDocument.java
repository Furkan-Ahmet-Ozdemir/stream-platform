package com.opcd.catalog.search;

import com.opcd.catalog.entity.Movie;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

import java.time.LocalDateTime;
import java.util.List;

@Document(indexName = "movies")
public class MovieDocument {

    @Id
    private Long id;

    @Field(type = FieldType.Text)
    private String title;

    @Field(type = FieldType.Text)
    private String description;

    @Field(type = FieldType.Keyword)
    private String genre;

    @Field(type = FieldType.Text)
    private String director;

    @Field(type = FieldType.Text)
    private String cast;

    @Field(type = FieldType.Integer)
    private Integer releaseYear;

    @Field(type = FieldType.Float)
    private Double rating;

    @Field(type = FieldType.Long)
    private Long viewCount;

    @Field(type = FieldType.Keyword)
    private String status;

    @Field(type = FieldType.Keyword)
    private List<String> categories;

    @Field(type = FieldType.Date)
    private LocalDateTime createdAt;

    public static MovieDocument from(Movie movie) {
        var doc = new MovieDocument();
        doc.id = movie.getId();
        doc.title = movie.getTitle();
        doc.description = movie.getDescription();
        doc.genre = movie.getGenre();
        doc.director = movie.getDirector();
        doc.cast = movie.getCast();
        doc.releaseYear = movie.getReleaseYear();
        doc.rating = movie.getRating();
        doc.viewCount = movie.getViewCount();
        doc.status = movie.getStatus() != null ? movie.getStatus().name() : null;
        doc.categories = movie.getCategories().stream()
                .map(c -> c.getName())
                .toList();
        doc.createdAt = movie.getCreatedAt();
        return doc;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public String getDirector() {
        return director;
    }

    public void setDirector(String director) {
        this.director = director;
    }

    public String getCast() {
        return cast;
    }

    public void setCast(String cast) {
        this.cast = cast;
    }

    public Integer getReleaseYear() {
        return releaseYear;
    }

    public void setReleaseYear(Integer releaseYear) {
        this.releaseYear = releaseYear;
    }

    public Double getRating() {
        return rating;
    }

    public void setRating(Double rating) {
        this.rating = rating;
    }

    public Long getViewCount() {
        return viewCount;
    }

    public void setViewCount(Long viewCount) {
        this.viewCount = viewCount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<String> getCategories() {
        return categories;
    }

    public void setCategories(List<String> categories) {
        this.categories = categories;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
