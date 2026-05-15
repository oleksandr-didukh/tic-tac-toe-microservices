package com.tictactoe.gamesession.session.repository;

import com.tictactoe.gamesession.session.Player;
import com.tictactoe.gamesession.session.SessionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sessions")
@Getter
@Setter
public class SessionEntity {
    @Id
    private String id;
    
    private int boardSize;
    
    @Enumerated(EnumType.STRING)
    private SessionStatus status;
    
    @Enumerated(EnumType.STRING)
    private Player currentPlayer;

    @Column(length = 1000)
    private String failureReason;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "session_moves", joinColumns = @JoinColumn(name = "session_id"))
    private List<MoveEmbeddable> moves = new ArrayList<>();

    @Version
    private Long version;
}
