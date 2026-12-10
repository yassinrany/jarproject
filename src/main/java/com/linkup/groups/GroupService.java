package com.linkup.groups;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GroupService {

    private final JdbcTemplate jdbcTemplate;

    public GroupService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public GroupResponse createGroup(long creatorId, String nameInput, List<Long> requestedMemberIds) {
        String name = nameInput == null ? "" : nameInput.trim();
        if (name.isBlank() || name.length() > 60) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Group name must contain between 1 and 60 characters.");
        }

        Set<Long> members = new LinkedHashSet<>();
        members.add(creatorId);
        if (requestedMemberIds != null) {
            for (Long memberId : requestedMemberIds) {
                if (memberId == null || memberId <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Every member ID must be valid.");
                }
                members.add(memberId);
            }
        }

        for (Long memberId : members) {
            if (!userExists(memberId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "User " + memberId + " does not exist.");
            }
        }

        jdbcTemplate.update(
                "INSERT INTO Groups (group_name, owner_id) VALUES (?, ?)",
                name, creatorId);

        Long groupId = jdbcTemplate.queryForObject("SELECT last_insert_rowid()", Long.class);
        if (groupId == null) {
            throw new IllegalStateException("SQLite did not return the new group ID.");
        }

        for (Long memberId : members) {
            jdbcTemplate.update(
                    "INSERT INTO GroupMembers (group_id, user_id) VALUES (?, ?)",
                    groupId, memberId);
        }

        return new GroupResponse(groupId, name, creatorId, new ArrayList<>(members));
    }

    public List<GroupResponse> getGroupsForUser(long userId) {
        List<Long> groupIds = jdbcTemplate.query(
                "SELECT g.group_id FROM Groups g "
                + "JOIN GroupMembers gm ON gm.group_id = g.group_id "
                + "WHERE gm.user_id = ? ORDER BY g.group_id",
                (rs, rowNum) -> rs.getLong("group_id"),
                userId);

        List<GroupResponse> groups = new ArrayList<>();
        for (Long groupId : groupIds) {
            groups.add(findGroup(groupId));
        }
        return groups;
    }

    public boolean isMember(long groupId, long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM GroupMembers WHERE group_id = ? AND user_id = ?",
                Integer.class, groupId, userId);
        return count != null && count > 0;
    }

    public void requireMembership(long groupId, long userId) {
        if (!isMember(groupId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You are not a member of this group.");
        }
    }

    private GroupResponse findGroup(long groupId) {
        GroupHeader header = jdbcTemplate.queryForObject(
                "SELECT group_id, group_name, owner_id FROM Groups WHERE group_id = ?",
                (rs, rowNum) -> new GroupHeader(
                        rs.getLong("group_id"),
                        rs.getString("group_name"),
                        rs.getLong("owner_id")),
                groupId);

        List<Long> memberIds = jdbcTemplate.query(
                "SELECT user_id FROM GroupMembers WHERE group_id = ? ORDER BY user_id",
                (rs, rowNum) -> rs.getLong("user_id"),
                groupId);

        return new GroupResponse(header.groupId(), header.name(), header.ownerId(), memberIds);
    }

    private boolean userExists(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Users WHERE user_id = ?", Integer.class, userId);
        return count != null && count > 0;
    }

    private record GroupHeader(long groupId, String name, long ownerId) {
    }
}
