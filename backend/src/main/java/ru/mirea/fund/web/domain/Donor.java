package ru.mirea.fund.web.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "donors")
public class Donor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid = UUID.randomUUID();
    @Column(nullable = false, length = 100)
    private String fullName;
    @Column(nullable = false, length = 100, unique = true)
    private String email;
    @Column(nullable = false, length = 20)
    private String phone;
    @Column(nullable = false, length = 50)
    private String city;
    @Column(nullable = false)
    private LocalDate registeredAt = LocalDate.now();
    @Column(nullable = false)
    private boolean active = true;

    public Donor() {}

    public void edit(String fullName, String email, String phone, String city, boolean active) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.city = city;
        this.active = active;
    }

    public Integer getId() { return id; }
    public UUID getUuid() { return uuid; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getCity() { return city; }
    public LocalDate getRegisteredAt() { return registeredAt; }
    public boolean isActive() { return active; }
}
