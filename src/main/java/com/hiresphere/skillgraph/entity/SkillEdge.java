package com.hiresphere.skillgraph.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "skill_edges")
@Getter
@NoArgsConstructor
public class SkillEdge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_skill_id", nullable = false)
    private Long sourceSkillId;

    @Column(name = "target_skill_id", nullable = false)
    private Long targetSkillId;

    @Column(name = "relation_type", nullable = false, length = 24)
    private String relationType;

    @Column(nullable = false, precision = 3, scale = 2)
    private BigDecimal weight;
}