package com.dbu.noncafe.review;

import com.dbu.noncafe.audit.AuditLog;
import com.dbu.noncafe.audit.AuditLogRepository;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only view of the append-only audit log. ICT_ADMIN sees everything; CAFE_MANAGER sees business actions only. */
@Service
public class AuditQueryService {
    public record Entry(long id, Instant at, String actorType, String actorId, String action, String outcome,
                        String detail, String targetType, String targetId) {}

    private static final List<String> MANAGER_VISIBLE = List.of("REGISTRATION", "REPORT", "CONFIG", "DELEGATION");

    private final AuditLogRepository repository;

    public AuditQueryService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ReviewDtos.PageDto<Entry> list(StaffPrincipal actor, String action, String actorId, int page, int size) {
        boolean ict = actor.hasRole(Roles.ICT_ADMIN);
        if (!ict && !actor.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Specification<AuditLog> spec = (root, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (!ict) {
                p.add(root.get("targetType").in(MANAGER_VISIBLE));
            }
            if (action != null && !action.isBlank()) {
                p.add(cb.equal(root.get("action"), action.trim()));
            }
            if (actorId != null && !actorId.isBlank()) {
                p.add(cb.equal(root.get("actorId"), actorId.trim()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Page<AuditLog> r = repository.findAll(spec,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "occurredAt")));
        return new ReviewDtos.PageDto<>(r.getContent().stream().map(a -> new Entry(a.getId(), a.getOccurredAt(),
                a.getActorType(), a.getActorId(), a.getAction(), a.getOutcome(), a.getDetail(), a.getTargetType(),
                a.getTargetId())).toList(), r.getNumber(), r.getSize(), r.getTotalElements());
    }
}
