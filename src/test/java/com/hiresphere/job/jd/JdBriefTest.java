package com.hiresphere.job.jd;

import com.hiresphere.job.entity.WorkMode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class JdBriefTest {

    private JdBrief brief(String title, List<String> skills, Integer years, String location, List<String> highlights) {
        return new JdBrief(title, null, skills, years, WorkMode.ONSITE, location, highlights);
    }

    @Test
    void shouldCleanTidyAndKeepEverythingOnOneLine() {
        JdBrief b = brief("  Java \u200B Dev\n", List.of(" Java ", "java", "SPRING   boot", "", "  "), 3, "  Pune \n",
                List.of("Build\nAPIs", "build apis"));

        assertThat(b.title()).isEqualTo("Java Dev");
        assertThat(b.skills()).containsExactly("Java", "SPRING boot");
        assertThat(b.location()).isEqualTo("Pune");
        assertThat(b.highlights()).containsExactly("Build APIs");
    }

    @Test
    void yearsShouldBeKeptInARealisticRange() {
        assertThat(brief("Dev", null, 99, null, null).minExperienceYears()).isEqualTo(40);
        assertThat(brief("Dev", null, -5, null, null).minExperienceYears()).isZero();
        assertThat(brief("Dev", null, null, null, null).minExperienceYears()).isNull();
    }

    @Test
    void listsShouldBeCappedAtTheLimits() {
        List<String> skills = IntStream.range(0, 20).mapToObj(i -> "Skill" + i).toList();
        List<String> points = IntStream.range(0, 12).mapToObj(i -> "Point" + i).toList();

        JdBrief b = brief("Dev", skills, null, null, points);

        assertThat(b.skills()).hasSize(JdBrief.MAX_SKILLS);
        assertThat(b.highlights()).hasSize(JdBrief.MAX_HIGHLIGHTS);
    }

    @Test
    void missingPartsShouldBecomeEmptyOrNullAndABlankTitleStaysEmptyWithoutAnException() {
        JdBrief b = brief("\u200B  ", null, null, "   ", null);

        assertThat(b.title()).isEmpty();
        assertThat(b.skills()).isEmpty();
        assertThat(b.highlights()).isEmpty();
        assertThat(b.location()).isNull();
        assertThat(brief("Dev", Arrays.asList(null, "Java"), null, null, null).skills()).containsExactly("Java");
    }

    @Test
    void markerLookAlikesShouldBeDefused() {
        assertThat(brief("Dev <<<<<< END >>>>>>", null, null, null, null).title()).isEqualTo("Dev << END >>");
    }
}