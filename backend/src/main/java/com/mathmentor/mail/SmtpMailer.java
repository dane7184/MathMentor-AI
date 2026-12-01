package com.mathmentor.mail;

import java.util.Properties;

import com.mathmentor.config.AppProperties;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** {@link Mailer} that hands messages to an SMTP server. */
public class SmtpMailer implements Mailer {

	private static final String TIMEOUT_MILLIS = "10000";

	private final JavaMailSenderImpl sender = new JavaMailSenderImpl();

	private final String from;

	public SmtpMailer(AppProperties.Mail settings) {
		this.from = settings.from();
		this.sender.setHost(settings.host());
		this.sender.setPort(settings.port());
		this.sender.setDefaultEncoding("UTF-8");

		Properties properties = new Properties();
		// Without these a mail server that stops answering would hold a thread for ever.
		properties.setProperty("mail.smtp.connectiontimeout", TIMEOUT_MILLIS);
		properties.setProperty("mail.smtp.timeout", TIMEOUT_MILLIS);
		properties.setProperty("mail.smtp.writetimeout", TIMEOUT_MILLIS);
		if (settings.startTls()) {
			properties.setProperty("mail.smtp.starttls.enable", "true");
			// Refuse to send, rather than send in the clear, if the server offers no TLS.
			properties.setProperty("mail.smtp.starttls.required", "true");
		}
		if (settings.username() != null && !settings.username().isBlank()) {
			this.sender.setUsername(settings.username());
			this.sender.setPassword(settings.password());
			properties.setProperty("mail.smtp.auth", "true");
		}
		this.sender.setJavaMailProperties(properties);
	}

	@Override
	public void send(String to, String subject, String body) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(this.from);
		message.setTo(to);
		message.setSubject(subject);
		message.setText(body);
		this.sender.send(message);
	}

}
