package com.ems.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "permissions")
@Getter
@Setter
@NoArgsConstructor
public class Permission {
    @Id
    @Column(length = 100, nullable = false)
    private String code;

    @Column(name = "domain_name", length = 50, nullable = false)
    private String domain;

    @Column(name = "action_name", length = 50, nullable = false)
    private String action;

    @Column(nullable = false, length = 200)
    private String description;
}