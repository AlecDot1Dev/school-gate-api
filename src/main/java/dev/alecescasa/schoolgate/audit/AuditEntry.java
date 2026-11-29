package dev.alecescasa.schoolgate.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** One line in the audit log. Written only by the audit aspect, never changed. */
@Entity
@Table(name = "audit_log")
public class AuditEntry {

    // IDENTITY: the database numbers the rows (bigint generated always as identity).
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40, updatable = false)
    private String action;

    @Column(nullable = false, length = 40, updatable = false)
    private String entity;

    @Column(name = "entity_id", length = 64, updatable = false)
    private String entityId;

    @Column(nullable = false, length = 500, updatable = false)
    private String details;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant at;

    protected AuditEntry() {
    }

    public AuditEntry(String action, String entity, String entityId, String details) {
        this.action = action;
        this.entity = entity;
        this.entityId = entityId;
        this.details = details;
    }

    public Long getId() {
        return id;
    }

    public String getAction() {
        return action;
    }

    public String getEntity() {
        return entity;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getDetails() {
        return details;
    }

    public Instant getAt() {
        return at;
    }
}
