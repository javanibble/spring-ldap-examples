package com.javanibble.directory;

import java.util.List;
import java.util.Optional;

import org.springframework.data.ldap.repository.LdapRepository;
import org.springframework.data.ldap.repository.Query;

/**
 * The customer repository: Spring Data writes the implementation from the method names (Module 7.1 and 7.2).
 * <p>
 * {@link LdapRepository} brings {@code save}, {@code findById}, {@code findAll}, {@code delete} and friends, with
 * {@code javax.naming.Name} as the ID type, plus {@code findAll(LdapQuery)} and {@code findOne(LdapQuery)}. Each
 * derived method name becomes a filter: {@code findByLanguageAndSurnameLike} is
 * {@code (&(objectclass=..)(preferredLanguage=?)(sn=?))}. {@link Query} gives a hand-written filter with
 * {@code {0}} placeholders when a name would be unreadable.
 */
public interface CustomerRepository extends LdapRepository<Customer> {

    Optional<Customer> findByUsername(String username);

    Optional<Customer> findByEmail(String email);

    List<Customer> findBySurnameStartingWith(String prefix);

    List<Customer> findByLanguageAndSurnameLike(String language, String surnamePattern);

    List<Customer> findByLanguageNot(String language);

    /** A login name may be either the username or an email address. */
    @Query("(|(uid={0})(mail={0}))")
    Optional<Customer> findByLogin(String login);
}
