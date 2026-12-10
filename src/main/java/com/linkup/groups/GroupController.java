package com.linkup.groups;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import com.linkup.auth.AuthController;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    @PostMapping
    public ResponseEntity<GroupResponse> createGroup(
            @RequestBody CreateGroupRequest request,
            HttpServletRequest servletRequest) {
        long currentUserId = AuthController.requireUserId(servletRequest);
        GroupResponse created = groupService.createGroup(
                currentUserId,
                request == null ? null : request.name(),
                request == null ? null : request.memberIds());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public List<GroupResponse> myGroups(HttpServletRequest request) {
        long currentUserId = AuthController.requireUserId(request);
        return groupService.getGroupsForUser(currentUserId);
    }
}
