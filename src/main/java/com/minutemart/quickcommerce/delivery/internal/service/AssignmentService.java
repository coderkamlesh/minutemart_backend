package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentReceipt;
import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentRequest;
import com.minutemart.quickcommerce.delivery.internal.enums.AssignmentErrorCode;
import com.minutemart.quickcommerce.delivery.internal.exception.AssignmentException;
import com.minutemart.quickcommerce.delivery.internal.repository.AssignmentRepository;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssignmentService {
    private final AssignmentRepository assignments;
    private final AssignmentEligibility eligibility;

    @Transactional(readOnly = true)
    public AssignmentReceipt current(UUID storeId, UUID packageId, Set<String> roles) {
        requireAdmin(roles);
        return assignments.current(storeId, packageId).orElseThrow(() ->
                new AssignmentException(HttpStatus.NOT_FOUND, AssignmentErrorCode.ASSIGNMENT_NOT_FOUND));
    }

    @Transactional
    public AssignmentReceipt assign(UUID storeId, UUID packageId, UUID actor, Set<String> roles,
            AssignmentRequest request) {
        requireAdmin(roles);
        UUID orderId = assignments.lockIntake(storeId, packageId).orElseThrow(() ->
                new AssignmentException(HttpStatus.NOT_FOUND, AssignmentErrorCode.ASSIGNMENT_PACKAGE_NOT_FOUND));
        var previous = assignments.byOperation(request.operationId());
        if (previous.isPresent()) {
            return replay(previous.get(), packageId, actor, request);
        }

        var current = assignments.current(storeId, packageId);
        Long version = current.map(AssignmentReceipt::version).orElse(null);
        if (!Objects.equals(version, request.expectedVersion())) {
            throw new AssignmentException(HttpStatus.CONFLICT, AssignmentErrorCode.ASSIGNMENT_VERSION_CONFLICT);
        }
        if (current.isPresent() && current.get().partnerId().equals(request.partnerId())) {
            throw new AssignmentException(HttpStatus.CONFLICT, AssignmentErrorCode.ASSIGNMENT_PARTNER_UNCHANGED);
        }
        eligibility.requireEligible(storeId, packageId, orderId, request.partnerId());
        if (!assignments.append(packageId, request.partnerId(), request.operationId(), actor,
                version == null ? 0L : version + 1)) {
            throw operationConflict();
        }
        return assignments.byOperation(request.operationId()).orElseThrow();
    }

    private AssignmentReceipt replay(AssignmentReceipt saved, UUID packageId, UUID actor, AssignmentRequest request) {
        Long expected = saved.version() == 0 ? null : saved.version() - 1;
        if (!saved.packageId().equals(packageId) || !saved.assignedBy().equals(actor)
                || !saved.partnerId().equals(request.partnerId())
                || !Objects.equals(expected, request.expectedVersion())) {
            throw operationConflict();
        }
        return saved;
    }

    private AssignmentException operationConflict() {
        return new AssignmentException(HttpStatus.CONFLICT, AssignmentErrorCode.ASSIGNMENT_OPERATION_CONFLICT);
    }

    private void requireAdmin(Set<String> roles) {
        if (!roles.contains("ADMIN")) {
            throw new AssignmentException(HttpStatus.FORBIDDEN, AssignmentErrorCode.ASSIGNMENT_ADMIN_REQUIRED);
        }
    }
}
