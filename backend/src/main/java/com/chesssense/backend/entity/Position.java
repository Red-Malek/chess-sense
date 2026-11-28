package com.chesssense.backend.entity;

import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

/** Curated position. correctVerdict and explanation are reference data: never expose before submission. */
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
}
