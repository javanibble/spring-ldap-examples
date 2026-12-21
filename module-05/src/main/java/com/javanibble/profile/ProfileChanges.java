package com.javanibble.profile;

import java.util.List;

/**
 * The fields a customer submitted on the profile form; {@code null} means "not on the form, leave it alone"
 * (Module 5.2).
 * <p>
 * The form always sends every field, changed or not. That is the point: {@link ProfileService} turns it into
 * modifications for the fields whose values actually differ, and nothing for the rest.
 *
 * @param fullName the new {@code cn}, or {@code null}
 * @param emails   the new {@code mail} values, or {@code null}
 * @param phone    the new {@code telephoneNumber}, or {@code null}
 * @param language the new {@code preferredLanguage}, or {@code null}
 */
public record ProfileChanges(String fullName, List<String> emails, String phone, String language) {

    public static ProfileChanges from(CustomerProfile profile) {
        return new ProfileChanges(profile.fullName(), profile.emails(), profile.phone(), profile.language());
    }

    public ProfileChanges withPhone(String newPhone) {
        return new ProfileChanges(fullName, emails, newPhone, language);
    }

    public ProfileChanges withEmails(List<String> newEmails) {
        return new ProfileChanges(fullName, newEmails, phone, language);
    }

    public ProfileChanges withLanguage(String newLanguage) {
        return new ProfileChanges(fullName, emails, phone, newLanguage);
    }
}
