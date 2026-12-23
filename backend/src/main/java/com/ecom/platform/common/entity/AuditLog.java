package com.ecom.platform.common.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(name = "performed_by")
    private String performedBy; // email of the authenticated user, or "SYSTEM"/"ANONYMOUS"

    @Column(name = "method_signature", length = 255)
    private String methodSignature;

    @Column(columnDefinition = "TEXT")
    private String details; // JSON-ish string of method arguments, for context

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}