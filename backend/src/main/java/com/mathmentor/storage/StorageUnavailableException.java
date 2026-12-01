package com.mathmentor.storage;

/** The image storage could not be reached, read or written. */
public class StorageUnavailableException extends RuntimeException {

	public StorageUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

}
