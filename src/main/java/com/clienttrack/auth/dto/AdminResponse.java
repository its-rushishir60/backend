package com.clienttrack.auth.dto;

import com.clienttrack.auth.entity.Admin;

/** What the browser may know about the admin; never includes the password hash. */
public record AdminResponse(Long id, String name, String email) {

    public static AdminResponse from(Admin admin) {
        return new AdminResponse(admin.getId(), admin.getName(), admin.getEmail());
    }
}
