package com.chesssense.backend.entity;

import jakarta.persistence.*;

/** One ply of a reference line. */
@Entity
@Table(name = "position_reference_moves")
public class PositionReferenceMove {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reference_line_id", nullable = false)
    private PositionReferenceLine referenceLine;

    @Column(name = "ply_index", nullable = false)
    private int plyIndex;

    @Column(name = "uci_move", nullable = false, length = 5)
    private String uciMove;

    @Column(name = "san_move", nullable = false, length = 16)
    private String sanMove;

    public Long getId() { return id; }
    public PositionReferenceLine getReferenceLine() { return referenceLine; }
    public void setReferenceLine(PositionReferenceLine referenceLine) { this.referenceLine = referenceLine; }
    public int getPlyIndex() { return plyIndex; }
    public void setPlyIndex(int plyIndex) { this.plyIndex = plyIndex; }
    public String getUciMove() { return uciMove; }
    public void setUciMove(String uciMove) { this.uciMove = uciMove; }
    public String getSanMove() { return sanMove; }
    public void setSanMove(String sanMove) { this.sanMove = sanMove; }
}
