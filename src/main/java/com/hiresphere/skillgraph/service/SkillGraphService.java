package com.hiresphere.skillgraph.service;

import com.hiresphere.candidate.entity.CandidateProfile;
import com.hiresphere.candidate.repository.CandidateProfileRepository;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.skill.entity.Skill;
import com.hiresphere.skillgraph.dto.*;
import com.hiresphere.skillgraph.entity.SkillEdge;
import com.hiresphere.skillgraph.entity.SkillNode;
import com.hiresphere.skillgraph.repository.SkillEdgeRepository;
import com.hiresphere.skillgraph.repository.SkillNodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SkillGraphService {

    private final SkillNodeRepository nodeRepo;
    private final SkillEdgeRepository edgeRepo;
    private final CandidateProfileRepository candidateProfileRepo;
    private final JobRepository jobRepo;

    @Transactional(readOnly = true)
    public SkillGraphExploreResponse explore(String query, String category, String focusSlug) {
        GraphSnapshot g = loadGraph();
        String q = normalize(query);
        String cat = category == null ? "" : category.trim().toUpperCase(Locale.ROOT);

        List<String> categories = g.nodes.stream()
                .map(SkillNode::getCategory)
                .distinct()
                .sorted()
                .toList();

        List<SkillNodeDto> filtered = g.nodes.stream()
                .filter(n -> cat.isEmpty() || n.getCategory().equalsIgnoreCase(cat))
                .filter(n -> q.isEmpty() || matchesQuery(n, q))
                .map(this::toDto)
                .toList();

        SkillNode focused = null;
        if (focusSlug != null && !focusSlug.isBlank()) {
            focused = g.bySlug.get(focusSlug.trim().toLowerCase(Locale.ROOT));
        }
        if (focused == null && !filtered.isEmpty()) {
            focused = g.bySlug.get(filtered.get(0).slug());
        }

        List<SkillNeighborDto> neighbors = focused == null
                ? List.of()
                : buildNeighbors(focused, g);

        return new SkillGraphExploreResponse(
                g.nodes.size(),
                g.edges.size(),
                categories,
                filtered,
                focused == null ? null : toDto(focused),
                neighbors
        );
    }

    @Transactional(readOnly = true)
    public GraphSkillMatchResponse matchCandidateToJob(Long candidateUserId, Long jobId) {
        CandidateProfile profile = candidateProfileRepo.findByUserId(candidateUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found"));
        Job job = jobRepo.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));

        List<String> candidateSkills = profile.getSkills().stream().map(Skill::getName).toList();
        List<String> jobSkills = job.getSkills().stream().map(Skill::getName).toList();
        return analyzeMatch(candidateSkills, jobSkills);
    }

    @Transactional(readOnly = true)
    public GraphSkillMatchResponse analyzeMatch(Collection<String> candidateRaw, Collection<String> requiredRaw) {
        GraphSnapshot g = loadGraph();

        List<String> candClean = cleanList(candidateRaw);
        List<String> reqClean = cleanList(requiredRaw);
        if (reqClean.isEmpty()) {
            return new GraphSkillMatchResponse(0, 0, 0, 0, 0, 0, List.of(), List.of());
        }

        Set<String> candNormalizedRaw = candClean.stream()
                .map(this::normalize)
                .collect(Collectors.toSet());

        // Map canonical nodeId -> original raw skill label provided by candidate
        Map<Long, String> candNodes = new LinkedHashMap<>();
        for (String raw : candClean) {
            SkillNode node = resolveNode(raw, g);
            if (node != null) {
                candNodes.putIfAbsent(node.getId(), raw);
            }
        }

        int naiveHits = 0;
        int totalCredit = 0;
        int exactCount = 0;
        int inferredCount = 0;
        int missingCount = 0;
        List<SkillMatchItemDto> items = new ArrayList<>();
        Set<String> recommended = new LinkedHashSet<>();

        for (String reqRaw : reqClean) {
            String reqNorm = normalize(reqRaw);
            boolean naiveHit = candNormalizedRaw.contains(reqNorm);
            if (naiveHit) {
                naiveHits++;
            }

            SkillNode reqNode = resolveNode(reqRaw, g);
            String canonicalName = reqNode != null ? reqNode.getDisplayName() : reqRaw;
            String category = reqNode != null ? reqNode.getCategory() : "CUSTOM";

            if (naiveHit) {
                exactCount++;
                totalCredit += 100;
                items.add(new SkillMatchItemDto(
                        reqRaw, canonicalName, category, "EXACT", 100,
                        reqRaw, "Direct skill match", null));
                continue;
            }

            if (reqNode != null && candNodes.containsKey(reqNode.getId())) {
                exactCount++;
                totalCredit += 100;
                String via = candNodes.get(reqNode.getId());
                items.add(new SkillMatchItemDto(
                        reqRaw, canonicalName, category, "ALIAS", 100,
                        via, "Normalized alias match: " + via + " = " + reqNode.getDisplayName(), null));
                continue;
            }

            InferredHit inferred = reqNode == null ? null : findBestInference(reqNode, candNodes, g);
            if (inferred != null) {
                inferredCount++;
                totalCredit += inferred.credit;
                items.add(new SkillMatchItemDto(
                        reqRaw, canonicalName, category, "INFERRED", inferred.credit,
                        inferred.sourceDisplay, inferred.explanation, null));
            } else {
                missingCount++;
                String hint = reqNode == null ? null : buildBridgeHint(reqNode, g);
                items.add(new SkillMatchItemDto(
                        reqRaw, canonicalName, category, "MISSING", 0,
                        null, "Not present in profile or adjacent skill graph", hint));
                recommended.add(canonicalName);
            }
        }

        int naiveScore = (int) Math.round((naiveHits * 100.0) / reqClean.size());
        int graphScore = (int) Math.round((double) totalCredit / reqClean.size());
        int lift = Math.max(0, graphScore - naiveScore);

        return new GraphSkillMatchResponse(
                naiveScore,
                graphScore,
                lift,
                exactCount,
                inferredCount,
                missingCount,
                items,
                recommended.stream().limit(5).toList()
        );
    }

    private InferredHit findBestInference(SkillNode target, Map<Long, String> candNodes, GraphSnapshot g) {
        InferredHit best = null;
        for (Map.Entry<Long, String> entry : candNodes.entrySet()) {
            Long srcId = entry.getKey();
            SkillNode srcNode = g.byId.get(srcId);
            if (srcNode == null) continue;

            // 1-hop direct credit
            for (SkillEdge edge : g.outgoing.getOrDefault(srcId, List.of())) {
                if (edge.getTargetSkillId().equals(target.getId())) {
                    int credit = (int) Math.round(edge.getWeight().doubleValue() * 100);
                    String reason = describeEdge(srcNode.getDisplayName(), target.getDisplayName(), edge.getRelationType(), credit);
                    best = pickBetter(best, new InferredHit(credit, srcNode.getDisplayName(), reason));
                }
            }
            // Symmetric RELATED_TO (reverse direction)
            for (SkillEdge edge : g.incoming.getOrDefault(srcId, List.of())) {
                if ("RELATED_TO".equals(edge.getRelationType()) && edge.getSourceSkillId().equals(target.getId())) {
                    int credit = (int) Math.round(edge.getWeight().doubleValue() * 100);
                    String reason = srcNode.getDisplayName() + " is strongly transferable to " + target.getDisplayName() + " (" + credit + "%)";
                    best = pickBetter(best, new InferredHit(credit, srcNode.getDisplayName(), reason));
                }
            }
        }
        if (best != null) {
            return best;
        }

        // 2-hop decayed transfer (e.g., Next.js -> React -> Vue)
        for (Long srcId : candNodes.keySet()) {
            SkillNode srcNode = g.byId.get(srcId);
            if (srcNode == null) continue;
            for (SkillEdge hop1 : g.outgoing.getOrDefault(srcId, List.of())) {
                Long midId = hop1.getTargetSkillId();
                SkillNode midNode = g.byId.get(midId);
                if (midNode == null) continue;
                for (SkillEdge hop2 : g.outgoing.getOrDefault(midId, List.of())) {
                    if (hop2.getTargetSkillId().equals(target.getId())) {
                        int credit = (int) Math.min(60, Math.round(
                                hop1.getWeight().doubleValue() * hop2.getWeight().doubleValue() * 75));
                        if (credit >= 35) {
                            String reason = "2-hop transfer: " + srcNode.getDisplayName()
                                    + " → " + midNode.getDisplayName()
                                    + " → " + target.getDisplayName() + " (" + credit + "%)";
                            best = pickBetter(best, new InferredHit(credit, srcNode.getDisplayName(), reason));
                        }
                    }
                }
            }
        }
        return best;
    }

    private String describeEdge(String src, String tgt, String rel, int credit) {
        return switch (rel) {
            case "IMPLIES" -> src + " implies " + tgt + " (" + credit + "% credit)";
            case "PREREQUISITE_OF" -> src + " is a core foundation for " + tgt + " (" + credit + "% credit)";
            default -> src + " is transferable to " + tgt + " (" + credit + "% credit)";
        };
    }

    private String buildBridgeHint(SkillNode target, GraphSnapshot g) {
        return g.incoming.getOrDefault(target.getId(), List.of()).stream()
                .filter(e -> "PREREQUISITE_OF".equals(e.getRelationType()) || "RELATED_TO".equals(e.getRelationType()))
                .map(e -> g.byId.get(e.getSourceSkillId()))
                .filter(Objects::nonNull)
                .map(SkillNode::getDisplayName)
                .findFirst()
                .map(pre -> "Start via " + pre + " fundamentals")
                .orElse("Add hands-on project or assessment badge");
    }

    private List<SkillNeighborDto> buildNeighbors(SkillNode node, GraphSnapshot g) {
        List<SkillNeighborDto> list = new ArrayList<>();
        for (SkillEdge e : g.outgoing.getOrDefault(node.getId(), List.of())) {
            SkillNode target = g.byId.get(e.getTargetSkillId());
            if (target != null) {
                list.add(new SkillNeighborDto(
                        target.getSlug(), target.getDisplayName(), target.getCategory(),
                        e.getRelationType(), (int) Math.round(e.getWeight().doubleValue() * 100), "OUTGOING"));
            }
        }
        for (SkillEdge e : g.incoming.getOrDefault(node.getId(), List.of())) {
            SkillNode source = g.byId.get(e.getSourceSkillId());
            if (source != null) {
                list.add(new SkillNeighborDto(
                        source.getSlug(), source.getDisplayName(), source.getCategory(),
                        e.getRelationType(), (int) Math.round(e.getWeight().doubleValue() * 100), "INCOMING"));
            }
        }
        list.sort(Comparator.comparingInt(SkillNeighborDto::weightPercent).reversed());
        return list;
    }

    private SkillNode resolveNode(String raw, GraphSnapshot g) {
        String key = normalize(raw);
        if (key.isEmpty()) return null;
        SkillNode exact = g.aliasIndex.get(key);
        if (exact != null) return exact;
        String stripped = key.replace(".js", "").replace("js", "").trim();
        return g.aliasIndex.get(stripped);
    }

    private GraphSnapshot loadGraph() {
        List<SkillNode> nodes = nodeRepo.findAllByOrderByCategoryAscDisplayNameAsc();
        List<SkillEdge> edges = edgeRepo.findAll();

        Map<Long, SkillNode> byId = new HashMap<>();
        Map<String, SkillNode> bySlug = new HashMap<>();
        Map<String, SkillNode> aliasIndex = new HashMap<>();

        for (SkillNode n : nodes) {
            byId.put(n.getId(), n);
            bySlug.put(n.getSlug().toLowerCase(Locale.ROOT), n);
            aliasIndex.put(normalize(n.getSlug()), n);
            aliasIndex.put(normalize(n.getDisplayName()), n);
            for (String alias : n.aliasList()) {
                aliasIndex.put(normalize(alias), n);
            }
        }

        Map<Long, List<SkillEdge>> outgoing = new HashMap<>();
        Map<Long, List<SkillEdge>> incoming = new HashMap<>();
        for (SkillEdge e : edges) {
            outgoing.computeIfAbsent(e.getSourceSkillId(), k -> new ArrayList<>()).add(e);
            incoming.computeIfAbsent(e.getTargetSkillId(), k -> new ArrayList<>()).add(e);
        }
        return new GraphSnapshot(nodes, edges, byId, bySlug, aliasIndex, outgoing, incoming);
    }

    private boolean matchesQuery(SkillNode n, String q) {
        if (normalize(n.getDisplayName()).contains(q) || normalize(n.getSlug()).contains(q)) {
            return true;
        }
        return n.aliasList().stream().anyMatch(a -> normalize(a).contains(q));
    }

    private List<String> cleanList(Collection<String> raw) {
        if (raw == null) return List.of();
        return raw.stream()
                .filter(Objects::nonNull)
                .map(s -> s.trim().replaceAll("\\s+", " "))
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    private String normalize(String value) {
        if (value == null) return "";
        return value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private SkillNodeDto toDto(SkillNode n) {
        return new SkillNodeDto(n.getId(), n.getSlug(), n.getDisplayName(), n.getCategory(), n.aliasList(), n.getDescription());
    }

    private InferredHit pickBetter(InferredHit a, InferredHit b) {
        if (a == null) return b;
        return b.credit > a.credit ? b : a;
    }

    private record InferredHit(int credit, String sourceDisplay, String explanation) {}

    private record GraphSnapshot(
            List<SkillNode> nodes,
            List<SkillEdge> edges,
            Map<Long, SkillNode> byId,
            Map<String, SkillNode> bySlug,
            Map<String, SkillNode> aliasIndex,
            Map<Long, List<SkillEdge>> outgoing,
            Map<Long, List<SkillEdge>> incoming
    ) {}
}