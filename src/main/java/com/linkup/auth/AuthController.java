package com.linkup.auth;

import java.util.List;
import java.util.Map;

import com.linkup.websocket.SessionRegistry;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {

    public static final String SESSION_USER_ID = "LINKUP_USER_ID";

    private final AuthService authService;
    private final SessionRegistry sessionRegistry;

    public AuthController(
            AuthService authService,
            SessionRegistry sessionRegistry) {

        this.authService = authService;
        this.sessionRegistry = sessionRegistry;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @RequestBody RegisterRequest request) {

        UserResponse user = authService.register(
                request == null ? null : request.username(),
                request == null ? null : request.password());

        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @PostMapping("/login")
    public UserResponse login(
            @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {

        UserResponse user = authService.authenticate(
                request == null ? null : request.username(),
                request == null ? null : request.password());

        HttpSession session = servletRequest.getSession(true);

        // Close sockets associated with the previous login session
        sessionRegistry.closeSessionsForHttpSession(session.getId());

        servletRequest.changeSessionId();

        session.setAttribute(SESSION_USER_ID, user.userId());

        return user;
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {

            String httpSessionId = session.getId();

            session.invalidate();

            // Close WebSocket connections associated with this session
            sessionRegistry.closeSessionsForHttpSession(httpSessionId);
        }

        return ResponseEntity.ok(
                Map.of("message", "Logged out successfully."));
    }

    @GetMapping("/me")
    public UserResponse currentUser(HttpServletRequest request) {

        return authService.findById(requireUserId(request));
    }

    @GetMapping("/users")
    public List<UserResponse> users(HttpServletRequest request) {

        requireUserId(request);

        return authService.listUsers();
    }

    public static long requireUserId(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in first.");
        }

        Object value = session.getAttribute(SESSION_USER_ID);

        if (!(value instanceof Number number)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in first.");
        }

        return number.longValue();
    }
}
