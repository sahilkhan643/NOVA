package com.nova.social.entity;

import com.nova.auth.entity.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "social_message_reports", uniqueConstraints =
        @UniqueConstraint(name = "uq_social_message_report", columnNames = {"message_id", "reporter_user_id"}))
public class SocialMessageReport {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private SocialGroup group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "message_id", nullable = false)
    private SocialGroupMessage message;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_user_id", nullable = false)
    private UserAccount reporter;

    @Column(nullable = false, length = 48)
    private String reason;

    @Column(length = 1000)
    private String details;

    @Column(nullable = false, length = 24)
    private String status = "PENDING";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SocialMessageReport() {}

    public SocialMessageReport(SocialGroup group, SocialGroupMessage message, UserAccount reporter,
                              String reason, String details) {
        this.group = group;
        this.message = message;
        this.reporter = reporter;
        this.reason = reason.strip();
        this.details = details == null || details.isBlank() ? null : details.strip();
    }

    @PrePersist void beforeInsert() { createdAt = Instant.now(); }
    public Long getId() { return id; }
    public SocialGroup getGroup() { return group; }
    public SocialGroupMessage getMessage() { return message; }
    public UserAccount getReporter() { return reporter; }
    public String getReason() { return reason; }
    public String getDetails() { return details; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setStatus(String status) { this.status = status; }
}
