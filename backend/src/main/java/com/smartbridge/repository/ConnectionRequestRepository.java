package com.smartbridge.repository;

import com.smartbridge.entity.ConnectionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ConnectionRequestRepository
        extends JpaRepository<ConnectionRequest, Long> {

    boolean existsByHostIdAndReceiverIdAndStatus(
        Long hostId, Long receiverId, String status
    );

    List<ConnectionRequest> findByHostUserIdAndStatus(
        Long userId, String status
    );

    List<ConnectionRequest> findByReceiver_Id(Long receiverId);
}
