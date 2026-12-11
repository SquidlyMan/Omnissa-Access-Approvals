package com.omnissa.access.approval.interfaces;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the JIT revocation subjectId matcher (#49). This decides which
 * user's entitlement gets DELETEd, so a wrong or unsure match MUST return null
 * rather than risk revoking the wrong person.
 */
class EntitlementsRevokeMatchTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode items(String json) throws Exception {
        return mapper.readTree(json).path("items");
    }

    /** Mirrors the real listing: subjectId + name (userName) + displayName (email). */
    private static final String LISTING = """
        {"items":[
          {"subjectType":"USERS","subjectId":"scim-jdoe","name":"jdoe","displayName":"jane.doe@example.com"},
          {"subjectType":"USERS","subjectId":"scim-amy","name":"amy","displayName":"amy@example.com"}
        ]}""";

    @Test
    void matchesByEmail() throws Exception {
        assertEquals("scim-jdoe",
                EntitlementsInterfaceImpl.matchSubjectId(items(LISTING), "jane.doe@example.com", null));
    }

    @Test
    void matchesByUserName() throws Exception {
        assertEquals("scim-amy",
                EntitlementsInterfaceImpl.matchSubjectId(items(LISTING), null, "amy"));
    }

    @Test
    void matchIsCaseInsensitive() throws Exception {
        assertEquals("scim-jdoe",
                EntitlementsInterfaceImpl.matchSubjectId(items(LISTING), "JANE.DOE@EXAMPLE.COM", null));
    }

    @Test
    void noMatchAmongMultipleReturnsNull() throws Exception {
        // Neither email nor userName matches anyone — must NOT guess.
        assertNull(EntitlementsInterfaceImpl.matchSubjectId(items(LISTING), "ghost@nowhere.io", "ghost"));
    }

    @Test
    void soleUserIsMatchedEvenWithoutAttributeMatch() throws Exception {
        String sole = """
            {"items":[{"subjectType":"USERS","subjectId":"scim-only","name":"x","displayName":"x@y.z"}]}""";
        assertEquals("scim-only",
                EntitlementsInterfaceImpl.matchSubjectId(items(sole), "unrelated@z.z", null));
    }

    @Test
    void soleUserAmongGroupsIsMatchedWithoutAttributes() throws Exception {
        // The real default-excluded shape: a group Include + one excluded user,
        // and the callout carries no email/userName. The sole USERS subject wins.
        String groupPlusExcludedUser = """
            {"items":[
              {"subjectType":"GROUPS","subjectId":"grp-finance-approvers","name":"Finance Approvers","displayName":"Finance Approvers"},
              {"subjectType":"USERS","subjectId":"scim-jdoe","name":"jdoe","displayName":"jane.doe@example.com","negative":true}
            ]}""";
        assertEquals("scim-jdoe",
                EntitlementsInterfaceImpl.matchSubjectId(items(groupPlusExcludedUser), null, null));
    }

    @Test
    void detectsDirectVsGroupAssignment() throws Exception {
        // Positive USERS entry → directly assigned (USER); its absence → GROUP.
        String direct = """
            {"items":[{"subjectType":"USERS","subjectId":"scim-jdoe","name":"jdoe","displayName":"jane.doe@example.com"}]}""";
        assertTrue(EntitlementsInterfaceImpl.hasPositiveUserEntry(items(direct), "scim-jdoe"));
        assertFalse(EntitlementsInterfaceImpl.hasNegativeUserEntry(items(direct), "scim-jdoe"));

        String groupOnly = """
            {"items":[{"subjectType":"GROUPS","subjectId":"grp","name":"g","displayName":"g"}]}""";
        assertFalse(EntitlementsInterfaceImpl.hasPositiveUserEntry(items(groupOnly), "scim-jdoe"));
    }

    @Test
    void readsTheUsersDeploymentType() throws Exception {
        // Captured at grant time so a restore re-creates the original assignment
        // instead of silently converting an Automatic user to User-Activated.
        String automatic = """
            {"items":[{"subjectType":"USERS","subjectId":"scim-jdoe","name":"jdoe",
                       "displayName":"jane.doe@example.com","activationPolicy":"AUTOMATIC"}]}""";
        assertEquals("AUTOMATIC",
                EntitlementsInterfaceImpl.userActivationPolicy(items(automatic), "scim-jdoe"));

        // An exclusion entry is not the user's real assignment — ignore it.
        String excluded = """
            {"items":[{"subjectType":"USERS","subjectId":"scim-jdoe","name":"jdoe",
                       "displayName":"jane.doe@example.com","activationPolicy":"USER_ACTIVATED","negative":true}]}""";
        assertNull(EntitlementsInterfaceImpl.userActivationPolicy(items(excluded), "scim-jdoe"));

        // Group-only listing: nothing to read for this user.
        String groupOnly = """
            {"items":[{"subjectType":"GROUPS","subjectId":"grp","name":"g","displayName":"g"}]}""";
        assertNull(EntitlementsInterfaceImpl.userActivationPolicy(items(groupOnly), "scim-jdoe"));
    }

    @Test
    void detectsExclusion() throws Exception {
        // A negative USERS entry is an exclusion, not a positive assignment.
        String excluded = """
            {"items":[
              {"subjectType":"GROUPS","subjectId":"grp","name":"g","displayName":"g"},
              {"subjectType":"USERS","subjectId":"scim-jdoe","name":"jdoe","displayName":"jane.doe@example.com","negative":true}
            ]}""";
        assertTrue(EntitlementsInterfaceImpl.hasNegativeUserEntry(items(excluded), "scim-jdoe"));
        assertFalse(EntitlementsInterfaceImpl.hasPositiveUserEntry(items(excluded), "scim-jdoe"));
    }

    @Test
    void multipleUsersAmongGroupsWithoutMatchReturnsNull() throws Exception {
        // Two USERS subjects and no attribute match → ambiguous → null (never guess).
        String twoUsers = """
            {"items":[
              {"subjectType":"GROUPS","subjectId":"grp","name":"g","displayName":"g"},
              {"subjectType":"USERS","subjectId":"scim-a","name":"a","displayName":"a@x.z"},
              {"subjectType":"USERS","subjectId":"scim-b","name":"b","displayName":"b@x.z"}
            ]}""";
        assertNull(EntitlementsInterfaceImpl.matchSubjectId(items(twoUsers), null, null));
    }

    @Test
    void emptyOrMissingItemsReturnsNull() throws Exception {
        assertNull(EntitlementsInterfaceImpl.matchSubjectId(items("{\"items\":[]}"), "jane.doe@example.com", "jdoe"));
        assertNull(EntitlementsInterfaceImpl.matchSubjectId(items("{}"), "jane.doe@example.com", "jdoe"));
    }

    @Test
    void nonUserSubjectsAreSkipped() throws Exception {
        // A GROUPS entitlement must never be selected as a user subject.
        String withGroup = """
            {"items":[
              {"subjectType":"GROUPS","subjectId":"grp-1","name":"admins","displayName":"Admins"},
              {"subjectType":"USERS","subjectId":"scim-jdoe","name":"jdoe","displayName":"jane.doe@example.com"}
            ]}""";
        assertEquals("scim-jdoe",
                EntitlementsInterfaceImpl.matchSubjectId(items(withGroup), "jane.doe@example.com", null));
        // Sole entry is a group → no user to match.
        String onlyGroup = """
            {"items":[{"subjectType":"GROUPS","subjectId":"grp-1","name":"admins","displayName":"Admins"}]}""";
        assertNull(EntitlementsInterfaceImpl.matchSubjectId(items(onlyGroup), "jane.doe@example.com", "jdoe"));
    }
}
