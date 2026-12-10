package com.linkup.groups;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;

public record GroupResponse(
        long groupId,
        String name,
        long ownerId,
        List<Long> memberIds) {

    @JsonProperty("id")
    public String getId() {
        return String.valueOf(groupId);
    }
}
