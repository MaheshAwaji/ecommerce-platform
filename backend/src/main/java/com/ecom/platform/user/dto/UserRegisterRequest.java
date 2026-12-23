package com.ecom.platform.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserRegisterRequest(

		@NotBlank(message = "Email is required") @Email(message = "Email must be a valid email address") String email,

		@NotBlank(message = "Password is required") @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$", message = "Password must be at least 8 characters and include a letter and a digit") String password,

		@NotBlank(message = "Name is required") @Size(max = 150) String name) {
}