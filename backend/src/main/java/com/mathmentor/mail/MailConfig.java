package com.mathmentor.mail;

import com.mathmentor.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Chooses how mail is sent from {@code mathmentor.mail}. */
@Configuration
public class MailConfig {

	private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

	@Bean
	Mailer mailer(AppProperties properties) {
		AppProperties.Mail mail = properties.mail();
		if (mail.enabled()) {
			log.info("Mail: SMTP {}:{}, links point to {}", mail.host(), mail.port(), mail.appUrl());
			return new SmtpMailer(mail);
		}
		log.info("Mail: none configured (set MAIL_HOST to enable password reset and address verification)");
		// Callers check AppProperties.Mail.enabled() first, so this is never reached.
		return (to, subject, body) -> {
			throw new IllegalStateException("No mail server is configured");
		};
	}

}
