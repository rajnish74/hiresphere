package com.hiresphere.skillgraph.repository;

import com.hiresphere.skillgraph.entity.SkillNode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SkillNodeRepository extends JpaRepository<SkillNode, Long> {
    List<SkillNode> findAllByOrderByCategoryAscDisplayNameAsc();
}