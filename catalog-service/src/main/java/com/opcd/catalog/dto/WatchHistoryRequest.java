package com.opcd.catalog.dto;

import jakarta.validation.constraints.NotNull;

public record WatchHistoryRequest(
        @NotNull(message = "Movie ID is required") Long movieId,
        Integer stoppedAt,
        Integer duration
) {}
