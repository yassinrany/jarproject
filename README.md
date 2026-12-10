# LinkUp — Real-Time Messaging System

## 1. Project Overview

LinkUp is a client-server messaging application developed
as a Computer Networks course project.

The application demonstrates communication over TCP using
two application-layer communication mechanisms:

- HTTP polling
- WebSocket communication

Users can switch between both mechanisms while maintaining
their conversations, authentication and message history.

The system supports multiple simultaneous clients connected
to a central server through a local Wi-Fi network.

## 2. Main Features

- User registration and authentication.
- Secure password hashing using BCrypt.
- Private messaging.
- Group creation and group messaging.
- HTTP polling with a one-second polling interval.
- Real-time WebSocket communication.
- Cross-protocol message delivery.
- Automatic reconnection.
- Offline message queuing and synchronization.
- Duplicate message storage prevention using UUIDs.
- Persistent message history using SQLite.
- Live server monitoring dashboard.
- Responsive desktop and mobile interfaces.
- Support for multiple simultaneous clients.

## 3. Technologies Used

| Technology | Purpose |
|---|---|
| Java 21 | Backend programming |
| Spring Boot | Server framework |
| Spring Web MVC | REST API implementation |
| Spring WebSocket | Real-time communication |
| JDBC | Database operations |
| SQLite | Persistent data storage |
| BCrypt | Password hashing |
| HTML | Frontend structure |
| CSS | Responsive interface design |
| JavaScript | Client-side functionality |
| Maven | Dependency and build management |
| JUnit and Mockito | Automated testing |
| Eclipse IDE | Development environment |
| Git and GitHub | Version control and collaboration |

## 4. System Architecture

The application follows a centralized client-server architecture.

    Mobile and Desktop Clients
               |
         Local Wi-Fi Network
               |
         TCP/IP Communication
               |
      HTTP Polling / WebSocket
               |
        Spring Boot Server
               |
          MessageService
               |
         MessageRepository
               |
          SQLite Database

Both HTTP and WebSocket communication use the same
messaging service and database repository.

This ensures consistent message storage, authorization,
duplicate prevention and synchronization across protocols.

## 5. Team Responsibilities

### Member 1 — Server and Network Communication

- Spring Boot server configuration.
- TCP/IP network accessibility.
- WebSocket connection management.
- Concurrent client session management.
- Server monitoring and performance counters.
- Connection and disconnection handling.

### Member 2 — Messaging and Reliability

- Private and group messaging logic.
- HTTP messaging endpoints.
- Message validation.
- Client-generated UUID handling.
- Duplicate message prevention.
- Message acknowledgment and synchronization.
- Automated messaging tests.

### Member 3 — Database and Authentication

- SQLite database design.
- Database initialization.
- User registration and authentication.
- BCrypt password hashing.
- HTTP session management.
- Group creation and membership management.
- Message repository and persistent storage.

### Member 4 — Frontend and User Interface

- Login and registration interfaces.
- Private and group chat interfaces.
- HTTP and WebSocket protocol selection.
- Client-side connection management.
- Pending message storage and retry mechanisms.
- Monitoring dashboard.
- Responsive mobile and desktop design.

## 6. Database Design

The SQLite database contains four main tables:

| Table | Purpose |
|---|---|
| Users | User accounts and password hashes |
| Groups | Group information and ownership |
| GroupMembers | Group membership relationships |
| Messages | Private and group message history |

Each stored message contains a unique server-generated ID.

A unique constraint on sender_id and client_message_id
prevents duplicate message storage when clients retry
previously submitted messages.

Foreign key constraints maintain relationships between
users, groups and messages.

## 7. Communication Protocols

### HTTP Polling

Clients periodically request new messages from the server.

The polling interval is one second.

Messages are transmitted using HTTP POST requests and
retrieved using HTTP GET requests.

### WebSocket

Clients establish a persistent WebSocket connection
with the server.

Messages are delivered to authorized connected clients
without waiting for the next HTTP polling request.

### Cross-Protocol Communication

HTTP and WebSocket clients can communicate with each other.

Both mechanisms share the same database and messaging
services, allowing users to switch protocols without
losing stored message history.

## 8. Reliability Mechanisms

The system implements the following reliability mechanisms:

1. Client-generated UUIDs identify logical messages.
2. Messages are stored before server acknowledgment.
3. Unacknowledged messages remain in a local pending queue.
4. Pending messages are retried after reconnection.
5. Database uniqueness prevents duplicate message storage.
6. Clients deduplicate received messages by server ID.
7. Reconnecting clients retrieve missed messages.
8. SQLite preserves stored data across server restarts.

## 9. Installation and Execution

### Prerequisites

- Java Development Kit 21.
- Eclipse IDE with Maven support.
- Internet connection for initial dependency installation.
- A modern web browser.

### Step 1 — Obtain the project

Clone the repository:

    git clone https://github.com/yassinrany/jarproject.git

Alternatively, download the main branch as a ZIP file
and extract it.

### Step 2 — Import into Eclipse

1. Open Eclipse.
2. Select File > Import.
3. Select Maven > Existing Maven Projects.
4. Select the project folder containing pom.xml.
5. Click Finish.
6. Wait for Maven to download the dependencies.

### Step 3 — Run automated tests

On Windows:

    mvnw.cmd clean test

On Linux or macOS:

    ./mvnw clean test

Alternatively, use Eclipse:

    Run As > Maven test

### Step 4 — Start the server

Open LinkupApplication.java and select:

    Run As > Java Application

Alternatively, on Windows:

    mvnw.cmd spring-boot:run

### Step 5 — Open the application

On the server computer:

    http://localhost:8080

On other devices connected to the same local network:

    http://SERVER_IP_ADDRESS:8080

Replace SERVER_IP_ADDRESS with the server computer's
actual IPv4 address.

The server must be running and TCP port 8080 must be
accessible through the local network firewall.

## 10. API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | /api/register | Register a user |
| POST | /api/login | Authenticate a user |
| POST | /api/logout | End the login session |
| GET | /api/me | Retrieve the current user |
| GET | /api/users | Retrieve registered users |
| GET | /api/groups | Retrieve available groups |
| POST | /api/groups | Create a group |
| POST | /api/messages | Send a message |
| GET | /api/messages?after=0 | Synchronize messages |
| GET | /api/metrics | Retrieve monitoring statistics |
| GET | /api/health | Check server availability |
| WebSocket | /ws | Real-time communication |

Additional protocol documentation is available in
the docs directory.

## 11. Monitoring Dashboard

The monitoring dashboard is available at:

    http://localhost:8080/dashboard.html

The dashboard displays:

- Active WebSocket connections.
- Recently active HTTP messaging users.
- Successfully accepted messages.
- Duplicate message retries.
- Messages per second.
- Live throughput chart.

The HTTP activity window is five seconds.

The throughput sampling window is ten seconds.

Monitoring counters are maintained in memory and reset
when the server restarts.

## 12. Automated Testing

The project successfully passed 38 automated tests.

| Test Class | Passed Tests |
|---|---:|
| MessageControllerTest | 6 |
| LinkupApplicationTests | 1 |
| MetricsServiceTest | 8 |
| MessageServiceDatabaseTest | 11 |
| MessageServiceTest | 8 |
| SessionRegistryTest | 4 |
| Total | 38 |

Final recorded result:

    Tests run: 38
    Failures: 0
    Errors: 0
    Skipped: 0

    BUILD SUCCESS

## 13. Functional and Network Testing

The following scenarios were reported as successfully
tested during project integration:

- User registration and login.
- HTTP-to-HTTP messaging.
- WebSocket-to-WebSocket messaging.
- HTTP-to-WebSocket messaging.
- WebSocket-to-HTTP messaging.
- Private and group messaging.
- Offline incoming message synchronization.
- Offline outgoing message recovery.
- Duplicate message storage prevention.
- Database persistence after server restart.
- Live monitoring dashboard.
- Four simultaneous mobile clients.
- Simultaneous message transmission.
- Client disconnection and reconnection.

## 14. Performance Evaluation

### Experiment 1 — Message Delivery Latency

Thirty messages were measured for each communication
mechanism using two independent browser sessions
on the same computer.

| Metric | HTTP | WebSocket |
|---|---:|---:|
| Number of samples | 30 | 30 |
| Average latency | 538.67 ms | 8.53 ms |
| Minimum latency | 85 ms | 2 ms |
| Maximum latency | 1032 ms | 21 ms |

WebSocket achieved approximately 98.42% lower average
delivery latency than HTTP polling in this experiment.

The HTTP polling interval introduces waiting time,
while WebSocket supports immediate server-side delivery.

These measurements represent local application delivery
latency and not physical Wi-Fi transmission latency.

### Experiment 2 — Communication Overhead

HTTP polling generates periodic requests even when
no new messages are available.

WebSocket maintains a persistent connection and does
not require periodic HTTP message polling.

The comparison considers the number of application-layer
requests and frames during an idle observation period.

Numerical measurements are not included in this README.

### Experiment 3 — Private vs. Group Messaging

Private messaging delivers messages to the authorized
participants of a private conversation.

Group messaging requires membership verification and
delivery to multiple authorized recipients.

The comparison evaluates the effect of additional
recipients on message delivery performance.

Numerical measurements are not included in this README.

## 15. Project Structure

    jarproject/
    |
    |-- src/
    |   |-- main/
    |   |   |-- java/
    |   |   |   |-- com/linkup/
    |   |   |       |-- auth/
    |   |   |       |-- controller/
    |   |   |       |-- groups/
    |   |   |       |-- messages/
    |   |   |       |-- model/
    |   |   |       |-- monitoring/
    |   |   |       |-- service/
    |   |   |       |-- websocket/
    |   |   |
    |   |   |-- resources/
    |   |       |-- static/
    |   |       |-- application.properties
    |   |       |-- schema.sql
    |   |
    |   |-- test/
    |       |-- java/
    |
    |-- docs/
    |-- pom.xml
    |-- mvnw
    |-- mvnw.cmd
    |-- .gitignore
    |-- README.md

## 16. Known Limitations and Future Improvements

- Replace indefinite retries for permanently invalid
  messages with explicit failure handling.
- Suppress repeated WebSocket broadcasts caused by
  duplicate message submissions.
- Automatically refresh newly created group conversations.
- Improve WebSocket handling of expired HTTP sessions.
- Strengthen authentication consistency across browser tabs.
- Introduce HTTPS and secure WebSocket communication
  for production deployment.
- Extend performance testing to larger numbers of clients.

## 17. Conclusion

LinkUp demonstrates the practical implementation of
a multi-client network messaging system using HTTP
polling and WebSocket communication.

The project integrates networking, database management,
authentication, reliable message delivery, frontend
development and live server monitoring.

The measured latency results demonstrate the advantage
of persistent WebSocket communication for real-time
messaging under the tested conditions.

## 18. Repository

https://github.com/yassinrany/jarproject

Final integrated implementation: main branch.

Developed as a Computer Networks course project
by a team of four members.
