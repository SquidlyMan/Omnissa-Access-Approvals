package com.omnissa.access.approval.security;

import com.omnissa.access.approval.model.OmnissaServer;
import com.omnissa.access.approval.repository.OmnissaServerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The callout endpoint must not accept anonymous requests by accident (#70).
 *
 * <p>{@code POST /api/approvals/new} has to be reachable from the internet
 * because the Omnissa Access cloud does the POSTing. Basic authentication on it
 * was supported but blank by default, so the shipped configuration accepted
 * approval requests from anyone who found the URL, and an injected request is
 * indistinguishable from a real one in the queue — approving it grants real
 * entitlements.
 *
 * <p>The point of these tests is that the insecure state is not reachable
 * silently. Either credentials exist, or somebody has said in writing that
 * anonymous ingest is intended.
 */
class CalloutAuthenticationGuardTest {

    /** A tenant is configured, which is when anonymous ingest starts to matter. */
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(CalloutAuthenticationGuard.class)
            .withPropertyValues("omnissa.bootstrap.url=tenant.example.com");

    @Test
    @DisplayName("no credentials and no declaration: the application refuses to start")
    void refusesToStartWhenIngestWouldBeAnonymous() {
        context.withPropertyValues("omnissa.api.username=")
                .run(started -> {
                    assertThat(started)
                            .as("starting here would leave an open ingest path that nobody chose")
                            .hasFailed();
                    assertThat(started.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalStateException.class);
                    // The root cause carries the guidance; the bean-creation
                    // wrapper around it does not.
                    assertThat(started.getStartupFailure())
                            .as("the message has to name both ways out, or it just blocks "
                                    + "a deployment without saying what to do")
                            .rootCause()
                            .hasMessageContaining("OMNISSA_API_USERNAME")
                            .hasMessageContaining("OMNISSA_API_ALLOW_UNAUTHENTICATED");
                });
    }

    @Test
    @DisplayName("credentials configured: starts")
    void startsWhenCredentialsAreSet() {
        context.withPropertyValues("omnissa.api.username=access", "omnissa.api.password=secret")
                .run(started -> assertThat(started).hasNotFailed());
    }

    @Test
    @DisplayName("anonymous ingest explicitly declared: starts, and says so")
    void startsWhenAnonymousIngestIsDeclared() {
        context.withPropertyValues("omnissa.api.username=",
                        "omnissa.api.allow-unauthenticated=true")
                .run(started -> assertThat(started)
                        .as("an explicit declaration is a decision, not an accident")
                        .hasNotFailed());
    }

    @Test
    @DisplayName("a blank-but-present username is still anonymous")
    void whitespaceIsNotACredential() {
        context.withPropertyValues("omnissa.api.username=   ")
                .run(started -> assertThat(started)
                        .as("whitespace satisfies a null check without authenticating anyone")
                        .hasFailed());
    }

    @Test
    @DisplayName("before a tenant is configured, no credential is demanded")
    void firstRunStillNeedsNothing() {
        // #67 made the tool start with nothing configured, so that a new operator
        // sees a sign-in page rather than a stack trace. With no tenant there is
        // nothing an injected request could reach, so requiring a credential here
        // would cost that for no security.
        new ApplicationContextRunner()
                .withUserConfiguration(CalloutAuthenticationGuard.class)
                .withPropertyValues("omnissa.api.username=", "omnissa.bootstrap.url=")
                .run(started -> assertThat(started)
                        .as("an unconfigured install must still come up unaided")
                        .hasNotFailed());
    }

    /** A repository holding one tenant, as {@code POST /api/config/server} leaves it. */
    private static OmnissaServerRepository savedTenant() {
        OmnissaServer server = new OmnissaServer();
        server.setUrl("tenant.example.com");
        OmnissaServerRepository repository = mock(OmnissaServerRepository.class);
        when(repository.findAll()).thenReturn(List.of(server));
        return repository;
    }

    @Test
    @DisplayName("a tenant saved in the application counts, not only the variable")
    void savedTenantWithoutCredentialsRefusesToStart() {
        // Until 1.25.2 only OMNISSA_BOOTSTRAP_URL was read, so naming the tenant
        // through /api/config/server left the endpoint open with no complaint.
        new ApplicationContextRunner()
                .withUserConfiguration(CalloutAuthenticationGuard.class)
                .withBean(OmnissaServerRepository.class, CalloutAuthenticationGuardTest::savedTenant)
                .withPropertyValues("omnissa.api.username=", "omnissa.bootstrap.url=")
                .run(started -> {
                    assertThat(started).hasFailed();
                    assertThat(started.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("stored in the application database")
                            .hasMessageContaining("OMNISSA_API_USERNAME");
                });
    }

    @Test
    @DisplayName("a saved tenant with credentials starts")
    void savedTenantWithCredentialsStarts() {
        new ApplicationContextRunner()
                .withUserConfiguration(CalloutAuthenticationGuard.class)
                .withBean(OmnissaServerRepository.class, CalloutAuthenticationGuardTest::savedTenant)
                .withPropertyValues("omnissa.api.username=access",
                        "omnissa.api.password=pV7kq2ZrX9mB4tLw8sHdJ3nFy6Ga", "omnissa.bootstrap.url=")
                .run(started -> assertThat(started).hasNotFailed());
    }

    @Test
    @DisplayName("an empty tenant store still lets a first run start with nothing set")
    void emptyStoreIsNoTenant() {
        OmnissaServerRepository empty = mock(OmnissaServerRepository.class);
        when(empty.findAll()).thenReturn(List.of());
        new ApplicationContextRunner()
                .withUserConfiguration(CalloutAuthenticationGuard.class)
                .withBean(OmnissaServerRepository.class, () -> empty)
                .withPropertyValues("omnissa.api.username=", "omnissa.bootstrap.url=")
                .run(started -> assertThat(started).hasNotFailed());
    }

    @Test
    @DisplayName("saving a tenant is refused while ingest would be anonymous")
    void saveIsRefusedWithoutCredentials() {
        new ApplicationContextRunner()
                .withUserConfiguration(CalloutAuthenticationGuard.class)
                .withPropertyValues("omnissa.api.username=", "omnissa.bootstrap.url=")
                .run(started -> assertThat(started.getBean(CalloutAuthenticationGuard.class)
                        .refusalToSaveTenant())
                        .contains("OMNISSA_API_USERNAME")
                        .contains("OMNISSA_API_ALLOW_UNAUTHENTICATED"));
        new ApplicationContextRunner()
                .withUserConfiguration(CalloutAuthenticationGuard.class)
                .withPropertyValues("omnissa.api.username=access",
                        "omnissa.api.password=pV7kq2ZrX9mB4tLw8sHdJ3nFy6Ga", "omnissa.bootstrap.url=")
                .run(started -> assertThat(started.getBean(CalloutAuthenticationGuard.class)
                        .refusalToSaveTenant()).isNull());
        new ApplicationContextRunner()
                .withUserConfiguration(CalloutAuthenticationGuard.class)
                .withPropertyValues("omnissa.api.username=", "omnissa.bootstrap.url=",
                        "omnissa.api.allow-unauthenticated=true")
                .run(started -> assertThat(started.getBean(CalloutAuthenticationGuard.class)
                        .refusalToSaveTenant()).isNull());
    }

    @Test
    @DisplayName("a short callout password is reported as weak but does not stop startup")
    void weakPasswordWarnsWithoutRefusing() {
        context.withPropertyValues("omnissa.api.username=access", "omnissa.api.password=Summer2026!")
                .run(started -> {
                    assertThat(started)
                            .as("refusing here would stop a working installation on upgrade")
                            .hasNotFailed();
                    assertThat(started.getBean(CalloutAuthenticationGuard.class).hasWeakPassword()).isTrue();
                });
    }

    @Test
    @DisplayName("a long random callout password is not reported")
    void strongPasswordIsQuiet() {
        context.withPropertyValues("omnissa.api.username=access",
                        "omnissa.api.password=pV7kq2ZrX9mB4tLw8sHdJ3nFy6Ga")
                .run(started -> assertThat(
                        started.getBean(CalloutAuthenticationGuard.class).hasWeakPassword()).isFalse());
    }

    @Test
    @DisplayName("the weakness description names the problem and never the password")
    void weaknessNeverQuotesThePassword() {
        assertThat(CalloutAuthenticationGuard.weakness("access", "")).contains("blank");
        assertThat(CalloutAuthenticationGuard.weakness("access", "ACCESS")).contains("same as the username");
        assertThat(CalloutAuthenticationGuard.weakness("access", "hunter2hunter2"))
                .contains("14 characters").doesNotContain("hunter2");
        assertThat(CalloutAuthenticationGuard.weakness("access", "aaaaaaaaaaaaaaaaaaaa")).contains("repeats");
        assertThat(CalloutAuthenticationGuard.weakness("access", "pV7kq2ZrX9mB4tLw8sHdJ3nFy6Ga")).isNull();
    }
}
