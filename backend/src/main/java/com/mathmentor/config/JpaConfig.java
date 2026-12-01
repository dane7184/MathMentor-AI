package com.mathmentor.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Turns on {@code @CreatedDate} / {@code @LastModifiedDate} for entities. */
@Configuration
@EnableJpaAuditing
public class JpaConfig {

}
