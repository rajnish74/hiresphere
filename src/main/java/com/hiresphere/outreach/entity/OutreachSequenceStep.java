package com.hiresphere.outreach.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "outreach_sequence_steps")
@Getter
@Setter
public class OutreachSequenceStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sequence_id", nullable = false)
    private Long sequenceId;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(name = "delay_days", nullable = false)
    private int delayDays;

    @Column(name = "subject_template", nullable = false, length = 250)
    private String subjectTemplate;

    @Column(name = "body_template", nullable = false, columnDefinition = "text")
    private String bodyTemplate;

    public OutreachSequenceStep() {
    }
}