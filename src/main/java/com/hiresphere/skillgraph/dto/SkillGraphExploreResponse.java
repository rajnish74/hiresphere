package com.hiresphere.skillgraph.dto;

import java.util.List;

public record SkillGraphExploreResponse(
        int totalNodes,
        int totalEdges,
        List<String> categories,
        List<SkillNodeDto> nodes,
        SkillNodeDto focusedNode,
        List<SkillNeighborDto> neighbors
) {}