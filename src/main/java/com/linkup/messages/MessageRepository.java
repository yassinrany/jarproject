package com.linkup.messages;

import java.util.List;
import java.util.UUID;

import com.linkup.groups.GroupService;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class MessageRepository {

    private static final int MAX_CONTENT_LENGTH = 4000;

    private final JdbcTemplate jdbcTemplate;
    private final GroupService groupService;

    public MessageRepository(JdbcTemplate jdbcTemplate, GroupService groupService) {
        this.jdbcTemplate = jdbcTemplate;
        this.groupService = groupService;
    }

    /**
     * Stores a message once. Retrying the same sender/clientMessageId returns
     * the original canonical row instead of creating a duplicate.
     */
    @Transactional
    public StoredMessage insertOrReturnExisting(
            long senderId,
            Long recipientId,
            Long groupId,
            String clientMessageId,
            String content) {

        validateMessage(senderId, recipientId, groupId, clientMessageId, content);

        if ((recipientId == null) == (groupId == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Specify exactly one recipientId or groupId.");
        }

        if (!userExists(senderId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sender does not exist.");
        }

        if (recipientId != null && !userExists(recipientId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient does not exist.");
        }

        if (groupId != null) {
            groupService.requireMembership(groupId, senderId);
        }

        jdbcTemplate.update(
                "INSERT OR IGNORE INTO Messages "
                + "(sender_id, recipient_id, group_id, client_message_id, content) "
                + "VALUES (?, ?, ?, ?, ?)",
                senderId, recipientId, groupId, clientMessageId, content);

        return jdbcTemplate.queryForObject(
                "SELECT message_id, sender_id, recipient_id, group_id, "
                + "client_message_id, content, created_at "
                + "FROM Messages WHERE sender_id = ? AND client_message_id = ?",
                (rs, rowNum) -> new StoredMessage(
                        rs.getLong("message_id"),
                        rs.getLong("sender_id"),
                        nullableLong(rs.getObject("recipient_id")),
                        nullableLong(rs.getObject("group_id")),
                        rs.getString("client_message_id"),
                        rs.getString("content"),
                        rs.getString("created_at")),
                senderId, clientMessageId);
    }

    /** Returns private messages between the two users, in server-ID order. */
    public List<StoredMessage> findPrivateHistoryAfter(
            long currentUserId, long otherUserId, long afterMessageId) {

        if (!userExists(otherUserId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User does not exist.");
        }

        return jdbcTemplate.query(
                "SELECT message_id, sender_id, recipient_id, group_id, "
                + "client_message_id, content, created_at "
                + "FROM Messages "
                + "WHERE recipient_id IS NOT NULL AND message_id > ? "
                + "AND ((sender_id = ? AND recipient_id = ?) "
                + "OR (sender_id = ? AND recipient_id = ?)) "
                + "ORDER BY message_id",
                this::mapMessage,
                afterMessageId, currentUserId, otherUserId, otherUserId, currentUserId);
    }

    /** A group history read is permitted only for a current group member. */
    public List<StoredMessage> findGroupHistoryAfter(
            long currentUserId, long groupId, long afterMessageId) {

        groupService.requireMembership(groupId, currentUserId);

        return jdbcTemplate.query(
                "SELECT message_id, sender_id, recipient_id, group_id, "
                + "client_message_id, content, created_at "
                + "FROM Messages WHERE group_id = ? AND message_id > ? "
                + "ORDER BY message_id",
                this::mapMessage,
                groupId, afterMessageId);
    }

    private StoredMessage mapMessage(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new StoredMessage(
                rs.getLong("message_id"),
                rs.getLong("sender_id"),
                nullableLong(rs.getObject("recipient_id")),
                nullableLong(rs.getObject("group_id")),
                rs.getString("client_message_id"),
                rs.getString("content"),
                rs.getString("created_at"));
    }


    private Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private void validateMessage(
            long senderId, Long recipientId, Long groupId, String clientMessageId, String content) {
        if (clientMessageId == null || clientMessageId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "clientMessageId is required.");
        }
        try {
            UUID.fromString(clientMessageId);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "clientMessageId must be a valid UUID.");
        }
        if (content == null || content.isBlank() || content.length() > MAX_CONTENT_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Message content must contain between 1 and 4000 characters.");
        }
        if (senderId <= 0
                || (recipientId != null && recipientId <= 0)
                || (groupId != null && groupId <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User and group IDs must be positive.");
        }
    }

    private boolean userExists(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Users WHERE user_id = ?", Integer.class, userId);
        return count != null && count > 0;
    }
}
