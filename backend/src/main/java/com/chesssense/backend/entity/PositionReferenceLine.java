package com.chesssense.backend.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/** An accepted reference calculation line of a position. Shared by all players. */
@Entity
@Table(name = "position_reference_lines")
public class PositionReferenceLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "position_id", nullable = false)
    private Position position;

    @Column(name = "line_index", nullable = false)
    private int lineIndex;

    @Column(columnDefinition = "text")
    private String comment;

    @OneToMany(mappedBy = "referenceLine", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("plyIndex ASC")
    private List<PositionReferenceMove> moves = new ArrayList<>();

    public void addMove(PositionReferenceMove move) {
        move.setReferenceLine(this);
        moves.add(move);
    }

    /** Normalized UCI moves in order. */
    public List<String> uciMoves() {
        return moves.stream().map(PositionReferenceMove::getUciMove).toList();
    }

    public Long getId() { return id; }
    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }
    public int getLineIndex() { return lineIndex; }
    public void setLineIndex(int lineIndex) { this.lineIndex = lineIndex; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public List<PositionReferenceMove> getMoves() { return moves; }
}
