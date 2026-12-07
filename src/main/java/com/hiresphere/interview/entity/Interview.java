package com.hiresphere.interview.entity;

import com.hiresphere.common.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "interviews")
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
public class Interview extends BaseEntity {

    @Column(nullable = false, updatable = false)
    private Long applicationId;

    @Column(nullable = false, updatable = false)
    private Long recruiterUserId;

    @Column(nullable = false, updatable = false)
    private Long candidateUserId;

    @Column(nullable = false, length = 150)
    private String jobTitle;

    @Column(nullable = false, length = 100)
    private String candidateName;

    @Column(nullable = false, length = 120)
    private String roundTitle;

    @Column(name = "room_code", nullable = false, unique = true, length = 32)
    private String roomCode;

    @Column(length = 500)
    private String meetingLink;

    @Column(columnDefinition = "text")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InterviewStatus status = InterviewStatus.PROPOSED;

    private Long confirmedSlotId;

    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("startsAt ASC")
    private List<InterviewSlot> slots = new ArrayList<>();

    public void addSlot(Instant startsAt, Instant endsAt) {
        InterviewSlot slot = new InterviewSlot();
        slot.setInterview(this);
        slot.setStartsAt(startsAt);
        slot.setEndsAt(endsAt);
        slot.setSelected(false);
        this.slots.add(slot);
    }
}