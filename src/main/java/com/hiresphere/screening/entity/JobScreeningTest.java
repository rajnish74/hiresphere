package com.hiresphere.screening.entity;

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
@Table(name = "job_screening_tests")
@Getter
@Setter
@NoArgsConstructor
public class JobScreeningTest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long jobId;

    @Column(nullable = false)
    private Long recruiterUserId;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false)
    private int passCutoffPct = 70;

    @Column(nullable = false)
    private int timeLimitMinutes = 10;

    @Column(nullable = false)
    private boolean autoShortlist = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "test", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("questionIndex ASC")
    private List<JobScreeningQuestion> questions = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) this.createdAt = Instant.now();
    }

    public void addQuestion(int idx, String text, String a, String b, String c, String d, String correct) {
        JobScreeningQuestion q = new JobScreeningQuestion();
        q.setTest(this);
        q.setQuestionIndex(idx);
        q.setQuestionText(text);
        q.setOptionA(a);
        q.setOptionB(b);
        q.setOptionC(c);
        q.setOptionD(d);
        q.setCorrectOption(correct);
        this.questions.add(q);
    }
}