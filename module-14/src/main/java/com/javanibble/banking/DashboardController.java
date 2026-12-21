package com.javanibble.banking;

import java.util.ArrayList;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.ldap.userdetails.InetOrgPerson;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in pages of online banking (Module 14.4).
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Request</th><th>Access</th><th>Answer</th></tr>
 *   <tr><td>{@code GET /}</td><td>everyone</td><td>a welcome text</td></tr>
 *   <tr><td>{@code GET /dashboard}</td><td>signed in</td><td>{@link Dashboard}: sections depend on the roles</td></tr>
 *   <tr><td>{@code GET /premium/offers}</td><td>{@code ROLE_PREMIUM}</td><td>the premium offers</td></tr>
 * </table>
 */
@RestController
public class DashboardController {

    /** What the dashboard shows: a greeting and the sections this customer may see. */
    public record Dashboard(String greeting, List<String> sections) {
    }

    @GetMapping("/")
    public String welcome() {
        return "Welcome to Example Bank online banking";
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard(Authentication authentication) {
        var sections = new ArrayList<>(List.of("accounts", "payments"));
        if (hasRole(authentication, "ROLE_PREMIUM")) {
            sections.add("premium-offers");  // the extra section for premium customers
        }
        if (hasRole(authentication, "ROLE_BETA-TESTERS")) {
            sections.add("beta-features");
        }
        String name = authentication.getPrincipal() instanceof InetOrgPerson person
            ? person.getCn()[0]          // a real LDAP login: the full name from the directory
            : authentication.getName();  // e.g. @WithMockUser in tests
        return new Dashboard("Hello, " + name, sections);
    }

    @GetMapping("/premium/offers")
    public List<String> premiumOffers() {
        return List.of("0% FX fees", "Priority support");
    }

    private static boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(role::equals);
    }
}
