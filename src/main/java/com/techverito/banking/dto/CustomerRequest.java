package com.techverito.banking.dto;

import com.techverito.banking.entity.CustomerStatus;
import com.techverito.banking.entity.IdType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;

public record CustomerRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @Email @NotBlank String email,
        String phone,
        @NotBlank(message = "ID number is required")
        @Pattern(regexp = "^[A-Za-z0-9-]{1,50}$",
                message = "ID number must be up to 50 characters and contain only letters, numbers and hyphens")
        String idNumber,
        @NotNull(message = "ID type is required")
        IdType idType,
        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,
        @NotNull CustomerStatus status
) {}
