package com.linkup.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.linkup.exception.MessageAccessException;
import com.linkup.messages.MessageRepository;
import com.linkup.messages.StoredMessage;
import com.linkup.model.Message;
import com.linkup.model.SendRequest;

@Service
public class MessageService {

    private final MessageRepository messageRepository;

    public MessageService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    // Send a message using the shared repository
    public Message send(String userId, SendRequest request) {

        long senderId = parseRequiredId(userId, "User ID");

        if (request == null) {
            throw new IllegalArgumentException(
                    "Message request is required");
        }

        Long recipientId = parseOptionalId(
                request.getRecipientId(), "recipientId");

        Long groupId = parseOptionalId(
                request.getGroupId(), "groupId");

        try {
            StoredMessage stored =
                    messageRepository.insertOrReturnExisting(
                            senderId,
                            recipientId,
                            groupId,
                            request.getClientMessageId(),
                            request.getContent());

            return convertMessage(stored);

        } catch (ResponseStatusException e) {
            throw convertException(e);
        }
    }

    // Retrieve all authorized messages after a server message ID
    public List<Message> sync(String userId, int after) {

        long currentUserId = parseRequiredId(userId, "User ID");

        if (after < 0) {
            throw new IllegalArgumentException(
                    "The message ID must be zero or greater");
        }

        try {
            return messageRepository
                    .findAuthorizedHistoryAfter(currentUserId, after)
                    .stream()
                    .map(this::convertMessage)
                    .toList();

        } catch (ResponseStatusException e) {
            throw convertException(e);
        }
    }

    // Convert the database record to the shared protocol model
    private Message convertMessage(StoredMessage stored) {

        Message message = new Message();

        message.setId(Math.toIntExact(stored.id()));
        message.setClientMessageId(stored.clientMessageId());
        message.setSenderId(String.valueOf(stored.senderId()));

        message.setRecipientId(
                stored.recipientId() == null
                        ? null
                        : String.valueOf(stored.recipientId()));

        message.setGroupId(
                stored.groupId() == null
                        ? null
                        : String.valueOf(stored.groupId()));

        message.setContent(stored.content());

        message.setCreatedAt(
                Instant.parse(stored.createdAt()));

        return message;
    }

    // Validate and convert required IDs
    private long parseRequiredId(String value, String field) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    field + " is required");
        }

        try {
            long id = Long.parseLong(value);

            if (id <= 0) {
                throw new IllegalArgumentException(
                        field + " must be positive");
            }

            return id;

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    field + " must be a valid integer");
        }
    }

    // Convert optional recipient and group IDs
    private Long parseOptionalId(String value, String field) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return parseRequiredId(value, field);
    }

    // Preserve the existing controller error handling
    private RuntimeException convertException(
            ResponseStatusException e) {

        String reason = e.getReason() == null
                ? "Message operation failed"
                : e.getReason();

        if (e.getStatusCode().value() == 403) {
            return new MessageAccessException(reason);
        }

        if (e.getStatusCode().value() == 400) {
            return new IllegalArgumentException(reason);
        }

        return e;
    }
}
