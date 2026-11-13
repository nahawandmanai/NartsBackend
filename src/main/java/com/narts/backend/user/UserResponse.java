package com.narts.backend.user;

/** What the API returns about a user: everything except the password hash. */
public record UserResponse(Long id, String name, String email, String phone, String address, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(),
                user.getPhone(), user.getAddress(), user.getRole());
    }
}
