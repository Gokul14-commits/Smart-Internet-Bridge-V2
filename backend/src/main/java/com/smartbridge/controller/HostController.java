package com.smartbridge.controller;

import com.smartbridge.entity.Host;
import com.smartbridge.entity.User;
import com.smartbridge.repository.HostRepository;
import com.smartbridge.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/hosts")
public class HostController {

    private final HostRepository hostRepository;
    private final UserRepository userRepository;

    public HostController(
            HostRepository hostRepository,
            UserRepository userRepository) {
        this.hostRepository = hostRepository;
        this.userRepository = userRepository;
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerHost(
            @RequestBody Map<String, String> request,
            Authentication authentication) {

        String deviceName = request.get("deviceName");

        if (deviceName == null || deviceName.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Device name is required");
        }

        User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"));

        var existingHost = hostRepository.findFirstByUserIdAndStatus(
            user.getId(), "AVAILABLE");

        if (existingHost.isPresent()) {
            Host host = existingHost.get();

            return ResponseEntity.ok(Map.of(
                "message", "Host already registered",
                "hostId", host.getId(),
                "deviceName", host.getDeviceName(),
                "status", host.getStatus()
            ));
        }

        Host host = new Host();
        host.setUser(user);
        host.setDeviceName(deviceName.trim());
        host.setStatus("AVAILABLE");

        Host savedHost = hostRepository.save(host);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
            "message", "Host registered successfully",
            "hostId", savedHost.getId(),
            "deviceName", savedHost.getDeviceName(),
            "status", savedHost.getStatus()
        ));
    }

    @GetMapping("/available")
    public ResponseEntity<?> getAvailableHosts(Authentication authentication) {

        User user = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"));

        var hosts = hostRepository.findByStatusAndUserIdNot(
            "AVAILABLE", user.getId());

        var response = hosts.stream().map(host -> Map.of(
            "hostId", host.getId(),
            "deviceName", host.getDeviceName(),
            "hostName", host.getUser().getName(),
            "status", host.getStatus()
        )).toList();

        return ResponseEntity.ok(response);
    }
}
