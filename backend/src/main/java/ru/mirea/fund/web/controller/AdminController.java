package ru.mirea.fund.web.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fund.web.dto.AuditView;
import ru.mirea.fund.web.dto.AuthDtos;
import ru.mirea.fund.web.dto.PageResponse;
import ru.mirea.fund.web.filter.QueryRules;
import ru.mirea.fund.web.security.FundPrincipal;
import ru.mirea.fund.web.service.AuditService;
import ru.mirea.fund.web.service.UserService;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserService users;
    private final AuditService audit;

    public AdminController(UserService users, AuditService audit) {
        this.users = users;
        this.audit = audit;
    }

    @GetMapping("/users")
    PageResponse<AuthDtos.User> users(@RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size,
                                    @RequestParam(defaultValue = "email,asc") String sort) {
        return users.list(QueryRules.page(page, size, QueryRules.sort(sort, Set.of("email", "name", "active"))));
    }

    @PostMapping("/users")
    ResponseEntity<AuthDtos.ProvisionedUser> create(@Valid @RequestBody AuthDtos.UserInput input,
                                                    @AuthenticationPrincipal FundPrincipal actor) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(users.create(input, actor));
    }

    @PutMapping("/users/{id}")
    AuthDtos.User update(@PathVariable UUID id, @Valid @RequestBody AuthDtos.UserInput input,
                         @AuthenticationPrincipal FundPrincipal actor) {
        return users.update(id, input, actor);
    }

    @PostMapping("/users/{id}/reset-password")
    ResponseEntity<AuthDtos.ProvisionedUser> reset(@PathVariable UUID id,
                                                   @AuthenticationPrincipal FundPrincipal actor) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(users.reset(id, actor));
    }

    @GetMapping("/audit")
    PageResponse<AuditView> audit(@RequestParam(required = false) @Size(max = 150) String q,
                                 @RequestParam(required = false) @Size(max = 32) String eventType,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size,
                                 @RequestParam(defaultValue = "occurredAt,desc") String sort) {
        return audit.search(q, eventType, QueryRules.page(page, size,
                QueryRules.sort(sort, Set.of("occurredAt", "actor", "eventType", "entityType"))));
    }
}
