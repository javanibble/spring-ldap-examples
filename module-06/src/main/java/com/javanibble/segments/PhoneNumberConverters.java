package com.javanibble.segments;

import org.springframework.core.convert.converter.Converter;

/**
 * The two Spring {@link Converter}s ODM needs to read and write a {@link PhoneNumber} attribute (Module 6.4).
 * <p>
 * Reading converts the directory's {@code String} to the field's type; writing converts back. Without them, reading a
 * {@code PhoneNumber} field fails with an {@code InvalidEntryException} ("Missing converter"), because {@code PhoneNumber} has no
 * one-string constructor or {@code valueOf}/{@code of}/{@code from} method for Spring to fall back on.
 */
public final class PhoneNumberConverters {

    private PhoneNumberConverters() {
    }

    public static final class FromString implements Converter<String, PhoneNumber> {

        @Override
        public PhoneNumber convert(String source) {
            return PhoneNumber.parse(source);
        }
    }

    public static final class ToString implements Converter<PhoneNumber, String> {

        @Override
        public String convert(PhoneNumber source) {
            return source.toString();
        }
    }
}
