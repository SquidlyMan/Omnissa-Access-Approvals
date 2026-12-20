package com.omnissa.access.approval.service;

import com.omnissa.access.approval.model.ApprovalStep;
import com.omnissa.access.approval.model.CalloutRequest;
import com.omnissa.access.approval.repository.ApprovalStepRepository;
import com.omnissa.access.approval.repository.ApprovalsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

/** Stores what each approver in a chain decided. */
@Service
public class ApprovalStepService {

    private static final Logger logger = LoggerFactory.getLogger(ApprovalStepService.class);

    @Autowired private ApprovalStepRepository stepRepository;
    @Autowired private ApprovalsRepository approvalsRepository;

    /** Decisions recorded for a request, oldest first. */
    public List<ApprovalStep> stepsFor(String requestId) {
        return stepRepository.findByRequestIdOrderByIdAsc(requestId);
    }

    /**
     * Record a non-final stage's decision and move the request to the next
     * stage, as one unit of work.
     *
     * <p>The move only happens if the request is still pending at the stage the
     * approver was deciding. Two people eligible for the same stage can press
     * Submit together; without this check the second one's choice would count
     * as the next stage's decision, which neither of them made.
     *
     * @return false when someone else got there first; nothing is stored then
     */
    @Transactional
    public boolean recordAndAdvance(CalloutRequest request, ApprovalStep step) {
        int current = step.getStageNumber();
        Date now = new Date();
        if (approvalsRepository.advanceStage(request.getId(), current, current + 1,
                request.getAssignedOwner(), now) == 0) {
            return false;
        }
        stepRepository.save(step);
        request.setCurrentStage(current + 1);
        request.setAssignedOwner(null);
        request.setAssignedAt(null);
        request.setStageStartedAt(now);
        request.setEscalationStage(null);
        request.setEscalatedAt(null);
        return true;
    }

    /** Whether the last stage may still be decided by whoever was seen holding it. */
    public boolean stillAtStage(CalloutRequest request, int stage) {
        return approvalsRepository.countAtStage(request.getId(), stage, request.getAssignedOwner()) > 0;
    }

    /**
     * Save a step after the fact: the final stage, once Access has accepted the
     * decision, or the delivery flags of a message. Never throws, because the
     * decision it describes has already happened.
     */
    public void saveQuietly(ApprovalStep step) {
        try {
            stepRepository.save(step);
        } catch (Exception e) {
            logger.error("Could not store stage {} of requestId={}", step.getStageNumber(), step.getRequestId(), e);
        }
    }

    /** Remove a request's decisions together with the request itself. */
    public void forget(String requestId) {
        stepRepository.deleteByRequestId(requestId);
    }
}
