package com.javanibble.plainspring;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.LdapContextSource;

import com.javanibble.directory.CustomerCounter;

/**
 * The same beans Spring Boot would create, written by hand for an application without Boot (Module 1.4).
 * <p>
 * An {@link LdapContextSource} knows where the server is and how to bind; {@link LdapTemplate} and
 * {@link LdapClient} both sit on top of it. The connection settings come from the {@code ldap.*} properties, so a
 * test can point them at its own server. It lives outside {@code com.javanibble.directory} so that
 * {@code DirectoryApplication}'s component scan does not pick it up.
 */
@Configuration(proxyBeanMethods = false)
public class PlainSpringLdapConfiguration {

    @Bean
    LdapContextSource contextSource(@Value("${ldap.url}") String url, @Value("${ldap.base}") String base,
                                    @Value("${ldap.user-dn}") String userDn, @Value("${ldap.password}") String password) {
        var contextSource = new LdapContextSource();
        contextSource.setUrl(url);
        contextSource.setBase(base);
        contextSource.setUserDn(userDn);
        contextSource.setPassword(password);
        return contextSource;  // a bean: Spring calls afterPropertiesSet() for us
    }

    @Bean
    LdapTemplate ldapTemplate(LdapContextSource contextSource) {
        return new LdapTemplate(contextSource);
    }

    @Bean
    LdapClient ldapClient(LdapContextSource contextSource) {
        return LdapClient.create(contextSource);
    }

    @Bean
    CustomerCounter customerCounter(LdapClient ldapClient) {
        return new CustomerCounter(ldapClient);
    }
}
