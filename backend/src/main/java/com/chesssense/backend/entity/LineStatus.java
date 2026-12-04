package com.chesssense.backend.entity;

/**
 * Outcome of comparing a player's calculation line with the position's accepted reference lines.
 * Independent of whether the verdict was correct.
 */
public enum LineStatus {
    /** The player submitted no line. Never counted as accepted. */
    NOT_SUBMITTED,
    /** The submitted line is exactly equal to one accepted reference line. */
    ACCEPTED,
    /** A legal line was submitted but it matches no accepted reference line. */
    NOT_ACCEPTED
}
