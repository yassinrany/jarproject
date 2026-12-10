package com.linkup.groups;

import java.util.List;

public record GroupResponse(long groupId, String name, long ownerId, List<Long> memberIds) {
}
