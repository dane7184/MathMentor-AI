package com.mathmentor.ai;

/** One message of a conversation, as text. */
public record ChatTurn(Speaker speaker, String text) {

	public enum Speaker {

		USER, TUTOR

	}

	public static ChatTurn user(String text) {
		return new ChatTurn(Speaker.USER, text);
	}

	public static ChatTurn tutor(String text) {
		return new ChatTurn(Speaker.TUTOR, text);
	}

}
