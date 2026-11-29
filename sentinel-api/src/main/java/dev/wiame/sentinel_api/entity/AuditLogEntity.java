package dev.wiame.sentinel_api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One row per response action attempted on a pod (quarantine / undo).
 */
@Entity
@Table(name = "audit_log")
public class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @Column(nullable = false)
    private String actor;

    
    @Column(nullable = false)
    private String action;

    @Column(nullable = false)
    private String namespace;

    @Column(name = "pod_name", nullable = false)
    private String podName;

    
    @Column(name = "incident_id")
    private Long incidentId;

    
    @Column(nullable = false)
    private String result;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AuditLogEntity() {
        
    }

    public AuditLogEntity(String actor, String action, String namespace,
                          String podName, Long incidentId, String result) {
        this.actor = actor;
        this.action = action;
        this.namespace = namespace;
        this.podName = podName;
        this.incidentId = incidentId;
        this.result = result;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }

    public String getActor() { return actor; }
    public void setActor(String actor) { this.actor = actor; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getNamespace() { return namespace; }
    public void setNamespace(String namespace) { this.namespace = namespace; }

    public String getPodName() { return podName; }
    public void setPodName(String podName) { this.podName = podName; }

    public Long getIncidentId() { return incidentId; }
    public void setIncidentId(Long incidentId) { this.incidentId = incidentId; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public Instant getCreatedAt() { return createdAt; }
}