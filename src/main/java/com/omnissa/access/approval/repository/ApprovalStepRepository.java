package com.omnissa.access.approval.repository;

import com.omnissa.access.approval.model.ApprovalStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface ApprovalStepRepository extends JpaRepository<ApprovalStep, Long> {

    List<ApprovalStep> findByRequestIdOrderByIdAsc(String requestId);

    /** Needs its own transaction; see {@link ApprovalStageRepository#deleteByChainId}. */
    @Modifying
    @Transactional
    void deleteByRequestId(String requestId);
}
