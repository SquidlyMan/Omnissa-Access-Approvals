package com.omnissa.access.approval.interfaces;

import com.omnissa.access.approval.model.CalloutRequest;
import com.omnissa.access.approval.model.RevokeOutcome;

/**
 * Direct manipulation of Omnissa Access entitlements — used by JIT / time-bound
 * access (#49) to withdraw a grant after its TTL expires. This is distinct from
 * the approval callout-response path ({@link ApprovalsInterface}), which can only
 * answer a still-pending request, not revoke access that was already granted.
 */
public interface EntitlementsInterface {

    /**
     * Grant access on approval by removing any per-user exclusion (negative
     * entitlement) for the requested app, so the user's group/user entitlement
     * takes effect. Resolves the requester's SCIM id and returns it so the
     * caller can persist it for the later revoke; returns null if unresolved.
     */
    String grantAccess(CalloutRequest request);

    /**
     * Revoke access on TTL expiry by adding a per-user exclusion (negative
     * entitlement) for the requested app. This blocks the user even when access
     * was granted via a group, without touching the group entitlement.
     */
    RevokeOutcome revokeAccess(CalloutRequest request);

    /**
     * Restore requestability for a re-requestable grant (#49, Option 2) after
     * the exclusion has held long enough for Access to deprovision the app: lift
     * the exclusion (group user) or re-provision the direct user, so the app
     * returns to a requestable state.
     */
    RevokeOutcome restoreAccess(CalloutRequest request);

    /**
     * The requester's SCIM id, or null when Access does not know them or
     * cannot be reached. Reads only. The id is deliberately not stored on the
     * request: {@link #revokeAccess} works out how the user was assigned only
     * while that field is still empty.
     */
    String findRequesterId(CalloutRequest request);
}
