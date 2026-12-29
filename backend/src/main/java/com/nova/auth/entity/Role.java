package com.nova.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "roles")
public class Role {
    @Id
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String name;

    protected Role() {}

    public Long getId() { return id; }
    public String getName() { return name; }
}
