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

    @Column(nullable = false, length = 255)
    private String source = "manual";

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(length = 255)
    private String license;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private VerificationStatus verificationStatus = VerificationStatus.UNVERIFIED;

    @Column(name = "verification_notes", columnDefinition = "text")
    private String verificationNotes;

    @Column(name = "engine_name", length = 100)
    private String engineName;

    @Column(name = "engine_depth")
    private Integer engineDepth;

    /** Engine score in centipawns from White's point of view. */
    @Column(name = "engine_eval_cp")
    private Integer engineEvalCp;

    /** Mate in N from White's point of view (negative: Black mates). */
    @Column(name = "engine_mate")
    private Integer engineMate;

    /** Engine principal variation, UCI moves separated by spaces. */
    @Column(name = "engine_pv", columnDefinition = "text")
    private String enginePv;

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
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getLicense() { return license; }
    public void setLicense(String license) { this.license = license; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(VerificationStatus status) { this.verificationStatus = status; }
    public String getVerificationNotes() { return verificationNotes; }
    public void setVerificationNotes(String verificationNotes) { this.verificationNotes = verificationNotes; }
    public String getEngineName() { return engineName; }
    public void setEngineName(String engineName) { this.engineName = engineName; }
    public Integer getEngineDepth() { return engineDepth; }
    public void setEngineDepth(Integer engineDepth) { this.engineDepth = engineDepth; }
    public Integer getEngineEvalCp() { return engineEvalCp; }
    public void setEngineEvalCp(Integer engineEvalCp) { this.engineEvalCp = engineEvalCp; }
    public Integer getEngineMate() { return engineMate; }
    public void setEngineMate(Integer engineMate) { this.engineMate = engineMate; }
    public String getEnginePv() { return enginePv; }
    public void setEnginePv(String enginePv) { this.enginePv = enginePv; }
}
