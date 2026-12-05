package com.hiresphere.ai.skills;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InventedSkillCheckTest {

    private static final List<String> KNOWN = List.of("Java", "Docker", "Kubernetes", "Go", "Rust", "C++");
    private static final String ALLOWED = "skills: Java; Docker";

    @Test
    void aKnownSkillThatIsNotAllowedShouldBeFound() {
        assertThat(InventedSkillCheck.find("You will use Kubernetes daily.", ALLOWED, KNOWN)).contains("Kubernetes");
    }

    @Test
    void skillsThatAreAllowedAnyCaseShouldPass() {
        assertThat(InventedSkillCheck.find("You will use Java and Docker.", ALLOWED, KNOWN)).isEmpty();
        assertThat(InventedSkillCheck.find("Java and DOCKER.", "skills: java; docker", KNOWN)).isEmpty();
    }

    @Test
    void ordinaryEnglishWordsThatAreAlsoSkillNamesShouldBeIgnored() {
        assertThat(InventedSkillCheck.find("Go ahead and learn Rust over time.", ALLOWED, KNOWN)).isEmpty();
    }

    @Test
    void wholeWordsOnlyAndOddListsShouldNotBreakIt() {
        assertThat(InventedSkillCheck.find("JavaScript is fine.", "skills: JavaScript", List.of("Java"))).isEmpty();
        assertThat(InventedSkillCheck.find("Systems in C++ are fast.", ALLOWED, KNOWN)).contains("C++");
        assertThat(InventedSkillCheck.find("Anything", ALLOWED, null)).isEmpty();
        assertThat(InventedSkillCheck.find("Anything", ALLOWED, Arrays.asList(null, "", " ", "X"))).isEmpty();
    }
}