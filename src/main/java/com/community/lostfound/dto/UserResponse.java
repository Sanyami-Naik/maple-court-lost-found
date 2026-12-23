package com.community.lostfound.dto;

import com.community.lostfound.entity.AppUser;

public record UserResponse(Long id, String name, String email, AppUser.Role role) {
    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
