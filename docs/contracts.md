# LinkUp - Shared API Contract

## Server Configuration

- Java 21, Spring Boot, Maven and SQLite.
- Server address: 0.0.0.0
- Server port: 8080
- Transport protocol: TCP
- Application protocols: HTTP polling and WebSocket.

## Authentication

- POST /api/register
- POST /api/login
- POST /api/logout
- GET /api/me
- GET /api/users

Authentication uses HTTP sessions.
Shared session attribute: LINKUP_USER_ID.

## Groups

- POST /api/groups
- GET /api/groups

Group creation request:

{
  "name": "Team",
  "memberIds": [2, 3]
}

Only authorized group members can send and retrieve
group messages.

## HTTP Messaging

POST /api/messages

Private message request:

{
  "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
  "recipientId": "2",
  "content": "Hello"
}

For group messages, use groupId instead of recipientId.

GET /api/messages?after=0

Returns authorized messages ordered by server message ID.

## Stored Message Format

{
  "id": 1,
  "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
  "senderId": "1",
  "recipientId": "2",
  "groupId": null,
  "content": "Hello",
  "createdAt": "2026-12-10T12:00:00Z"
}

## WebSocket Protocol

Endpoint: /ws

An authenticated HTTP session is required.

Send frame:

{
  "type": "send",
  "payload": {
    "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
    "recipientId": "2",
    "content": "Hello"
  }
}

Synchronization frame:

{
  "type": "sync",
  "after": 0
}

Acknowledgment frame:

{
  "type": "ack",
  "payload": {
    "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
    "id": 1
  }
}

Other server frame types:

- message: payload contains a stored message.
- syncResult: payload contains an ordered message array.
- error: message contains a readable error description.

## Reliability Design

- Both protocols use MessageService and MessageRepository.
- Messages are stored before acknowledgment.
- Retries reuse the original client-generated UUID.
- Database uniqueness prevents duplicate stored messages.
- Clients deduplicate received messages by server ID.
- Reconnecting clients request missed messages automatically.
- Private and group history is filtered by authorization.

## Monitoring

GET /api/metrics

Authentication is required.

Dashboard fields:

- activeSockets
- httpUsers
- acceptedMessages
- duplicateRetries
- messagesPerSecond

HTTP activity window: 5 seconds.
Throughput sampling window: 10 seconds.

## Health Endpoint

GET /api/health

## Verification Status

Integration changes require compilation, automated testing,
four-phone testing and performance measurements.
