package org.birdbro.framework.config;

import java.text.ParseException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.util.StdDateFormat;

/**
 * Serves HTTP JSON through the BOOT-built {@link ObjectMapper} (adaptation (15),
 * change jackson-date-unify): the copied SwaggerConfig's {@code @EnableWebMvc} makes
 * Boot's WebMvcAutoConfiguration back off, so MVC converters ran a vanilla mapper
 * where every service's {@code spring.jackson.*} was dead - while Feign encoded
 * through the Boot mapper (yyyy-MM-dd HH:mm:ss, GMT+8). That split 400'd
 * cross-service date strings (resolve-or-register birthDate, 2026-12-15) and kept
 * bare-Date MVC responses as epoch numbers (the 2026-11-26 field-patch ruling on
 * {@code PatientIdentityResponse}). This class wires the Boot mapper into the MVC
 * chain and installs a flexible date format accepting every shape already on the
 * wire. ZERO copied-line changes.
 *
 * <p>TWO beans ON PURPOSE: the customizer lives on a dependency-free outer class -
 * the builder consumes every {@code Jackson2ObjectMapperBuilderCustomizer} bean, so
 * a config class that ALSO constructor-injects the ObjectMapper would cycle
 * builder &rarr; customizer &rarr; config &rarr; mapper &rarr; builder
 * (2026-12-15 startup failure); the WebMvcConfigurer that needs the finished
 * mapper is a separate member configuration.</p>
 *
 * @author birdbro
 */
@Configuration
public class JacksonDateUnifyConfig {

    /** The yml's single-pattern SimpleDateFormat would reject the date-only shape. */
    @Bean
    Jackson2ObjectMapperBuilderCustomizer flexibleDateCustomizer() {
        return builder -> builder.dateFormat(new FlexibleDateFormat());
    }

    @Configuration
    static class MvcMapperWiring implements WebMvcConfigurer {

        private final ObjectMapper objectMapper;

        MvcMapperWiring(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
            // Prepend only: every remaining default converter (String, byte[], ...) stays.
            converters.add(0, new MappingJackson2HttpMessageConverter(objectMapper));
        }
    }

    /**
     * Parses house datetime, date-only, then ISO-8601 - all GMT+8; prints house
     * datetime. Extends SimpleDateFormat (the OUT pattern is its own) so Jackson's
     * SDF fast paths - including BaseSettings forcing the mapper time zone in -
     * cannot hit the null-calendar NPE a bare java.text.DateFormat subclass suffers
     * (2026-12-15 startup failure #2). Clone-fresh state: Jackson clones the
     * mapper's DateFormat per use; the inner formats are NOT thread-safe.
     */
    public static class FlexibleDateFormat extends SimpleDateFormat {

        private static final long serialVersionUID = 1L;

        private static final TimeZone GMT8 = TimeZone.getTimeZone("GMT+8");
        private static final String OUT_PATTERN = "yyyy-MM-dd HH:mm:ss";

        private final SimpleDateFormat[] parsers = {
                simple(OUT_PATTERN), simple("yyyy-MM-dd")};
        private final StdDateFormat iso = new StdDateFormat().withTimeZone(GMT8);

        public FlexibleDateFormat() {
            super(OUT_PATTERN);
            setTimeZone(GMT8);
        }

        private static SimpleDateFormat simple(String pattern) {
            SimpleDateFormat fmt = new SimpleDateFormat(pattern);
            fmt.setTimeZone(GMT8);
            fmt.setLenient(false);
            return fmt;
        }

        @Override
        public Date parse(String source) throws ParseException {
            for (SimpleDateFormat parser : parsers) {
                ParsePosition pos = new ParsePosition(0);
                Date parsed = parser.parse(source, pos);
                if (parsed != null && pos.getIndex() == source.length()) {
                    return parsed;
                }
            }
            try {
                return iso.parse(source);
            } catch (ParseException ex) {
                throw (ParseException) new ParseException(
                        "Unparseable date: \"" + source + "\"", 0).initCause(ex);
            }
        }

        @Override
        public Object clone() {
            return new FlexibleDateFormat();
        }
    }
}
