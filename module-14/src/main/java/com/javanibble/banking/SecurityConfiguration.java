package com.javanibble.banking;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.ldap.LdapBindAuthenticationManagerFactory;
import org.springframework.security.ldap.userdetails.DefaultLdapAuthoritiesPopulator;
import org.springframework.security.ldap.userdetails.InetOrgPersonContextMapper;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Online banking security: form login checked against the directory with a bind, roles from directory groups
 * (Module 14.3).
 * <ul>
 *   <li>{@link LdapBindAuthenticationManagerFactory} searches {@code ou=customers} for {@code (uid={0})} with the
 *       service account, then binds as the entry found: search-then-bind, as in Module 9.1.</li>
 *   <li>{@link DefaultLdapAuthoritiesPopulator} searches {@code ou=groups} for {@code (member={0})}, where {0} is the
 *       customer's DN, and turns each group's {@code cn} into a role: {@code cn=premium} becomes
 *       {@code ROLE_PREMIUM}.</li>
 *   <li>{@link InetOrgPersonContextMapper} keeps the customer's {@code cn}, {@code mail} and other inetOrgPerson
 *       attributes in the principal, for the dashboard.</li>
 * </ul>
 * The context source is the one Spring Boot builds from {@code spring.ldap.*}.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests((requests) -> requests
                .requestMatchers("/").permitAll()
                .requestMatchers("/premium/**").hasRole("PREMIUM")
                .anyRequest().authenticated())
            .formLogin(Customizer.withDefaults());  // Spring Security's own login page at /login
        return http.build();
    }

    @Bean
    DefaultLdapAuthoritiesPopulator authoritiesPopulator(BaseLdapPathContextSource contextSource) {
        var populator = new DefaultLdapAuthoritiesPopulator(contextSource, "ou=groups");
        populator.setGroupSearchFilter("(member={0})");
        populator.setGroupRoleAttribute("cn");  // the default; ROLE_ prefix and upper case are defaults too
        return populator;
    }

    @Bean
    AuthenticationManager authenticationManager(BaseLdapPathContextSource contextSource,
            DefaultLdapAuthoritiesPopulator authoritiesPopulator) {
        var factory = new LdapBindAuthenticationManagerFactory(contextSource);
        factory.setUserSearchBase("ou=customers");
        factory.setUserSearchFilter("(uid={0})");
        factory.setLdapAuthoritiesPopulator(authoritiesPopulator);
        factory.setUserDetailsContextMapper(new InetOrgPersonContextMapper());
        return factory.createAuthenticationManager();
    }
}
