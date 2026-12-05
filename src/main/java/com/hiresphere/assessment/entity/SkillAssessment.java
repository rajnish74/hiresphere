package com.hiresphere.assessment.entity;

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
@Table(name = "skill_assessments")
@Getter
@Setter
@NoArgsConstructor
public class SkillAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long candidateUserId;

    @Column(nullable = false, length = 80)
    private String skillTopic;

    @Column(nullable = false, length = 20)
    private String difficulty;

    @Column(nullable = false)
    private int totalQuestions;

    private Integer correctCount;
    private Integer scorePct;

    @Column(nullable = false)
    private boolean passed = false;

    @Column(nullable = false)
    private int timeLimitSeconds = 300;

    @Column(nullable = false, length = 20)
    private String status = "IN_PROGRESS";

    @Column(nullable = false, updatable = false)
    private Instant startedAt;

    private Instant completedAt;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("questionIndex ASC")
    private List<SkillAssessmentQuestion> questions = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (this.startedAt == null) {
            this.startedAt = Instant.now();
        }
    }

    public void addQuestion(int idx, String text, String a, String b, String c, String d,
                            String correct, String explanation) {
        SkillAssessmentQuestion q = new SkillAssessmentQuestion();
        q.setAssessment(this);
        q.setQuestionIndex(idx);
        q.setQuestionText(text);
        q.setOptionA(a);
        q.setOptionB(b);
        q.setOptionC(c);
        q.setOptionD(d);
        q.setCorrectOption(correct);
        q.setExplanation(explanation);
        this.questions.add(q);
    }
}