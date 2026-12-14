package com.evgrid.booking.repository;

import com.evgrid.booking.domain.ConnectorLock;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ConnectorLockInitializer {

    private final ConnectorLockRepository lockRepository;

    public ConnectorLockInitializer(ConnectorLockRepository lockRepository) {
        this.lockRepository = lockRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void ensureLockRowExists(UUID connectorId) {
        if (lockRepository.existsById(connectorId)) {
            return;
        }
        try {
            lockRepository.saveAndFlush(new ConnectorLock(connectorId));
        } catch (DataIntegrityViolationException ignored) {
            // Another concurrent transaction created the lock row first
        }
    }
}
