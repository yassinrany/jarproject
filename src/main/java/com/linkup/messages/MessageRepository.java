package com.linkup.messages;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.linkup.groups.GroupService;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.linkup.monitoring.MetricsService;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
@Repository
public class MessageRepository {

    private static final int MAX_CONTENT_LENGTH = 4000;

  private final JdbcTemplate jdbcTemplate;
private final GroupService groupService;
private final MetricsService metricsService;

public MessageRepository(
        JdbcTemplate jdbcTemplate,
        GroupService groupService,
        MetricsService metricsService) {

    this.jdbcTemplate = jdbcTemplate;
    this.groupService = groupService;
    this.metricsService = metricsService;
}

    // Store a message once and prevent duplicate retries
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
                    HttpStatus.BAD_REQUEST,
                    "Specify exactly one recipientId or groupId.");
        }

        if (!userExists(senderId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Sender does not exist.");
        }

        if (recipientId != null && !userExists(recipientId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Recipient does not exist.");
        }

        if (recipientId != null && recipientId.longValue() == senderId) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot send a private message to yourself.");
        }

        if (groupId != null) {
            groupService.requireMembership(groupId, senderId);
        }

      int insertedRows = jdbcTemplate.update(
        "INSERT INTO Messages "
                + "(sender_id, recipient_id, group_id, client_message_id, content) "
                + "VALUES (?, ?, ?, ?, ?) "
                + "ON CONFLICT(sender_id, client_message_id) DO NOTHING",
                senderId, recipientId, groupId, clientMessageId, content);

        StoredMessage stored = jdbcTemplate.queryForObject(
                "SELECT message_id, sender_id, recipient_id, group_id, "
                + "client_message_id, content, created_at "
                + "FROM Messages WHERE sender_id = ? AND client_message_id = ?",
                this::mapMessage,
                senderId, clientMessageId);

        if (stored == null) {
            throw new IllegalStateException("Message could not be saved.");
        }

        // Reject reuse of a UUID for a different logical message
        if (!Objects.equals(stored.content(), content)
                || !Objects.equals(stored.recipientId(), recipientId)
                || !Objects.equals(stored.groupId(), groupId)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "clientMessageId was already used for another message.");
        }

       TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {

            @Override
            public void afterCommit() {

                if (insertedRows > 0) {
                    metricsService.recordAcceptedMessage();
                } else {
                    metricsService.recordDuplicateMessage();
                }
            }
        });

return stored;
    }

    // Retrieve all authorized messages after a server message ID
    @Transactional(readOnly = true)
    public List<StoredMessage> findAuthorizedHistoryAfter(
            long currentUserId, long afterMessageId) {

        if (currentUserId <= 0 || afterMessageId < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid user ID or message cursor.");
        }

        return jdbcTemplate.query(
                "SELECT message_id, sender_id, recipient_id, group_id, "
                + "client_message_id, content, created_at "
                + "FROM Messages "
                + "WHERE message_id > ? AND ("
                + " (recipient_id IS NOT NULL AND "
                + "  (sender_id = ? OR recipient_id = ?)) "
                + " OR "
                + " (group_id IS NOT NULL AND group_id IN ("
                + "   SELECT group_id FROM GroupMembers WHERE user_id = ?"
                + " ))"
                + ") ORDER BY message_id ASC",
                this::mapMessage,
                afterMessageId,
                currentUserId,
                currentUserId,
                currentUserId);
    }

    // Retrieve private conversation history
    public List<StoredMessage> findPrivateHistoryAfter(
            long currentUserId, long otherUserId, long afterMessageId) {

        if (!userExists(otherUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "User does not exist.");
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
                afterMessageId, currentUserId, otherUserId,
                otherUserId, currentUserId);
    }

    // Retrieve group conversation history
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

    private StoredMessage mapMessage(
            java.sql.ResultSet rs, int rowNum)
            throws java.sql.SQLException {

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
            long senderId,
            Long recipientId,
            Long groupId,
            String clientMessageId,
            String content) {

        if (clientMessageId == null || clientMessageId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "clientMessageId is required.");
        }

        try {
            UUID.fromString(clientMessageId);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "clientMessageId must be a valid UUID.");
        }

        if (content == null || content.isBlank()
                || content.length() > MAX_CONTENT_LENGTH) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message content must contain between 1 and 4000 characters.");
        }

        if (senderId <= 0
                || (recipientId != null && recipientId <= 0)
                || (groupId != null && groupId <= 0)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User and group IDs must be positive.");
        }
    }

    private boolean userExists(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Users WHERE user_id = ?",
                Integer.class, userId);

        return count != null && count > 0;
    }
}
