package ru.mirea.fund.web.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import ru.mirea.fund.web.domain.AuditEvent;
import ru.mirea.fund.web.dto.AuditView;
import ru.mirea.fund.web.dto.PageResponse;
import ru.mirea.fund.web.filter.CorrelationFilter;
import ru.mirea.fund.web.filter.QueryRules;
import ru.mirea.fund.web.repository.AuditRepository;
import ru.mirea.fund.web.security.FundPrincipal;

import java.util.UUID;

@Service
public class AuditService {
    private final AuditRepository events;

    public AuditService(AuditRepository events) {
        this.events = events;
    }

    public void record(FundPrincipal actor, String type, String entity, UUID id, String details) {
        record(actor.id(), actor.email(), type, entity, id, details);
    }

    public void record(UUID userId, String actor, String type, String entity, UUID id, String details) {
        UUID correlation = UUID.randomUUID();
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            if (request.getAttribute(CorrelationFilter.ATTRIBUTE) instanceof UUID idFromRequest) {
                correlation = idFromRequest;
            }
        }
        events.save(new AuditEvent(userId, actor, type, entity, id, details, correlation));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditView> search(String text, String type, Pageable page) {
        Specification<AuditEvent> spec = (root, query, cb) -> cb.conjunction();
        if (text != null && !text.isBlank()) {
            String pattern = QueryRules.contains(text);
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("actor")), pattern, '\\'),
                    cb.like(cb.lower(root.get("details")), pattern, '\\'),
                    cb.like(cb.lower(root.get("eventType")), pattern, '\\')));
        }
        if (type != null && !type.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("eventType"), type));
        }
        return PageResponse.from(events.findAll(spec, page).map(AuditView::from));
    }
}
