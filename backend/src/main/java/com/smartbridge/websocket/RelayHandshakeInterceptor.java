package com.smartbridge.websocket;

import com.smartbridge.entity.ConnectionRequest;
import com.smartbridge.entity.User;
import com.smartbridge.repository.ConnectionRequestRepository;
import com.smartbridge.repository.UserRepository;
import com.smartbridge.security.JwtService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Optional;

@Component
public class RelayHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RelayHandshakeInterceptor.class);

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ConnectionRequestRepository requestRepository;

    public RelayHandshakeInterceptor(
            JwtService jwtService,
            UserRepository userRepository,
            ConnectionRequestRepository requestRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler handler,
            Map<String, Object> attributes) {

        try {
            String authorization =
                request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

            if (authorization == null ||
                    !authorization.startsWith("Bearer ")) {
                log.warn("Relay authentication rejected: missing or empty Bearer token");
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            String token = authorization.substring(7).trim();

            if (token.isEmpty()) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            Claims claims = jwtService.validateToken(token);
            String email = claims.getSubject();

            if (email == null || email.isBlank()) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            Optional<User> userResult = userRepository.findByEmail(email);

            if (userResult.isEmpty()) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            User user = userResult.get();

            String requestIdValue =
                UriComponentsBuilder.fromUri(request.getURI())
                    .build()
                    .getQueryParams()
                    .getFirst("requestId");

            if (requestIdValue == null) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            Long requestId = Long.parseLong(requestIdValue);

            Optional<ConnectionRequest> requestResult =
                requestRepository.findById(requestId);

            if (requestResult.isEmpty()) {
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }

            ConnectionRequest connectionRequest = requestResult.get();

            if (!"ACCEPTED".equals(connectionRequest.getStatus())) {
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }

            Long userId = user.getId();
            Long hostUserId =
                connectionRequest.getHost().getUser().getId();
            Long receiverUserId =
                connectionRequest.getReceiver().getId();

            String side;

            if (hostUserId.equals(userId)) {
                side = "HOST";
            } else if (receiverUserId.equals(userId)) {
                side = "RECEIVER";
            } else {
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }

            attributes.put("requestId", requestId);
            attributes.put("userId", userId);
            attributes.put("email", email);
            attributes.put("side", side);

            return true;

        } catch (JwtException | IllegalArgumentException exception) {
            log.warn("Relay JWT validation failed: {}", exception.getClass().getSimpleName());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        } catch (Exception exception) {
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler handler,
            Exception exception) {
        // No additional action required.
    }
}
