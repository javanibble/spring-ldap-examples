package com.javanibble.segments;

import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.ldap.convert.ConverterUtils;
import org.springframework.ldap.core.ContextSource;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.odm.core.impl.DefaultObjectDirectoryMapper;

/**
 * Builds an {@link LdapTemplate} whose object-directory mapper knows the module's custom types (Module 6.4).
 * <p>
 * This mirrors what Spring Boot's {@code LdapAutoConfiguration} does – a conversion service with Spring LDAP's default
 * converters, given to a {@link DefaultObjectDirectoryMapper} – and adds the {@link PhoneNumberConverters}. Boot does
 * not add converter beans to its mapper by itself, so a Boot application that needs custom converters declares its own
 * {@code ObjectDirectoryMapper} bean built the same way.
 */
public final class OdmTemplates {

    private OdmTemplates() {
    }

    public static DefaultObjectDirectoryMapper objectDirectoryMapper() {
        var conversionService = new DefaultConversionService();
        ConverterUtils.addDefaultConverters(conversionService);  // String <-> Name and friends
        conversionService.addConverter(new PhoneNumberConverters.FromString());
        conversionService.addConverter(new PhoneNumberConverters.ToString());

        var mapper = new DefaultObjectDirectoryMapper();
        mapper.setConversionService(conversionService);
        return mapper;
    }

    public static LdapTemplate ldapTemplate(ContextSource contextSource) {
        var ldapTemplate = new LdapTemplate(contextSource);
        ldapTemplate.setObjectDirectoryMapper(objectDirectoryMapper());
        return ldapTemplate;
    }
}
