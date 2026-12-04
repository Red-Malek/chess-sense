package com.chesssense.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "training_sessions")
public class TrainingSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status = SessionStatus.IN_PROGRESS;

    @Column(name = "requested_position_count", nullable = false)
    private int requestedPositionCount;

    @Column(name = "completed_at")
    private Instant completedAt;

    /** Configuration the session was created with; null = all difficulties. */
    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty_filter", length = 20)
    private Difficulty difficultyFilter;

    /** Null = all game phases. */
    @Enumerated(EnumType.STRING)
    @Column(name = "game_phase_filter", length = 20)
    private GamePhase gamePhaseFilter;

    /** Empty = all categories. */
    @ManyToMany
    @JoinTable(
        name = "training_session_categories",
        joinColumns = @JoinColumn(name = "training_session_id"),
        inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categoryFilter = new HashSet<>();

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Instant getCreatedAt() { return createdAt; }
    public SessionStatus getStatus() { return status; }
    public void setStatus(SessionStatus status) { this.status = status; }
    public int getRequestedPositionCount() { return requestedPositionCount; }
    public void setRequestedPositionCount(int count) { this.requestedPositionCount = count; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public Difficulty getDifficultyFilter() { return difficultyFilter; }
    public void setDifficultyFilter(Difficulty difficultyFilter) { this.difficultyFilter = difficultyFilter; }
    public GamePhase getGamePhaseFilter() { return gamePhaseFilter; }
    public void setGamePhaseFilter(GamePhase gamePhaseFilter) { this.gamePhaseFilter = gamePhaseFilter; }
    public Set<Category> getCategoryFilter() { return categoryFilter; }
    public void setCategoryFilter(Set<Category> categoryFilter) { this.categoryFilter = categoryFilter; }
}
