package com.hiresphere.candidate.ai;

import com.hiresphere.user.entity.Role;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class CandidateAiSettingsRepositoryIntegrationTest {

    private static final Instant T1 = Instant.parse("2026-11-14T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-14T11:00:00Z");

    @Autowired
    private CandidateAiSettingsRepository repository;
    @Autowired
    private UserRepository userRepository;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        String tag = "zt" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        alice = newUser(tag + "-a@test.com");
        bob = newUser(tag + "-b@test.com");
    }

    private User newUser(String email) {
        User u = new User();
        u.setFullName("User " + email);
        u.setEmail(email);
        u.setPasswordHash("x");
        u.setRole(Role.CANDIDATE);
        return userRepository.saveAndFlush(u);
    }

    @Test
    void thereShouldBeNoRowUntilTheCandidateChooses() {
        assertThat(repository.findById(alice.getId())).isEmpty();
    }

    @Test
    void upsertShouldInsertThenUpdateTheSameRow() {
        repository.upsert(alice.getId(), true, T1);
        assertThat(repository.findById(alice.getId()).orElseThrow().isAllowAiReview()).isTrue();

        repository.upsert(alice.getId(), false, T2);

        CandidateAiSettings saved = repository.findById(alice.getId()).orElseThrow();
        assertThat(saved.isAllowAiReview()).isFalse();
        assertThat(saved.getUpdatedAt()).isEqualTo(T2);
        assertThat(repository.count()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void oneCandidatesChoiceShouldNeverChangeAnothers() {
        repository.upsert(alice.getId(), true, T1);
        repository.upsert(bob.getId(), false, T1);

        assertThat(repository.findById(alice.getId()).orElseThrow().isAllowAiReview()).isTrue();
        assertThat(repository.findById(bob.getId()).orElseThrow().isAllowAiReview()).isFalse();
    }
}