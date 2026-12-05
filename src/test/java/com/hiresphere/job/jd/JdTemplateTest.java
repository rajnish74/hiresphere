package com.hiresphere.job.jd;

import com.hiresphere.job.entity.WorkMode;
import com.hiresphere.job.language.InclusiveLanguageChecker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JdTemplateTest {

    @Test
    void shouldBuildTheOutlineFromTheBriefAndNothingElse() {
        JdDraft d = JdTemplate.build(new JdBrief("Java Backend Developer", JdLevel.MID, List.of("Java", "Spring Boot"), 3,
                WorkMode.HYBRID, "Pune", List.of("Build hiring APIs", "Mentor juniors")));

        assertThat(d.about()).isEqualTo(
                "We are hiring for the role of Mid-level Java Backend Developer in Pune (hybrid). You will work with Java and Spring Boot.");
        assertThat(d.responsibilities()).containsExactly("Build hiring APIs", "Mentor juniors");
        assertThat(d.requirements()).containsExactly("At least 3 years of experience.", "Experience with Java.",
                "Experience with Spring Boot.");
        assertThat(d.niceToHave()).isEmpty();
    }

    @Test
    void aTitleAloneShouldGiveAShortAboutAndNoInventedSections() {
        JdDraft d = JdTemplate.build(new JdBrief("Office Assistant", null, null, null, null, null, null));

        assertThat(d.about()).isEqualTo("We are hiring for the role of Office Assistant.");
        assertThat(d.responsibilities()).isEmpty();
        assertThat(d.requirements()).isEmpty();
    }

    @Test
    void oneYearShouldNotBePluralAndZeroYearsShouldAddNoLine() {
        assertThat(JdTemplate.build(new JdBrief("Dev", JdLevel.INTERN, null, 1, WorkMode.ONSITE, null, null)).requirements())
                .containsExactly("At least 1 year of experience.");
        assertThat(JdTemplate.build(new JdBrief("Dev", null, null, 0, WorkMode.REMOTE, null, null)).requirements()).isEmpty();
    }

    @Test
    void theModesShouldBeWrittenNaturally() {
        assertThat(JdTemplate.build(new JdBrief("Dev", null, null, null, WorkMode.REMOTE, null, null)).about()).endsWith("(remote).");
        assertThat(JdTemplate.build(new JdBrief("Dev", null, null, null, WorkMode.ONSITE, null, null)).about()).endsWith("(on-site).");
    }

    @Test
    void threeSkillsShouldReadAsAListWithAnd() {
        assertThat(JdTemplate.build(new JdBrief("Dev", null, List.of("Alpha", "Bravo", "Charlie"), null, null, null, null)).about())
                .endsWith("You will work with Alpha, Bravo and Charlie.");
    }

    @Test
    void anOutlineFromACleanBriefShouldPassTheLanguageCheck() {
        JdDraft d = JdTemplate.build(new JdBrief("Java Backend Developer", JdLevel.MID, List.of("Java", "Spring Boot"), 3,
                WorkMode.HYBRID, "Pune", List.of("Build hiring APIs", "Mentor juniors")));

        assertThat(InclusiveLanguageChecker.check(JdText.assemble(d)).flags()).isEmpty();
    }
}