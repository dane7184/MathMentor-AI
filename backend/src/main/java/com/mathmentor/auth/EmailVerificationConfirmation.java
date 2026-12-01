package com.mathmentor.auth;

import jakarta.validation.constraints.NotBlank;

/** @param token the token from the link that was e-mailed */
public record EmailVerificationConfirmation(@NotBlank(message = "The link is incomplete.") String token) {
}
