package com.chesssense.backend.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Curated position. correctVerdict, explanation and referenceLines are reference data: never
 * expose them before the player's evaluation has been accepted.
 */
@Entity
@Table(name = "positions")
public class Position {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String fen;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(name = "game_phase", nullable = false, length = 20)
    private GamePhase gamePhase;

    @Enumerated(EnumType.STRING)
    @Column(name = "correct_verdict", nullable = false, length = 20)
    private Verdict correctVerdict;

    @Column(nullable = false, columnDefinition = "text")
    private String explanation;

    @ManyToMany
    @JoinTable(
        name = "position_categories",
        joinColumns = @JoinColumn(name = "position_id"),
        inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categories = new HashSet<>();

    /** Accepted reference calculation lines, shared by every player who evaluates this position. */
    @OneToMany(mappedBy = "position", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineIndex ASC")
    private List<PositionReferenceLine> referenceLines = new ArrayList<>();

    public void addReferenceLine(PositionReferenceLine line) {
        line.setPosition(this);
        referenceLines.add(line);
    }

    public Long getId() { return id; }
    public String getFen() { return fen; }
    public void setFen(String fen) { this.fen = fen; }
    public Difficulty getDifficulty() { return difficulty; }
    public void setDifficulty(Difficulty difficulty) { this.difficulty = difficulty; }
    public GamePhase getGamePhase() { return gamePhase; }
    public void setGamePhase(GamePhase gamePhase) { this.gamePhase = gamePhase; }
    public Verdict getCorrectVerdict() { return correctVerdict; }
    public void setCorrectVerdict(Verdict correctVerdict) { this.correctVerdict = correctVerdict; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public Set<Category> getCategories() { return categories; }
    public void setCategories(Set<Category> categories) { this.categories = categories; }
    public List<PositionReferenceLine> getReferenceLines() { return referenceLines; }
}
