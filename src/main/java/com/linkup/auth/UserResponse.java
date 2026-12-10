package com.linkup.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UserResponse(long userId, String username) {

    @JsonProperty("id")
    public String getId() {
        return String.valueOf(userId);
    }
}
