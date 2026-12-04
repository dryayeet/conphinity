package com.conphinity.bank.config;

import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Configuration
public class JacksonConfig {

    /**
     * Money and rates go out as strings, so JavaScript clients keep the exact
     * NUMERIC(19,4) value instead of rounding it through an IEEE-754 double.
     * Incoming amounts also accept strings, which is how the Angular client sends them.
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer bigDecimalAsString() {
        return builder -> builder.serializerByType(BigDecimal.class, ToStringSerializer.instance);
    }
}
