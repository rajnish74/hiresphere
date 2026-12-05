package com.hiresphere.mockinterview.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "mock_interviews")
@Getter
@Setter
@NoArgsConstructor
public class MockInterviewSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long candidateUserId;

    private Long jobId;

    @Column(nullable = false, length = 150)
    private String roleTitle;

    @Column(nullable = false, length = 20)
    private String difficulty;

    @Column(nullable = false, length = 20)
    private String status = "IN_PROGRESS";

    private Integer overallScore;
    private Integer technicalScore;
    private Integer clarityScore;
    private Integer communicationScore;

    @Column(columnDefinition = "text")
    private String finalSummary;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant completedAt;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("turnNumber ASC")
    private List<MockInterviewTurn> turns = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public void addTurn(int turnNumber, String topic, String question) {
        MockInterviewTurn turn = new MockInterviewTurn();
        turn.setSession(this);
        turn.setTurnNumber(turnNumber);
        turn.setTopic(topic);
        turn.setQuestion(question);
        this.turns.add(turn);
    }
}