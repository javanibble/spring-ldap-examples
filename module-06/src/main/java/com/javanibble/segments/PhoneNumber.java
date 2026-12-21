package com.javanibble.segments;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An international phone number such as {@code +31 20 555 0101}, held as country code and national number – a value
 * type the directory stores as one plain string (Module 6.4).
 * <p>
 * Spring's conversion service can build a type from a {@code String} on its own when the type has a one-string
 * constructor or a static {@code valueOf}, {@code of} or {@code from} method. This record has neither, on purpose:
 * {@link #parse} is the only way in, so ODM needs the {@link PhoneNumberConverters} to read it.
 *
 * @param countryCode the calling code without {@code +}, such as {@code 31}
 * @param number      the national number, digits in groups separated by single spaces
 */
public record PhoneNumber(String countryCode, String number) {

    private static final Pattern FORMAT = Pattern.compile("\\+(\\d{1,3}) (\\d{1,4}(?: \\d{1,4})*)");

    public PhoneNumber {
        Objects.requireNonNull(countryCode, "countryCode");
        Objects.requireNonNull(number, "number");
    }

    /** {@code PhoneNumber.parse("+31 20 555 0101")}. */
    public static PhoneNumber parse(String text) {
        Matcher matcher = FORMAT.matcher(Objects.requireNonNull(text, "text"));
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Not an international phone number: " + text);
        }
        return new PhoneNumber(matcher.group(1), matcher.group(2));
    }

    /** "+31 20 555 0101", the form the directory stores. */
    @Override
    public String toString() {
        return "+" + countryCode + " " + number;
    }
}
