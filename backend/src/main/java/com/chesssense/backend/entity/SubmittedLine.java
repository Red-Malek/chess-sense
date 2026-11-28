package com.chesssense.backend.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "submitted_lines")
public class SubmittedLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_id", nullable = false)
    private Evaluation evaluation;

    @Column(name = "variation_index", nullable = false)
    private int variationIndex;

    @Column(columnDefinition = "text")
    private String comment;

    @OneToMany(mappedBy = "submittedLine", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("plyIndex ASC")
    private List<SubmittedMove> moves = new ArrayList<>();

    public void addMove(SubmittedMove move) {
        move.setSubmittedLine(this);
        moves.add(move);
    }

    public Long getId() { return id; }
    public Evaluation getEvaluation() { return evaluation; }
    public void setEvaluation(Evaluation evaluation) { this.evaluation = evaluation; }
    public int getVariationIndex() { return variationIndex; }
    public void setVariationIndex(int variationIndex) { this.variationIndex = variationIndex; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public List<SubmittedMove> getMoves() { return moves; }
}
