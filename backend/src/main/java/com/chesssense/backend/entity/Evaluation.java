package com.chesssense.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "evaluations")
public class Evaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_position_id", nullable = false, unique = true)
    private SessionPosition sessionPosition;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_verdict", nullable = false, length = 20)
    private Verdict userVerdict;

    /** SMALLINT in the database; allowed range 50-100 (enforced by CHECK and by the service). */
    @Column(nullable = false)
    private short confidence;

    /** Optional: seconds the player spent on this position. */
    @Column(name = "seconds_spent")
    private Integer secondsSpent;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @OneToMany(mappedBy = "evaluation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("variationIndex ASC")
    private List<SubmittedLine> lines = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (submittedAt == null) submittedAt = Instant.now();
    }

    public void addLine(SubmittedLine line) {
        line.setEvaluation(this);
        lines.add(line);
    }

    public Long getId() { return id; }
    public SessionPosition getSessionPosition() { return sessionPosition; }
    public void setSessionPosition(SessionPosition sessionPosition) { this.sessionPosition = sessionPosition; }
    public Verdict getUserVerdict() { return userVerdict; }
    public void setUserVerdict(Verdict userVerdict) { this.userVerdict = userVerdict; }
    public short getConfidence() { return confidence; }
    public void setConfidence(short confidence) { this.confidence = confidence; }
    public Integer getSecondsSpent() { return secondsSpent; }
    public void setSecondsSpent(Integer secondsSpent) { this.secondsSpent = secondsSpent; }
    public Instant getSubmittedAt() { return submittedAt; }
    public List<SubmittedLine> getLines() { return lines; }
}
