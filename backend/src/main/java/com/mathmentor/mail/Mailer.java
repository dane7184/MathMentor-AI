package com.mathmentor.mail;

/** Sends plain-text e-mail. Everything that sends mail goes through this interface. */
public interface Mailer {

	/**
	 * @throws RuntimeException if the message could not be handed to the mail server
	 */
	void send(String to, String subject, String body);

}
