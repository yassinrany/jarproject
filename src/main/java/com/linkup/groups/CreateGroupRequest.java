package com.linkup.groups;

import java.util.List;

public record CreateGroupRequest(String name, List<Long> memberIds) {
}
