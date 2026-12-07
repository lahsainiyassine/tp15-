package com.example.banque_service.config;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.graphql.data.method.annotation.support.AnnotatedControllerConfigurer;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

@Configuration
public class GraphQlConfig {

    @Bean
    public static BeanPostProcessor annotatedControllerConfigurerDateFormatter() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
                if (bean instanceof AnnotatedControllerConfigurer configurer) {
                    DefaultFormattingConversionService conversionService = new DefaultFormattingConversionService();
                    ApplicationConversionService.configure(conversionService);
                    conversionService.addConverter(String.class, Date.class, new StringToDateConverter());
                    configurer.configureBinder(options -> options.conversionService(conversionService));
                }
                return bean;
            }
        };
    }

    private static class StringToDateConverter implements Converter<String, Date> {
        private static final List<String> PATTERNS = List.of("yyyy-MM-dd", "yyyy/MM/dd");

        @Override
        public Date convert(String source) {
            if (source == null || source.isBlank()) {
                return null;
            }
            for (String pattern : PATTERNS) {
                try {
                    SimpleDateFormat sdf = new SimpleDateFormat(pattern);
                    sdf.setLenient(false);
                    return sdf.parse(source.trim());
                } catch (ParseException ignored) {
                }
            }
            throw new IllegalArgumentException("Invalid date format: " + source + ". Expected yyyy-MM-dd or yyyy/MM/dd");
        }
    }
}
