package com.paymentservice.app.domain.reconciliation.entity;

import com.paymentservice.app.domain.reconciliation.constant.ReconciliationFileStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "reconciliation_files")
public class ReconciliationFileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String fileName;

    @Column(nullable = false)
    private LocalDate businessDate;

    @Column(nullable = false, length = 128)
    private String uploadedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ReconciliationFileStatus status;

    @Column(nullable = false, updatable = false)
    private Instant uploadedAt;

    protected ReconciliationFileEntity() {
    }

    public ReconciliationFileEntity(
        String fileName,
        LocalDate businessDate,
        String uploadedBy,
        ReconciliationFileStatus status
    ) {
        this.fileName = fileName;
        this.businessDate = businessDate;
        this.uploadedBy = uploadedBy;
        this.status = status;
    }

    @PrePersist
    void prePersist() {
        this.uploadedAt = Instant.now();
    }

    public void changeStatus(ReconciliationFileStatus status) {
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public LocalDate getBusinessDate() {
        return businessDate;
    }

    public String getUploadedBy() {
        return uploadedBy;
    }

    public ReconciliationFileStatus getStatus() {
        return status;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
