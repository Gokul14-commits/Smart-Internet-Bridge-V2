package com.smartbridge.repository;

import com.smartbridge.entity.Host;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HostRepository extends JpaRepository<Host, Long> {

    List<Host> findByStatus(String status);

    List<Host> findByStatusAndUserIdNot(String status, Long userId);

    boolean existsByUserIdAndStatus(Long userId, String status);

    java.util.Optional<Host> findFirstByUserIdAndStatus(
        Long userId, String status);
}
