package com.javanibble.module_14.support;

import org.springframework.security.ldap.DefaultSpringSecurityContextSource;

/**
 * Spring Security's own context source, pointing at a {@link TestDirectory} and binding as the service account.
 */
public final class SecurityContextSources {

    private SecurityContextSources() {
    }

    /** {@code DefaultSpringSecurityContextSource} takes the base as part of the URL. */
    public static DefaultSpringSecurityContextSource serviceAccount(TestDirectory directory) {
        var contextSource = new DefaultSpringSecurityContextSource(directory.url() + "/" + TestDirectory.BASE);
        contextSource.setUserDn(TestDirectory.SERVICE_ACCOUNT);
        contextSource.setPassword(TestDirectory.SERVICE_PASSWORD);
        contextSource.afterPropertiesSet();
        return contextSource;
    }
}
