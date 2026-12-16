package com.hiresphere.behavioral.service;

import com.hiresphere.behavioral.dto.BehavioralScenarioDto;
import com.hiresphere.behavioral.dto.BehavioralScenarioDto.OptionDto;

import java.util.*;

public final class BehavioralScenarioBank {

    private BehavioralScenarioBank() {}

    public record Weights(int ownership, int collaboration, int adaptability, int communication, int execution) {}

    public record EvaluationResult(
            int ownership,
            int collaboration,
            int adaptability,
            int communication,
            int execution,
            int overallFit,
            String archetype,
            String summary,
            List<String> probeQuestions
    ) {}

    private record ScenarioDef(int id, String theme, String prompt, Map<String, String> options, Map<String, Weights> weights) {}

    private static final List<ScenarioDef> SCENARIOS = List.of(
            new ScenarioDef(
                    1,
                    "Release Under Pressure",
                    "Two hours before a major launch, you uncover an edge-case bug affecting ~5% of users. The PM wants to ship on time.",
                    linked(
                            "A", "Quantify user impact, propose a 30-min hotfix or feature-flag fallback, and align with the PM on a clear go/no-go.",
                            "B", "Ship immediately to hit the deadline and open a follow-up ticket for next sprint.",
                            "C", "Unilaterally block the release until the bug is 100% rewritten without looping in product.",
                            "D", "Wait for your manager to decide before investigating a workaround."
                    ),
                    Map.of(
                            "A", new Weights(95, 88, 85, 95, 92),
                            "B", new Weights(55, 65, 70, 60, 82),
                            "C", new Weights(80, 45, 50, 48, 68),
                            "D", new Weights(45, 68, 60, 62, 50)
                    )
            ),
            new ScenarioDef(
                    2,
                    "Code Review Disagreement",
                    "A senior teammate leaves a sharp comment rejecting your PR's architecture right before code freeze.",
                    linked(
                            "A", "Request a quick 10-min sync to understand their concerns, compare tradeoffs with data, and converge on the best path.",
                            "B", "Immediately rewrite everything their way without asking why, just to merge faster.",
                            "C", "Defend your design in a long comment thread until they back down.",
                            "D", "Ask another engineer to approve the PR instead to bypass the disagreement."
                    ),
                    Map.of(
                            "A", new Weights(88, 96, 88, 94, 86),
                            "B", new Weights(58, 72, 75, 55, 78),
                            "C", new Weights(72, 42, 48, 52, 60),
                            "D", new Weights(40, 35, 50, 42, 65)
                    )
            ),
            new ScenarioDef(
                    3,
                    "Ambiguous Requirements",
                    "You are assigned a high-priority feature with a 1-paragraph spec and conflicting stakeholder expectations.",
                    linked(
                            "A", "Write a short 1-page RFC listing assumptions & open questions, align stakeholders quickly, and start with a vertical slice.",
                            "B", "Start coding your best guess immediately and adjust later if stakeholders complain.",
                            "C", "Pause all work until product writes a complete, signed-off specification.",
                            "D", "Build only the easiest part of the feature and leave the ambiguous parts out."
                    ),
                    Map.of(
                            "A", new Weights(92, 86, 95, 94, 90),
                            "B", new Weights(65, 52, 78, 48, 82),
                            "C", new Weights(50, 65, 45, 68, 45),
                            "D", new Weights(52, 60, 58, 55, 64)
                    )
            ),
            new ScenarioDef(
                    4,
                    "Team Velocity vs. Personal Tasks",
                    "A newer teammate is stuck on a production blocker, while you have a tight deadline on your own sprint deliverable.",
                    linked(
                            "A", "Timebox 20 minutes to unblock them with clear debugging steps, and communicate any timeline impact early.",
                            "B", "Take over their entire ticket yourself and let your own deliverable slip silently.",
                            "C", "Tell them you are busy and suggest they figure it out or ask someone else.",
                            "D", "Drop your work completely for the day without updating the sprint board."
                    ),
                    Map.of(
                            "A", new Weights(90, 95, 86, 92, 90),
                            "B", new Weights(72, 76, 65, 50, 62),
                            "C", new Weights(62, 38, 55, 48, 78),
                            "D", new Weights(55, 78, 60, 45, 48)
                    )
            ),
            new ScenarioDef(
                    5,
                    "Post-Incident Ownership",
                    "A config change you merged causes a 15-minute checkout outage in production.",
                    linked(
                            "A", "Immediately roll back, communicate status transparently, and lead a blameless postmortem with automated guardrails.",
                            "B", "Quietly push a quick patch without mentioning it was caused by your change.",
                            "C", "Explain that QA and code reviewers should have caught the config issue.",
                            "D", "Roll back the change and move on without documenting root cause."
                    ),
                    Map.of(
                            "A", new Weights(98, 90, 88, 95, 92),
                            "B", new Weights(35, 42, 55, 35, 65),
                            "C", new Weights(32, 35, 45, 45, 52),
                            "D", new Weights(62, 60, 64, 52, 72)
                    )
            )
    );

    public static List<BehavioralScenarioDto> publicScenarios() {
        return SCENARIOS.stream()
                .map(s -> new BehavioralScenarioDto(
                        s.id,
                        s.theme,
                        s.prompt,
                        s.options.entrySet().stream()
                                .map(e -> new OptionDto(e.getKey(), e.getValue()))
                                .toList()
                ))
                .toList();
    }

    public static EvaluationResult evaluate(Map<Integer, String> answers) {
        int sumOwn = 0, sumCol = 0, sumAdp = 0, sumCom = 0, sumExe = 0;
        int counted = 0;

        for (ScenarioDef s : SCENARIOS) {
            String choice = answers.get(s.id);
            if (choice == null) continue;
            Weights w = s.weights.get(choice.trim().toUpperCase(Locale.ROOT));
            if (w == null) continue;
            sumOwn += w.ownership;
            sumCol += w.collaboration;
            sumAdp += w.adaptability;
            sumCom += w.communication;
            sumExe += w.execution;
            counted++;
        }

        if (counted == 0) {
            return new EvaluationResult(50, 50, 50, 50, 50, 50, "Balanced Contributor",
                    "Insufficient responses to generate a full behavioral profile.", List.of());
        }

        int own = Math.round((float) sumOwn / counted);
        int col = Math.round((float) sumCol / counted);
        int adp = Math.round((float) sumAdp / counted);
        int com = Math.round((float) sumCom / counted);
        int exe = Math.round((float) sumExe / counted);
        int overall = Math.round((own + col + adp + com + exe) / 5.0f);

        String archetype = determineArchetype(own, col, adp, com, exe);
        String summary = buildSummary(archetype, overall, own, col, com);
        List<String> probes = buildProbes(own, col, adp, com, exe);

        return new EvaluationResult(own, col, adp, com, exe, overall, archetype, summary, probes);
    }

    private static String determineArchetype(int own, int col, int adp, int com, int exe) {
        if (own >= 88 && col >= 88 && com >= 88) return "High-Ownership Team Multiplier";
        if (own >= 85 && exe >= 85) return "High-Ownership Builder";
        if (col >= 85 && com >= 85) return "Collaborative Communicator";
        if (adp >= 82 && exe >= 80) return "Pragmatic Executor";
        return "Developing Independent Contributor";
    }

    private static String buildSummary(String archetype, int overall, int own, int col, int com) {
        return archetype + " (" + overall + "/100 overall behavioral fit). "
                + "Strongest signals in "
                + (own >= col ? "ownership & accountability" : "team collaboration")
                + " with " + (com >= 80 ? "clear proactive stakeholder communication." : "room to probe on proactive alignment.");
    }

    private static List<String> buildProbes(int own, int col, int adp, int com, int exe) {
        List<String> probes = new ArrayList<>();
        if (col < 75) {
            probes.add("Ask about a time they resolved a technical disagreement with a senior peer.");
        }
        if (own < 75) {
            probes.add("Probe on how they handled a production mistake or missed sprint commitment.");
        }
        if (com < 75) {
            probes.add("Ask how they align non-technical stakeholders when scope or timelines shift.");
        }
        if (adp < 75) {
            probes.add("Ask for an example of delivering a feature when requirements were incomplete.");
        }
        if (exe < 75) {
            probes.add("Explore how they balance quality vs. shipping speed under tight deadlines.");
        }
        if (probes.isEmpty()) {
            probes.add("Deep-dive into a high-stakes launch where they balanced quality, speed, and team alignment.");
            probes.add("Ask how they mentor teammates while owning critical-path deliverables.");
        }
        return probes.stream().limit(3).toList();
    }

    private static Map<String, String> linked(String k1, String v1, String k2, String v2,
                                              String k3, String v3, String k4, String v4) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put(k1, v1);
        map.put(k2, v2);
        map.put(k3, v3);
        map.put(k4, v4);
        return map;
    }
}