package ru.mirea.fund.web.domain;

import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "user_accounts")
public class UserAccount {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true, length = 100)
    private String email;
    @Column(nullable = false, length = 100)
    private String name;
    @Column(nullable = false, length = 60)
    private String passwordHash;
    private boolean active;
    private boolean mustChangePassword;
    @Version
    private Long version;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING) @Column(name = "role", length = 20)
    private Set<Role> roles = new HashSet<>();

    protected UserAccount() {}

    public UserAccount(String email, String name, Set<Role> roles, boolean active, String hash) {
        edit(email, name, roles, active);
        password(hash, true);
    }

    public void edit(String email, String name, Set<Role> roles, boolean active) {
        this.email = email;
        this.name = name;
        this.roles.retainAll(roles);
        this.roles.addAll(roles);
        this.active = active;
    }

    public void password(String hash, boolean temporary) {
        this.passwordHash = hash;
        this.mustChangePassword = temporary;
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isActive() { return active; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public Set<Role> getRoles() { return Set.copyOf(roles); }
}
