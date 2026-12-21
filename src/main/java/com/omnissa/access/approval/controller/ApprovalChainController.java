package com.omnissa.access.approval.controller;

import com.omnissa.access.approval.model.ApprovalChain;
import com.omnissa.access.approval.model.ApprovalStage;
import com.omnissa.access.approval.model.GroupLookup;
import com.omnissa.access.approval.repository.ApprovalChainRepository;
import com.omnissa.access.approval.repository.ApprovalStageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;

/**
 * CRUD API for approval chains (#53). Authenticated by default — intentionally
 * NOT in the security permitAll list, mirroring {@link RulesController}.
 *
 * <p>Stages that name an Access group are checked against the tenant when they
 * are saved, and stored by the group's id so that renaming it changes nothing.
 */
@RestController
@RequestMapping("/api/chains")
public class ApprovalChainController {

    @Autowired
    ApprovalChainRepository chainRepository;

    @Autowired
    ApprovalStageRepository stageRepository;

    @Autowired
    com.omnissa.access.approval.service.AccessGroupService accessGroupService;

    @Autowired
    com.omnissa.access.approval.service.ApprovalChainService approvalChainService;

    @GetMapping
    public ResponseEntity<List<ApprovalChain>> listChains() {
        return ResponseEntity.ok(chainRepository.findAll());
    }

    @PostMapping
    public ResponseEntity<?> createChain(@RequestBody ApprovalChain chain) {
        String error = validate(chain);
        if (error != null) {
            return ResponseEntity.badRequest().body(Collections.singletonMap("error", error));
        }
        chain.setId(null);
        return ResponseEntity.ok(chainRepository.save(chain));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateChain(@PathVariable Long id, @RequestBody ApprovalChain chain) {
        if (!chainRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        String error = validate(chain);
        if (error != null) {
            return ResponseEntity.badRequest().body(Collections.singletonMap("error", error));
        }
        chain.setId(id);
        return ResponseEntity.ok(chainRepository.save(chain));
    }

    @DeleteMapping("/{id}")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> deleteChain(@PathVariable Long id) {
        if (!chainRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        // Requests already routed to this chain keep their chainId/currentStage —
        // deleting the definition does not retroactively change a request in
        // flight; it only stops NEW requests from being routed to it.
        stageRepository.deleteByChainId(id);
        chainRepository.deleteById(id);
        return ResponseEntity.ok(null);
    }

    @GetMapping("/{id}/stages")
    public ResponseEntity<?> listStages(@PathVariable Long id) {
        if (!chainRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(stageRepository.findByChainIdOrderByStageOrderAsc(id));
    }

    /**
     * Replaces the full ordered stage list for a chain in one call — stage
     * order is assigned from array position (1-based), not trusted from the
     * client, so there is no way to submit duplicate/gapped ordering.
     */
    @PutMapping("/{id}/stages")
    // The delete and the re-insert are one unit of work. Without this, a
    // failure partway through would leave the chain with its old stages gone
    // and its new ones missing — and a chain with no stages silently matches
    // nothing, so the requests it was meant to gate would sail straight past it.
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> replaceStages(@PathVariable Long id, @RequestBody List<ApprovalStage> stages) {
        if (!chainRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        if (stages == null || stages.isEmpty()) {
            return ResponseEntity.badRequest().body(Collections.singletonMap("error",
                    "A chain needs at least one stage — an empty chain is never routed to (see matchChain)."));
        }
        for (ApprovalStage stage : stages) {
            String error = validateStage(stage);
            if (error == null) {
                error = resolveGroup(stage);
            }
            if (error != null) {
                return ResponseEntity.badRequest().body(Collections.singletonMap("error", error));
            }
        }
        stageRepository.deleteByChainId(id);
        int order = 1;
        for (ApprovalStage stage : stages) {
            stage.setId(null);
            stage.setChainId(id);
            stage.setStageOrder(order++);
            stageRepository.save(stage);
        }
        return ResponseEntity.ok(stageRepository.findByChainIdOrderByStageOrderAsc(id));
    }

    /**
     * Who can decide each stage right now, looked up live in Access, and what
     * is wrong with the stages nobody can.
     */
    @GetMapping("/{id}/check")
    public ResponseEntity<?> checkStages(@PathVariable Long id) {
        if (!chainRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(approvalChainService.checkStages(id));
    }

    /**
     * Find the Access group a stage names and keep its id and its name.
     * Returns what is wrong, or null. When Access cannot be asked, the stage is
     * kept as typed and looked up again each time it is used.
     */
    private String resolveGroup(ApprovalStage stage) {
        stage.setApproverLabel(null);
        stage.setApproverValue(stage.getApproverValue().trim());
        if (!"GROUP".equalsIgnoreCase(stage.getApproverType())) {
            return null;
        }
        String typed = stage.getApproverValue();
        GroupLookup group = accessGroupService.lookup(typed);
        return switch (group.status()) {
            case FOUND -> {
                stage.setApproverValue(group.id());
                stage.setApproverLabel(group.name());
                yield null;
            }
            case NOT_FOUND -> "Omnissa Access has no group called \"" + typed + "\". Nothing was saved. Enter the "
                    + "name of a group that exists in Omnissa Access, exactly as it is written there, or its ID.";
            case AMBIGUOUS -> "Omnissa Access has more than one group called \"" + typed + "\". Nothing was saved. "
                    + "Enter the group's ID instead.";
            case UNREACHABLE -> null;
        };
    }

    private String validate(ApprovalChain chain) {
        Integer limit = chain.getStageTimeoutMinutes();
        if (limit != null && limit == 0) {
            chain.setStageTimeoutMinutes(null);
        } else if (limit != null && (limit < 5 || limit > 525_600)) {
            return "stageTimeoutMinutes must be between 5 minutes and 365 days, or empty for no limit";
        }
        if (chain.getName() == null || chain.getName().isBlank()) {
            return "name must not be blank";
        }
        boolean hasCriteria = notBlank(chain.getAppPattern()) || notBlank(chain.getGroupName());
        if (!hasCriteria) {
            return "chain must set at least one of appPattern/groupName — a chain with neither "
                    + "matches nothing (same as an empty MATCH auto-rule), so it would never route anything";
        }
        return null;
    }

    private String validateStage(ApprovalStage stage) {
        if (stage.getApproverType() == null
                || !(stage.getApproverType().equalsIgnoreCase("ROLE")
                     || stage.getApproverType().equalsIgnoreCase("GROUP")
                     || stage.getApproverType().equalsIgnoreCase("USER"))) {
            return "approverType must be \"ROLE\", \"GROUP\" or \"USER\"";
        }
        if (stage.getApproverValue() == null || stage.getApproverValue().isBlank()) {
            return "approverValue must not be blank";
        }
        return null;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
