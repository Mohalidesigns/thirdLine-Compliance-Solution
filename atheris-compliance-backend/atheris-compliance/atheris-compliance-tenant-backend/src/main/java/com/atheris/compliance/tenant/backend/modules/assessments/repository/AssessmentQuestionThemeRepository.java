package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestionTheme;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssessmentQuestionThemeRepository extends JpaRepository<AssessmentQuestionTheme, Integer> {
    List<AssessmentQuestionTheme> findAllByOrderByNameAsc();
    List<AssessmentQuestionTheme> findByIsActiveTrueOrderByNameAsc();
    Optional<AssessmentQuestionTheme> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCase(String name);
}
