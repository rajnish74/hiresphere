package com.hiresphere.job.jd;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JdTextTest {

    @Test
    void shouldWriteEachSectionWithItsHeadingAndDashes() {
        String text = JdText.assemble(new JdDraft("About text.", List.of("One", "Two"), List.of("Three"), List.of("Four")));

        assertThat(text).isEqualTo("""
                About the role
                About text.

                Responsibilities
                - One
                - Two

                Requirements
                - Three

                Nice to have
                - Four""");
    }

    @Test
    void emptySectionsShouldBeLeftOutEntirely() {
        String text = JdText.assemble(new JdDraft("About text.", List.of(), List.of("Three"), List.of()));

        assertThat(text).isEqualTo("About the role\nAbout text.\n\nRequirements\n- Three");
        assertThat(JdText.assemble(new JdDraft("Only about.", null, null, null))).isEqualTo("About the role\nOnly about.");
    }
}