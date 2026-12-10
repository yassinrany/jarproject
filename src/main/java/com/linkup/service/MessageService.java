package com.linkup.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.linkup.model.Message;
import com.linkup.model.SendRequest;

@Service
public class MessageService {

    private final JdbcTemplate jdbcTemplate;

    public MessageService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Send a message and save it in the database
    @Transactional
    public Message send(String userId, SendRequest request) {

        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("User ID is required");
        }

        if (request == null) {
            throw new IllegalArgumentException("Message request is required");
        }

        // Validate the client-generated message ID
        try {
            UUID.fromString(request.getClientMessageId());
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid clientMessageId");
        }

        String recipientId = request.getRecipientId();
        String groupId = request.getGroupId();
        String content = request.getContent();

        // A message must have either a recipient or a group, not both
        boolean hasRecipient = recipientId != null && !recipientId.isBlank();
        boolean hasGroup = groupId != null && !groupId.isBlank();

        if (hasRecipient == hasGroup) {
            throw new IllegalArgumentException(
                "Specify exactly one recipientId or groupId"
            );
        }

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Message content is required");
        }

        if (content.length() > 4000) {
            throw new IllegalArgumentException("Message is too long");
        }

        // Check that a private message is not sent to yourself
        if (hasRecipient && userId.equals(recipientId)) {
            throw new IllegalArgumentException(
                "You cannot send a private message to yourself"
            );
        }

        // Check group membership before sending to a group
        if (hasGroup) {
            Integer membershipCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM group_members " +
                "WHERE group_id = ? AND user_id = ?",
                Integer.class,
                groupId,
                userId
            );

            if (membershipCount == null || membershipCount == 0) {
            	throw new com.linkup.exception.MessageAccessException(
            		    "You are not a member of this group"
            		);
            }
        }

        // Check whether this logical message was already sent
        List<Message> existingMessages = jdbcTemplate.query(
            "SELECT * FROM messages " +
            "WHERE sender_id = ? AND client_message_id = ?",
            (rs, rowNum) -> mapMessage(rs),
            userId,
            request.getClientMessageId()
        );

        if (!existingMessages.isEmpty()) {
            Message existing = existingMessages.get(0);

            // The same ID cannot be reused for different message content
            boolean sameMessage =
                existing.getContent().equals(content)
                && equalsNullable(existing.getRecipientId(), recipientId)
                && equalsNullable(existing.getGroupId(), groupId);

            if (!sameMessage) {
                throw new IllegalArgumentException(
                    "clientMessageId was already used for another message"
                );
            }

            // Return the original message instead of creating a duplicate
            return existing;
        }

        // Store the message with the server-generated timestamp
        String createdAt = Instant.now().toString();

        jdbcTemplate.update(
            "INSERT INTO messages " +
            "(sender_id, recipient_id, group_id, client_message_id, content, created_at) " +
            "VALUES (?, ?, ?, ?, ?, ?) " +
            "ON CONFLICT(sender_id, client_message_id) DO NOTHING",
            userId,
            hasRecipient ? recipientId : null,
            hasGroup ? groupId : null,
            request.getClientMessageId(),
            content,
            createdAt
        );

        // Retrieve and return the canonical stored message
        List<Message> savedMessages = jdbcTemplate.query(
            "SELECT * FROM messages " +
            "WHERE sender_id = ? AND client_message_id = ?",
            (rs, rowNum) -> mapMessage(rs),
            userId,
            request.getClientMessageId()
        );

        if (savedMessages.isEmpty()) {
            throw new IllegalStateException("Message could not be saved");
        }

        Message saved = savedMessages.get(0);

        if (!saved.getContent().equals(content)
                || !equalsNullable(saved.getRecipientId(), recipientId)
                || !equalsNullable(saved.getGroupId(), groupId)) {
            throw new IllegalArgumentException(
                "clientMessageId was already used for another message"
            );
        }

        return saved;
    }

    // Retrieve messages that the current user is allowed to see
    @Transactional(readOnly = true)
    public List<Message> sync(String userId, int after) {

        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("User ID is required");
        }

        if (after < 0) {
            throw new IllegalArgumentException(
                "The message ID must be zero or greater"
            );
        }

        return jdbcTemplate.query(
            "SELECT * FROM messages " +
            "WHERE id > ? AND (" +
            " (recipient_id IS NOT NULL AND " +
            "  (sender_id = ? OR recipient_id = ?)) " +
            " OR " +
            " (group_id IS NOT NULL AND group_id IN (" +
            "   SELECT group_id FROM group_members WHERE user_id = ?" +
            " ))" +
            ") ORDER BY id ASC",
            (rs, rowNum) -> mapMessage(rs),
            after,
            userId,
            userId,
            userId
        );
    }

    // Convert a database row into a Message object
    private Message mapMessage(java.sql.ResultSet rs)
            throws java.sql.SQLException {

        Message message = new Message();

        message.setId(rs.getInt("id"));
        message.setClientMessageId(rs.getString("client_message_id"));
        message.setSenderId(rs.getString("sender_id"));
        message.setRecipientId(rs.getString("recipient_id"));
        message.setGroupId(rs.getString("group_id"));
        message.setContent(rs.getString("content"));

        String timestamp = rs.getString("created_at");

        if (timestamp != null) {
            message.setCreatedAt(Instant.parse(timestamp));
        }

        return message;
    }

    private boolean equalsNullable(String first, String second) {
        if (first == null) {
            return second == null || second.isBlank();
        }

        return first.equals(second);
    }
}
