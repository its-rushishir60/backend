package com.clienttrack.security;

/** The signed-in admin, as seen by controllers. */
public record AdminPrincipal(Long id, String email, String name) {
}
