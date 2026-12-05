package com.hiresphere.semantic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "job_embeddings")
@Getter
@Setter
@NoArgsConstructor
public class JobEmbedding {

    @Id
    private Long jobId;

    @Column(nullable = false, length = 64)
    private String contentHash;

    @Column(nullable = false, length = 64)
    private String modelName;

    @Column(nullable = false, columnDefinition = "text")
    private String vectorCsv;

    @Column(nullable = false)
    private Instant updatedAt;
}