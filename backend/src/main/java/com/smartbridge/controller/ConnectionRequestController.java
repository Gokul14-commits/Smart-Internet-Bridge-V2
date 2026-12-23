package com.smartbridge.controller;

import com.smartbridge.entity.ConnectionRequest;
import com.smartbridge.entity.Host;
import com.smartbridge.entity.User;
import com.smartbridge.repository.ConnectionRequestRepository;
import com.smartbridge.repository.HostRepository;
import com.smartbridge.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/connection-requests")
public class ConnectionRequestController {

    private final ConnectionRequestRepository requestRepository;
    private final HostRepository hostRepository;
    private final UserRepository userRepository;

    public ConnectionRequestController(
            ConnectionRequestRepository requestRepository,
            HostRepository hostRepository,
            UserRepository userRepository) {
        this.requestRepository = requestRepository;
        this.hostRepository = hostRepository;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<?> sendRequest(
            @RequestBody Map<String, Long> body,
            Authentication authentication) {

        Long hostId = body.get("hostId");

        if (hostId == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Host ID is required");
        }

        User receiver = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"));

        Host host = hostRepository.findById(hostId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Host not found"));

        if (!"AVAILABLE".equals(host.getStatus())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Host is not available");
        }

        if (host.getUser().getId().equals(receiver.getId())) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "You cannot request your own Host");
        }

        if (requestRepository.existsByHostIdAndReceiverIdAndStatus(
                hostId, receiver.getId(), "PENDING")) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Request already pending");
        }

        ConnectionRequest request = new ConnectionRequest();
        request.setHost(host);
        request.setReceiver(receiver);
        request.setStatus("PENDING");

        ConnectionRequest saved = requestRepository.save(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
            "message", "Connection request sent successfully",
            "requestId", saved.getId(),
            "hostId", hostId,
            "status", saved.getStatus()
        ));
    }

    @GetMapping("/incoming")
    public ResponseEntity<?> getIncomingRequests(Authentication authentication) {

        User hostUser = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"));

        var requests = requestRepository.findByHostUserIdAndStatus(
            hostUser.getId(), "PENDING");

        var response = requests.stream().map(request -> Map.of(
            "requestId", request.getId(),
            "receiverName", request.getReceiver().getName(),
            "receiverEmail", request.getReceiver().getEmail(),
            "hostDevice", request.getHost().getDeviceName(),
            "status", request.getStatus()
        )).toList();

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{requestId}/decision")
    public ResponseEntity<?> decideRequest(
            @PathVariable Long requestId,
            @RequestBody Map<String, String> body,
            Authentication authentication) {

        String decision = body.get("decision");

        if (!"ACCEPTED".equals(decision) && !"REJECTED".equals(decision)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Decision must be ACCEPTED or REJECTED");
        }

        User hostUser = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"));

        ConnectionRequest request = requestRepository.findById(requestId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Request not found"));

        if (!request.getHost().getUser().getId().equals(hostUser.getId())) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN, "You cannot decide this request");
        }

        if (!"PENDING".equals(request.getStatus())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Request has already been decided");
        }

        request.setStatus(decision);
        requestRepository.save(request);

        return ResponseEntity.ok(Map.of(
            "message", "Connection request " + decision.toLowerCase(),
            "requestId", request.getId(),
            "status", request.getStatus()
        ));
    }

    @GetMapping("/my-requests")
    public ResponseEntity<?> getMyRequests(Authentication authentication) {

        User receiver = userRepository.findByEmail(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"));

        var requests = requestRepository.findByReceiver_Id(receiver.getId());

        var response = requests.stream().map(request -> Map.of(
            "requestId", request.getId(),
            "hostId", request.getHost().getId(),
            "hostName", request.getHost().getUser().getName(),
            "hostDevice", request.getHost().getDeviceName(),
            "status", request.getStatus()
        )).toList();

        return ResponseEntity.ok(response);
    }
}
