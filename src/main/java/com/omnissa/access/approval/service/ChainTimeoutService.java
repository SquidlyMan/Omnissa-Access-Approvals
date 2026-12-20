package com.omnissa.access.approval.service;

import com.omnissa.access.approval.model.ApprovalChain;
import com.omnissa.access.approval.model.CalloutRequest;
import com.omnissa.access.approval.repository.ApprovalChainRepository;
import com.omnissa.access.approval.repository.ApprovalsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Date;

/**
 * Declines requests that sat at one approval-chain stage longer than the chain
 * allows. Each stage gets the full time; the clock starts again when the
 * request moves on. A claim does not stop it, or an owner who went quiet could
 * hold a request for ever.
 */
@Service
public class ChainTimeoutService {

    private static final Logger logger = LoggerFactory.getLogger(ChainTimeoutService.class);

    /** A short limit set on a long backlog must not decline hundreds at once. The rest follow on the next pass. */
    private static final int MAX_PER_PASS = 50;

    @Autowired private ApprovalsRepository approvalsRepository;
    @Autowired private ApprovalChainRepository chainRepository;
    @Autowired private DecisionService decisionService;

    /** @return how many requests were declined */
    public int declineOverdue() {
        approvalsRepository.startMissingStageClocks(new Date());
        int declined = 0;
        for (CalloutRequest request : approvalsRepository.findByState("pending")) {
            if (request.getChainId() == null) {
                continue;
            }
            if (declined >= MAX_PER_PASS) {
                logger.warn("Stage time limit: this pass is capped at {} — the rest follow on the next one",
                        MAX_PER_PASS);
                break;
            }
            try {
                ApprovalChain chain = chainRepository.findById(request.getChainId()).orElse(null);
                if (chain != null && chain.getStageTimeoutMinutes() != null
                        && decisionService.declineTimedOut(request.getRequestId(), chain)) {
                    declined++;
                }
            } catch (Exception e) {
                logger.error("Stage time limit failed for requestId={}", request.getRequestId(), e);
            }
        }
        if (declined > 0) {
            logger.info("Stage time limit: declined {} request(s)", declined);
        }
        return declined;
    }
}
