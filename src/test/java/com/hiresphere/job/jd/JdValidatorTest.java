package com.hiresphere.job.jd;

import com.hiresphere.job.entity.WorkMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JdValidatorTest {

    private static final JdBrief BRIEF = new JdBrief("Java Backend Developer", JdLevel.MID,
            List.of("Java", "Spring Boot", "PostgreSQL"), 3, WorkMode.HYBRID, "Pune",
            List.of("Build hiring APIs", "Mentor juniors"));
    private static final String SHEET = JdFactSheet.build(BRIEF);

    private final JdValidator validator = new JdValidator(
            () -> List.of("Java", "Spring Boot", "PostgreSQL", "Docker", "Kubernetes", "React", "Go"));

    private static final String ABOUT = "You will build and run services for a hiring platform in Pune. The role is hybrid and works closely with the product team.";
    private static final List<String> RESP = List.of("Design and build REST APIs with Java and Spring Boot.",
            "Model and query data in PostgreSQL.", "Review code and mentor junior teammates.");
    private static final List<String> REQ = List.of("At least 3 years of experience building backend services.",
            "Solid knowledge of Java and Spring Boot.", "Good working knowledge of PostgreSQL.");
    private static final List<String> NICE = List.of("Experience with hiring or HR software.");

    private JdValidator.Outcome check(String about, List<String> resp, List<String> req, List<String> nice) {
        return validator.validate(about, resp, req, nice, SHEET);
    }

    private JdValidator.Outcome withReq(String sentence) {
        return check(ABOUT, RESP, List.of(sentence, REQ.get(1), REQ.get(2)), NICE);
    }

    private static final String JAVA_ABOUT = "You will build services for a hiring platform.";
    private static final List<String> JAVA_RESP = List.of("Build and run services with Java.",
            "Review code with the team.", "Write tests for the services.");

    private void assertRejected(JdValidator.Outcome outcome, String reasonPart) {
        assertThat(outcome.ok()).isFalse();
        assertThat(outcome.problem()).contains(reasonPart);
        assertThat(outcome.draft()).isNull();
    }

    // ---------- sahi jawab ----------

    @Test
    void aGoodDraftShouldPassAndComeBackTidied() {
        JdValidator.Outcome o = check("  " + ABOUT + "  ", RESP, REQ, List.of("Experience with hiring or HR software.", "  "));

        assertThat(o.ok()).isTrue();
        assertThat(o.draft().about()).isEqualTo(ABOUT);
        assertThat(o.draft().responsibilities()).isEqualTo(RESP);
        assertThat(o.draft().niceToHave()).containsExactly("Experience with hiring or HR software.");   // khali item hat gaya
    }

    @Test
    void niceToHaveMayBeMissingOrNull() {
        assertThat(check(ABOUT, RESP, REQ, null).ok()).isTrue();
        assertThat(check(ABOUT, RESP, REQ, List.of()).ok()).isTrue();
    }

    @Test
    void numbersTheRecruiterWroteThemselvesShouldBeAllowed() {
        JdBrief brief = new JdBrief("Java Dev", null, List.of("Java 21"), null, null, null,
                List.of("Handle 10 million requests a day"));
        List<String> resp = List.of("Build and run services with Java 21.", "Handle 10 million requests a day.",
                "Review code with the team.");
        List<String> req = List.of("Hands-on work with Java 21.", "Experience at a scale of 10 million requests a day.",
                "Good testing habits.");

        assertThat(validator.validate(JAVA_ABOUT, resp, req, NICE, JdFactSheet.build(brief)).ok()).isTrue();
    }

    @Test
    void aLowSeverityWordingIsAllowedButMediumAndHighAreNot() {
        assertThat(withReq("You enjoy being a rockstar at shipping software.").ok()).isTrue();   // LOW: report mein dikhega
    }

    // ---------- ghadhe hue numbers, pay aur skills ----------

    @Test
    void anInventedNumberShouldBeRejected() {
        assertRejected(withReq("At least 5 years of experience."), "invented number 5");
        assertRejected(check("You will join a team of 40 engineers in Pune.", RESP, REQ, NICE), "invented number 40");
    }

    @Test
    void payAndBenefitsThatAreNotInTheBriefShouldBeRejected() {
        assertRejected(withReq("Competitive salary and benefits."), "salary");
        assertRejected(withReq("You get a yearly bonus."), "bonus");
        assertRejected(withReq("Health insurance is included."), "insurance");
        assertRejected(withReq("Earn \u20B9 per task."), "money");
    }

    @Test
    void payWordsShouldBeAllowedWhenTheRecruiterUsedThemFirst() {
        JdBrief brief = new JdBrief("Java Dev", null, List.of("Java"), null, null, null, List.of("Annual salary review"));
        List<String> req = List.of("Experience with Java.", "Comfortable discussing the salary review.", "Good testing habits.");

        assertThat(validator.validate(JAVA_ABOUT, JAVA_RESP, req, NICE, JdFactSheet.build(brief)).ok()).isTrue();
    }

    @Test
    void aSkillThatIsNotInTheBriefShouldBeRejected() {
        assertRejected(withReq("Experience with Docker."), "Docker");
        assertRejected(check(ABOUT, List.of("Deploy on Kubernetes.", RESP.get(1), RESP.get(2)), REQ, NICE), "Kubernetes");
    }

    @Test
    void ordinaryWordsThatAreAlsoSkillNamesShouldNotCauseARejection() {
        assertThat(withReq("Ability to go from idea to a working service.").ok()).isTrue();
    }

    @Test
    void remoteWorkShouldBeRejectedUnlessTheBriefAllowsIt() {
        JdBrief onsite = new JdBrief("Java Dev", null, List.of("Java"), null, WorkMode.ONSITE, "Pune", null);
        List<String> req = List.of("Experience with Java.", "You can work remotely when needed.", "Good testing habits.");

        assertRejected(validator.validate(JAVA_ABOUT, JAVA_RESP, req, NICE, JdFactSheet.build(onsite)), "remote");
        assertThat(check(ABOUT, RESP, List.of("Experience with Java.", "You can work remotely twice a week.", REQ.get(2)), NICE).ok())
                .isTrue();   // asli BRIEF hybrid hai
    }

    // ---------- khatarnak ya bekaar text ----------

    @Test
    void markupLinksContactDetailsAndSymbolsShouldBeRejected() {
        assertRejected(withReq("**Strong** Java skills."), "'*'");
        assertRejected(withReq("Mail hr@acme.com to apply."), "'@'");
        assertRejected(withReq("See https://acme.com/jobs."), "link");
        assertRejected(withReq("See www.acme.com."), "link");
        assertRejected(withReq("Call 98765 43210 to apply."), "contact details");
        assertRejected(withReq("A great team \uD83D\uDE00."), "emoji");
    }

    @Test
    void textThatIsNotMostlyEnglishShouldBeRejected() {
        assertRejected(withReq("आपके पास Java का अच्छा अनुभव होना चाहिए"), "English");
    }

    // ---------- bhedbhav wali bhasha ----------

    @Test
    void wordingThatCanExcludePeopleShouldBeRejected() {
        assertRejected(withReq("He will report to the engineering manager."), "exclude people");
        assertRejected(withReq("Male candidates only."), "exclude people");
        assertRejected(withReq("Young and energetic team members."), "exclude people");
        assertRejected(check("A native English speaker is needed for this role in Pune.", RESP, REQ, NICE), "exclude people");
    }

    // ---------- shape ----------

    @Test
    void anEmptyAboutShouldBeRejected() {
        assertRejected(check("  ", RESP, REQ, NICE), "about");
        assertRejected(check(null, RESP, REQ, NICE), "about");
    }

    @Test
    void theNumberOfItemsShouldBeInRange() {
        assertRejected(check(ABOUT, RESP.subList(0, 2), REQ, NICE), "responsibilities");
        assertRejected(check(ABOUT, null, REQ, NICE), "responsibilities");
        assertRejected(check(ABOUT, RESP, REQ.subList(0, 2), NICE), "requirements");
        assertRejected(check(ABOUT, RESP, List.of("a1.", "b1.", "c1.", "d1.", "e1.", "f1.", "g1.", "h1.", "i1."), NICE), "requirements");
        assertRejected(check(ABOUT, RESP, REQ, List.of("a.", "b.", "c.", "d.", "e.", "f.")), "nice-to-have");
    }

    @Test
    void sectionsThatAreTooLongShouldBeRejected() {
        assertRejected(check("word ".repeat(150), RESP, REQ, NICE), "too long");
        assertRejected(withReq("word ".repeat(50)), "too long");
    }

    @Test
    void aHashInsideASkillNameIsFineButAHeadingOrHashtagIsNot() {
        assertThat(withReq("Strong C# and F# skills.").ok()).isTrue();
        assertRejected(withReq("# Requirements"), "'#'");
        assertRejected(withReq("Join us #hiring today."), "'#'");
    }
}