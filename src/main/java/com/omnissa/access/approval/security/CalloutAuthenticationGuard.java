package com.omnissa.access.approval.security;

import com.omnissa.access.approval.repository.OmnissaServerRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Refuses to start when the callout endpoint would accept anonymous requests
 * and nobody has said that is intended.
 *
 * <p>{@code POST /api/approvals/new} is the one path that must be reachable from
 * the internet, because the Omnissa Access cloud does the POSTing. Basic
 * authentication on it has always been supported — Access has Username and
 * Password fields in its approvals settings — but it was optional and blank by
 * default, so the shipped configuration accepted approval requests from anyone
 * who could reach the URL. Injected requests would appear in the queue as
 * genuine, and approving one grants real entitlements in the tenant.
 *
 * <p>Being optional-and-off is the part that fails quietly. An operator who
 * never sets the credentials gets a working system, no error, and no indication
 * the door is open. So the choice is made explicit: set credentials, or declare
 * that anonymous ingest is intended. Refusing to start is deliberate — it is
 * visible immediately and at a moment when someone is watching, which is not
 * true of a warning in a log nobody reads.
 */
@Component
public class CalloutAuthenticationGuard {

    private static final Logger logger =
            LoggerFactory.getLogger(CalloutAuthenticationGuard.class);

    private static final String MESSAGE = """
            The Omnissa Access callout endpoint (POST /api/approvals/new) is \
            reachable without authentication.

            This endpoint accepts approval requests and is the one path that has \
            to face the internet. Left unauthenticated, anyone who can reach the \
            URL can inject requests that are indistinguishable from real ones in \
            the queue.

            Choose one:

              1. Set OMNISSA_API_USERNAME and OMNISSA_API_PASSWORD, and enter the \
            same values under Settings -> Approvals in the Omnissa Access console. \
            This is the recommended option.

              2. Set OMNISSA_API_ALLOW_UNAUTHENTICATED=true if the endpoint is \
            genuinely unreachable from anywhere untrusted — a closed lab, for \
            example. The application will start and repeat this as a warning.

              3. No tenant yet? Remove or comment out OMNISSA_BOOTSTRAP_URL. This \
            check exists only once a tenant is named; without one there is no \
            entitlement an injected request could reach, and the container \
            starts with local sign-in alone. This does not help when a tenant \
            is stored in the application database; use option 1 or 2 then.

            Tenant found: %s.

            Startup is refused rather than continuing, because an open ingest \
            path that nobody chose is worth interrupting a deployment for.""";

    /** Returned to an admin who tries to save a tenant while ingest would be anonymous. */
    static final String SAVE_REFUSED = "Set OMNISSA_API_USERNAME and OMNISSA_API_PASSWORD "
            + "(and the same pair under Settings -> Approvals in the Omnissa Access console), "
            + "then recreate the container, before saving a tenant. With a tenant and no "
            + "callout credentials, POST /api/approvals/new would accept anonymous requests, "
            + "and the next start would be refused. OMNISSA_API_ALLOW_UNAUTHENTICATED=true "
            + "declares anonymous ingest instead, for a closed lab only.";

    @Value("${omnissa.api.username:}")
    private String username;

    @Value("${omnissa.api.password:}")
    private String password;

    @Value("${omnissa.api.allow-unauthenticated:false}")
    private boolean allowUnauthenticated;

    /**
     * Whether this installation has been pointed at a tenant yet.
     *
     * <p>This is what keeps the check from undoing #67, which made the tool
     * start with nothing configured at all — stand the container up, confirm it
     * serves, then point it at Access. Demanding a credential before that first
     * start would put the stack trace back on the new operator's screen, which
     * is the exact problem #67 removed.
     *
     * <p>It is also the honest risk boundary rather than a convenience. With no
     * tenant there is nothing an injected request can reach: no entitlement to
     * grant, no exclusion to lift, and an approval decision has nowhere to be
     * delivered. The endpoint only becomes worth attacking once it is wired to
     * Access, which is exactly when this starts insisting.
     */
    @Value("${omnissa.bootstrap.url:}")
    private String tenantUrl;

    /**
     * The tenant saved through {@code /api/config/server}. Until 1.25.2 this
     * check read only {@code OMNISSA_BOOTSTRAP_URL}, so an install that named
     * its tenant through the API instead started with the callout endpoint
     * open. A provider, because the check also runs in contexts with no
     * database, where only the variable can name a tenant.
     */
    @Autowired
    private ObjectProvider<OmnissaServerRepository> servers;

    private boolean anonymousIngest;

    /**
     * Shortest callout password that is not reported as weak.
     *
     * <p>This password is never typed by a person: it is pasted once into the
     * Access console and once into the env file, so there is no usability cost
     * to making it long and random. It is also the only thing between the
     * internet and the approval queue, on a path that automated tooling can
     * try at whatever pace the rate limiter allows, indefinitely. Sixteen
     * random characters put a guessing attack out of reach at that pace; a
     * word and a year does not.
     */
    static final int MIN_PASSWORD_LENGTH = 16;

    /** Why the configured callout password is weak, or null when it is not. Never the password. */
    private String weakPassword;

    @PostConstruct
    void check() {
        String tenantSource = tenantSource();
        boolean tenantConfigured = tenantSource != null;
        boolean credentialsSet = credentialsSet();
        anonymousIngest = tenantConfigured && !credentialsSet;
        weakPassword = credentialsSet ? weakness(username, password) : null;
        if (weakPassword != null) {
            warnWeak();
        }
        if (!anonymousIngest) {
            return;
        }
        if (!allowUnauthenticated) {
            throw new IllegalStateException(MESSAGE.formatted(tenantSource));
        }
        warn();
    }

    /**
     * Every place a tenant is named, or null when none is. Both are reported
     * when both exist, so that removing the variable is not suggested as a way
     * out while a stored tenant would still trip the check.
     */
    private String tenantSource() {
        boolean variable = tenantUrl != null && !tenantUrl.isBlank();
        OmnissaServerRepository repository = servers == null ? null : servers.getIfAvailable();
        boolean stored = repository != null && repository.findAll().stream()
                .anyMatch(server -> server.getUrl() != null && !server.getUrl().isBlank());
        String storedText = "a tenant stored in the application database (saved through "
                + "/api/config/server, seeded from OMNISSA_BOOTSTRAP_URL on an earlier start, "
                + "or restored from a backup)";
        if (variable && stored) {
            return "OMNISSA_BOOTSTRAP_URL, and " + storedText;
        }
        if (variable) {
            return "OMNISSA_BOOTSTRAP_URL";
        }
        return stored ? storedText : null;
    }

    private boolean credentialsSet() {
        return username != null && !username.isBlank();
    }

    /**
     * Why saving a tenant now would leave the callout endpoint open, or null
     * when it would not. Checked before the save, because the start-up check
     * would only catch it at the next restart, which is usually an upgrade.
     */
    public String refusalToSaveTenant() {
        return credentialsSet() || allowUnauthenticated ? null : SAVE_REFUSED;
    }

    /**
     * Repeated rather than said once at boot. A container that has been up for
     * months scrolled its startup log away long ago, and this is a standing
     * condition rather than a past event.
     */
    @Scheduled(fixedRate = 3_600_000L, initialDelay = 3_600_000L)
    void remind() {
        if (anonymousIngest) {
            warn();
        }
        if (weakPassword != null) {
            warnWeak();
        }
    }

    /**
     * Describes what is wrong with a callout password, without quoting it.
     *
     * <p>A weak password is reported, not refused. Refusing would stop an
     * installation that has worked for months the moment it is upgraded, and
     * the fix needs a change in the Access console as well as here — not
     * something to force on an operator in the middle of an update.
     */
    static String weakness(String username, String password) {
        if (password == null || password.isBlank()) {
            return "it is blank, so the username alone opens the endpoint";
        }
        if (password.equalsIgnoreCase(username)) {
            return "it is the same as the username";
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            return "it is " + password.length() + " characters; use at least "
                    + MIN_PASSWORD_LENGTH + ", randomly generated";
        }
        if (password.chars().distinct().count() < 6) {
            return "it repeats the same few characters";
        }
        return null;
    }

    /** Whether the configured callout password was reported as weak at startup. */
    boolean hasWeakPassword() {
        return weakPassword != null;
    }

    private void warnWeak() {
        logger.warn("OMNISSA_API_PASSWORD is weak: {}. It is the only thing protecting "
                + "POST /api/approvals/new, which faces the internet. Generate a new one "
                + "(for example: openssl rand -base64 32), set it here, and enter the same "
                + "value under Settings -> Approvals in the Omnissa Access console, then "
                + "SAVE there. This warning repeats hourly until it is changed.", weakPassword);
    }

    private void warn() {
        logger.warn("The callout endpoint accepts unauthenticated requests "
                + "(OMNISSA_API_ALLOW_UNAUTHENTICATED=true). Anyone who can reach "
                + "POST /api/approvals/new can inject approval requests. Set "
                + "OMNISSA_API_USERNAME and OMNISSA_API_PASSWORD to close it.");
    }
}
