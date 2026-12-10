package com.linkup.auth;

import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final int MAX_USERNAME_LENGTH = 30;

    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    public AuthService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public UserResponse register(String usernameInput, String password) {
        String username = normalizeUsername(usernameInput);

        if (username.length() < 3 || username.length() > MAX_USERNAME_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Username must contain between 3 and 30 characters.");
        }
        if (!username.matches("[A-Za-z0-9_.-]+")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Username may contain letters, numbers, dots, underscores and hyphens only.");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH || password.length() > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must contain between 6 and 72 characters.");
        }

        String passwordHash = passwordEncoder.encode(password);
        try {
            jdbcTemplate.update(
                    "INSERT INTO Users (username, password_hash) VALUES (?, ?)",
                    username, passwordHash);
        } catch (DataAccessException exception) {
            if (usernameExists(username)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That username is already registered.");
            }
            throw exception;
        }

        return findByUsername(username);
    }

    public UserResponse authenticate(String usernameInput, String password) {
        if (usernameInput == null || usernameInput.isBlank() || password == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password.");
        }

        List<UserWithHash> matches = jdbcTemplate.query(
                "SELECT user_id, username, password_hash FROM Users WHERE username = ? COLLATE NOCASE",
                (rs, rowNum) -> new UserWithHash(
                        rs.getLong("user_id"),
                        rs.getString("username"),
                        rs.getString("password_hash")),
                usernameInput.trim());

        if (matches.isEmpty() || !passwordEncoder.matches(password, matches.get(0).passwordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password.");
        }

        UserWithHash user = matches.get(0);
        return new UserResponse(user.userId(), user.username());
    }

    public UserResponse findById(long userId) {
        List<UserResponse> users = jdbcTemplate.query(
                "SELECT user_id, username FROM Users WHERE user_id = ?",
                (rs, rowNum) -> new UserResponse(rs.getLong("user_id"), rs.getString("username")),
                userId);

        if (users.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Your session is no longer valid.");
        }
        return users.get(0);
    }

    public UserResponse findByUsername(String username) {
        return jdbcTemplate.queryForObject(
                "SELECT user_id, username FROM Users WHERE username = ? COLLATE NOCASE",
                (rs, rowNum) -> new UserResponse(rs.getLong("user_id"), rs.getString("username")),
                username);
    }

    public List<UserResponse> listUsers() {
        return jdbcTemplate.query(
                "SELECT user_id, username FROM Users ORDER BY username COLLATE NOCASE",
                (rs, rowNum) -> new UserResponse(rs.getLong("user_id"), rs.getString("username")));
    }

    private boolean usernameExists(String username) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Users WHERE username = ? COLLATE NOCASE",
                Integer.class, username);
        return count != null && count > 0;
    }

    private String normalizeUsername(String username) {
        if (username == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username is required.");
        }
        return username.trim();
    }

    private record UserWithHash(long userId, String username, String passwordHash) {
    }
}
