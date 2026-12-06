package com.hiresphere.team;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "company_team_members")
@Getter
@Setter
@NoArgsConstructor
public class CompanyTeamMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "member_email", nullable = false, length = 150)
    private String memberEmail;

    @Column(name = "member_name", length = 120)
    private String memberName;

    @Enumerated(EnumType.STRING)
    @Column(name = "team_role", nullable = false, length = 30)
    private CompanyMemberRole teamRole;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "invite_token", length = 80, unique = true)
    private String inviteToken;

    @Column(name = "invited_by_user_id", nullable = false)
    private Long invitedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "accepted_at")
    private Instant acceptedAt;
}