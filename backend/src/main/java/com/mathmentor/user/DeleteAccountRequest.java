package com.mathmentor.user;

import jakarta.validation.constraints.NotBlank;

/** @param password the account's current password, to confirm that its owner is asking */
public record DeleteAccountRequest(@NotBlank(message = "Password is required.") String password) {
}
