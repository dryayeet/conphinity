package com.conphinity.bank.model.entity;

import com.conphinity.bank.model.enums.CustomerStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "customer_id")
    private Long customerId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true, updatable = false)
    private User user;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(name = "pan_number", nullable = false, unique = true, length = 10)
    private String panNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CustomerStatus status = CustomerStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Customer() {
    }

    public Customer(User user, String fullName, String email, String panNumber) {
        this.user = user;
        this.fullName = fullName;
        this.email = email;
        this.panNumber = panNumber;
        this.status = CustomerStatus.ACTIVE;
    }

    public boolean isActive() { return status == CustomerStatus.ACTIVE; }

    public Long getCustomerId() { return customerId; }
    public User getUser() { return user; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPanNumber() { return panNumber; }
    public CustomerStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
