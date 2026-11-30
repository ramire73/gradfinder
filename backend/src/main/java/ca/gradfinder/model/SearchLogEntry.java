package ca.gradfinder.model;

import java.time.Instant;

/** One search a user made: what they typed and when. */
public record SearchLogEntry(String query, Instant searchedAt) {}
