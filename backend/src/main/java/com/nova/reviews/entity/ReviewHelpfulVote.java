package com.nova.reviews.entity;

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
@Table(name = "review_helpful_votes", uniqueConstraints =
        @UniqueConstraint(name = "uq_review_helpful_user", columnNames = {"review_id", "user_id"}))
public class ReviewHelpfulVote {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReviewHelpfulVote() {}

    public ReviewHelpfulVote(Review review, UserAccount user) {
        this.review = review;
        this.user = user;
    }

    @PrePersist void beforeInsert() { createdAt = Instant.now(); }
}
