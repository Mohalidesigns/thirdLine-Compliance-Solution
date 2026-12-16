package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentAdoptionRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssessmentAdoptionRequestRepository extends JpaRepository<AssessmentAdoptionRequest, Long> {
    List<AssessmentAdoptionRequest> findByStatusOrderByCreatedAtDesc(String status);
    List<AssessmentAdoptionRequest> findByStatusInOrderByCreatedAtDesc(List<String> statuses);
    Page<AssessmentAdoptionRequest> findByStatusInOrderByCreatedAtDesc(List<String> statuses, Pageable p);
    List<AssessmentAdoptionRequest> findByTemplateIdOrderByCreatedAtDesc(Long templateId);
    List<AssessmentAdoptionRequest> findByTemplateIdAndStatusOrderByCreatedAtDesc(Long templateId, String status);
    List<AssessmentAdoptionRequest> findByTemplateIdAndStatusInOrderByCreatedAtDesc(Long templateId, List<String> statuses);
    long countByStatus(String status);
}
