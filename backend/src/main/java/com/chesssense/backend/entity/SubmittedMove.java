package com.chesssense.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "submitted_moves")
public class SubmittedMove {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_line_id", nullable = false)
    private SubmittedLine submittedLine;

    @Column(name = "ply_index", nullable = false)
    private int plyIndex;

    @Column(name = "uci_move", nullable = false, length = 5)
    private String uciMove;

    @Column(name = "san_move", nullable = false, length = 16)
    private String sanMove;

    @Column(name = "resulting_fen", length = 100)
    private String resultingFen;

    public Long getId() { return id; }
    public SubmittedLine getSubmittedLine() { return submittedLine; }
    public void setSubmittedLine(SubmittedLine submittedLine) { this.submittedLine = submittedLine; }
    public int getPlyIndex() { return plyIndex; }
    public void setPlyIndex(int plyIndex) { this.plyIndex = plyIndex; }
    public String getUciMove() { return uciMove; }
    public void setUciMove(String uciMove) { this.uciMove = uciMove; }
    public String getSanMove() { return sanMove; }
    public void setSanMove(String sanMove) { this.sanMove = sanMove; }
    public String getResultingFen() { return resultingFen; }
    public void setResultingFen(String resultingFen) { this.resultingFen = resultingFen; }
}
