package com.emsi.certgen.dto;

import java.time.LocalDateTime;

import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.Role;
import com.fasterxml.jackson.annotation.JsonFormat;

public record AdminDto(
        Long id,
        String username,
        String fullName,
        String email,
        Role role,
        boolean mustChangePassword,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime lastLoginAt) {

    public static AdminDto from(Admin a) {
        return new AdminDto(a.getId(), a.getUsername(), a.getFullName(), a.getEmail(), a.getRole(),
                a.isMustChangePassword(), a.getCreatedAt(), a.getLastLoginAt());
    }
}
