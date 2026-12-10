package com.linkup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import com.linkup.model.Message;
import com.linkup.model.SendRequest;

import com.linkup.exception.MessageAccessException;

class MessageServiceDatabaseTest {

    private SingleConnectionDataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private MessageService messageService;

    @BeforeEach
    void setUp() {

        // Create a temporary in-memory SQLite database
        dataSource = new SingleConnectionDataSource(
            "jdbc:sqlite::memory:", true
        );

        jdbcTemplate = new JdbcTemplate(dataSource);

        // Create the messages table
        jdbcTemplate.execute(
            "CREATE TABLE messages (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "sender_id TEXT NOT NULL, " +
            "recipient_id TEXT, " +
            "group_id TEXT, " +
            "client_message_id TEXT NOT NULL, " +
            "content TEXT NOT NULL, " +
            "created_at TEXT NOT NULL, " +
            "UNIQUE(sender_id, client_message_id)" +
            ")"
        );

        // Create the group membership table
        jdbcTemplate.execute(
            "CREATE TABLE group_members (" +
            "group_id TEXT NOT NULL, " +
            "user_id TEXT NOT NULL, " +
            "PRIMARY KEY(group_id, user_id)" +
            ")"
        );

        messageService = new MessageService(jdbcTemplate);
    }

    @AfterEach
    void tearDown() {
        dataSource.destroy();
    }

    // Create a valid private message request
    private SendRequest createRequest(String messageId, String content) {

        SendRequest request = new SendRequest();

        request.setClientMessageId(messageId);
        request.setRecipientId("2");
        request.setGroupId(null);
        request.setContent(content);

        return request;
    }

    // Test 1: A message is saved successfully
    @Test
    void shouldSaveMessageSuccessfully() {

        SendRequest request = createRequest(
            "550e8400-e29b-41d4-a716-446655440000",
            "Hello!"
        );

        Message saved = messageService.send("1", request);

        assertEquals("Hello!", saved.getContent());
        assertEquals("1", saved.getSenderId());
        assertEquals("2", saved.getRecipientId());

        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM messages",
            Integer.class
        );

        assertEquals(1, count);
    }

    // Test 2: Retrying the same message must not create a duplicate
    @Test
    void shouldNotSaveDuplicateMessage() {

        SendRequest request = createRequest(
            "550e8400-e29b-41d4-a716-446655440000",
            "Hello!"
        );

        Message first = messageService.send("1", request);

        // Simulate the client retrying after a lost acknowledgement
        Message second = messageService.send("1", request);

        assertEquals(first.getId(), second.getId());

        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM messages",
            Integer.class
        );

        assertEquals(1, count);
    }

    // Test 3: Reusing an ID with different content must be rejected
    @Test
    void shouldRejectSameIdWithDifferentContent() {

        SendRequest firstRequest = createRequest(
            "550e8400-e29b-41d4-a716-446655440000",
            "Hello!"
        );

        messageService.send("1", firstRequest);

        SendRequest secondRequest = createRequest(
            "550e8400-e29b-41d4-a716-446655440000",
            "Different message"
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", secondRequest)
        );

        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM messages",
            Integer.class
        );

        assertEquals(1, count);
    }

    // Test 4: Users should only receive messages they are allowed to see
    @Test
    void shouldOnlyReturnAuthorizedMessages() {

        SendRequest message1 = createRequest(
            "550e8400-e29b-41d4-a716-446655440001",
            "Message to user 2"
        );

        SendRequest message2 = createRequest(
            "550e8400-e29b-41d4-a716-446655440002",
            "Reply to user 1"
        );

        messageService.send("1", message1);

        message2.setRecipientId("1");
        messageService.send("2", message2);

        SendRequest unrelatedMessage = createRequest(
            "550e8400-e29b-41d4-a716-446655440003",
            "Private message between other users"
        );

        unrelatedMessage.setRecipientId("4");
        messageService.send("3", unrelatedMessage);

        List<Message> messages = messageService.sync("1", 0);

        assertEquals(2, messages.size());

        assertEquals("Message to user 2", messages.get(0).getContent());
        assertEquals("Reply to user 1", messages.get(1).getContent());

        assertNotEquals(
            "Private message between other users",
            messages.get(0).getContent()
        );
    }
    

    // Test 5: A group member can send a message
    @Test
    void shouldAllowGroupMemberToSendMessage() {

        jdbcTemplate.update(
            "INSERT INTO group_members (group_id, user_id) VALUES (?, ?)",
            "10", "1"
        );

        SendRequest request = new SendRequest();

        request.setClientMessageId(
            "650e8400-e29b-41d4-a716-446655440001"
        );
        request.setRecipientId(null);
        request.setGroupId("10");
        request.setContent("Hello group!");

        Message saved = messageService.send("1", request);

        assertEquals("Hello group!", saved.getContent());
        assertEquals("10", saved.getGroupId());
        assertEquals("1", saved.getSenderId());
    }

    // Test 6: A non-member cannot send a message to a group
    @Test
    void shouldRejectNonMemberSendingToGroup() {

        SendRequest request = new SendRequest();

        request.setClientMessageId(
            "650e8400-e29b-41d4-a716-446655440002"
        );
        request.setRecipientId(null);
        request.setGroupId("10");
        request.setContent("Unauthorized message");

        assertThrows(
        	    MessageAccessException.class,
        	    () -> messageService.send("2", request)
        	);

        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM messages",
            Integer.class
        );

        assertEquals(0, count);
    }

    // Test 7: Group members can retrieve group messages
    @Test
    void shouldAllowGroupMembersToRetrieveMessages() {

        jdbcTemplate.update(
            "INSERT INTO group_members (group_id, user_id) VALUES (?, ?)",
            "10", "1"
        );

        jdbcTemplate.update(
            "INSERT INTO group_members (group_id, user_id) VALUES (?, ?)",
            "10", "2"
        );

        SendRequest request = new SendRequest();

        request.setClientMessageId(
            "650e8400-e29b-41d4-a716-446655440003"
        );
        request.setRecipientId(null);
        request.setGroupId("10");
        request.setContent("Welcome to the group!");

        messageService.send("1", request);

        List<Message> messages = messageService.sync("2", 0);

        assertEquals(1, messages.size());
        assertEquals("Welcome to the group!", messages.get(0).getContent());
    }

    // Test 8: A user outside the group cannot retrieve its messages
    @Test
    void shouldHideGroupMessagesFromNonMembers() {

        jdbcTemplate.update(
            "INSERT INTO group_members (group_id, user_id) VALUES (?, ?)",
            "10", "1"
        );

        SendRequest request = new SendRequest();

        request.setClientMessageId(
            "650e8400-e29b-41d4-a716-446655440004"
        );
        request.setRecipientId(null);
        request.setGroupId("10");
        request.setContent("Members only!");

        messageService.send("1", request);

        List<Message> messages = messageService.sync("3", 0);

        assertEquals(0, messages.size());
    }
    

    // Test 9: Messages must be returned in ascending server ID order
    @Test
    void shouldReturnMessagesInAscendingOrder() {

        SendRequest first = createRequest(
            "750e8400-e29b-41d4-a716-446655440001",
            "First message"
        );

        SendRequest second = createRequest(
            "750e8400-e29b-41d4-a716-446655440002",
            "Second message"
        );

        SendRequest third = createRequest(
            "750e8400-e29b-41d4-a716-446655440003",
            "Third message"
        );

        Message savedFirst = messageService.send("1", first);
        Message savedSecond = messageService.send("1", second);
        Message savedThird = messageService.send("1", third);

        List<Message> messages = messageService.sync("1", 0);

        assertEquals(3, messages.size());

        assertEquals(savedFirst.getId(), messages.get(0).getId());
        assertEquals(savedSecond.getId(), messages.get(1).getId());
        assertEquals(savedThird.getId(), messages.get(2).getId());
    }

    // Test 10: Synchronization must exclude messages already received
    @Test
    void shouldReturnOnlyMessagesAfterGivenId() {

        SendRequest first = createRequest(
            "750e8400-e29b-41d4-a716-446655440004",
            "Old message"
        );

        SendRequest second = createRequest(
            "750e8400-e29b-41d4-a716-446655440005",
            "New message"
        );

        messageService.send("1", first);
        Message savedSecond = messageService.send("1", second);

        List<Message> messages = messageService.sync(
            "1",
            1
        );

        assertEquals(1, messages.size());
        assertEquals(savedSecond.getId(), messages.get(0).getId());
        assertEquals("New message", messages.get(0).getContent());
    }

    // Test 11: Synchronization must reject a negative message ID
    @Test
    void shouldRejectNegativeSyncId() {

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.sync("1", -1)
        );
    }

}
