package com.linkup.messages;

public record StoredMessage(
        long id,
        long senderId,
        Long recipientId,
        Long groupId,
        String clientMessageId,
        String content,
        String createdAt) {
}
