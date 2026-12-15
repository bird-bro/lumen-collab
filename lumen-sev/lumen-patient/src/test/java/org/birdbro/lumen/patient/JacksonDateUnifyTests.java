package org.birdbro.lumen.patient;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import org.birdbro.framework.config.JacksonDateUnifyConfig;

import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * jackson-date-unify proof at the mapper level (the real-HTTP side lives in
 * {@link PatientInternalApiTests}): the flexible format parses every shape already
 * on the wire - the Feign re-encode datetime, the frontend date-only, full ISO, and
 * epoch numbers - and serializes house datetime in GMT+8. WRITE_DATES_AS_TIMESTAMPS
 * is disabled here exactly as the Boot mapper has it (proven empirically by the
 * incident wire value itself: the Feign encoder formatted, not epoch-encoded).
 *
 * @author birdbro
 */
class JacksonDateUnifyTests {

    private static final TimeZone GMT8 = TimeZone.getTimeZone("GMT+8");

    private ObjectMapper unifiedMapper() {
        return Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .timeZone(GMT8)
                .customizer(builder -> builder.dateFormat(new JacksonDateUnifyConfig.FlexibleDateFormat()))
                .build();
    }

    private Date gmt8(String source) throws ParseException {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        fmt.setTimeZone(GMT8);
        return fmt.parse(source);
    }

    @Test
    void mapperParsesEveryWireShapeToTheSameInstant() throws Exception {
        ObjectMapper mapper = unifiedMapper();
        Date expect = gmt8("1990-05-20 00:00:00");
        assertEquals(expect, mapper.readValue("\"1990-05-20 00:00:00\"", Date.class),
                "the Feign re-encode shape parses");
        assertEquals(expect, mapper.readValue("\"1990-05-20\"", Date.class),
                "the frontend date-only shape parses");
        assertEquals(expect, mapper.readValue("\"1990-05-19T16:00:00.000Z\"", Date.class),
                "full ISO parses to the same instant");
        assertEquals(expect, mapper.readValue(String.valueOf(expect.getTime()), Date.class),
                "epoch numbers keep their numeric path");
    }

    @Test
    void mapperSerializesHouseDatetimeInGmt8() throws Exception {
        assertEquals("\"1990-05-20 00:00:00\"",
                unifiedMapper().writeValueAsString(gmt8("1990-05-20 00:00:00")),
                "plain java.util.Date serializes per the data-spec clause");
    }

    @Test
    void junkStaysRejected() {
        ObjectMapper mapper = unifiedMapper();
        assertThrows(Exception.class,
                () -> mapper.readValue("\"1990/05/20\"", Date.class),
                "non-wire shapes keep failing instead of lenient-guessing");
    }
}
