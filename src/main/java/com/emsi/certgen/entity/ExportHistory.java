package com.emsi.certgen.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** Un lot = un export (ZIP, PDF séparés ou PDF unitaire). */
@Entity
@Table(name = "export_history", indexes = @Index(name = "idx_export_created", columnList = "created_at"))
public class ExportHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null si l'admin a été supprimé ; adminUsername conserve la trace. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_id")
    private Admin admin;

    @Column(nullable = false, length = 80)
    private String adminUsername;

    @Column(length = 150)
    private String adminName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExportType exportType;

    @Column(length = 255)
    private String templateName;

    @Column(length = 80)
    private String fontName;

    @Column(nullable = false)
    private int certificateCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Admin getAdmin() { return admin; }
    public void setAdmin(Admin admin) { this.admin = admin; }
    public String getAdminUsername() { return adminUsername; }
    public void setAdminUsername(String adminUsername) { this.adminUsername = adminUsername; }
    public String getAdminName() { return adminName; }
    public void setAdminName(String adminName) { this.adminName = adminName; }
    public ExportType getExportType() { return exportType; }
    public void setExportType(ExportType exportType) { this.exportType = exportType; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public String getFontName() { return fontName; }
    public void setFontName(String fontName) { this.fontName = fontName; }
    public int getCertificateCount() { return certificateCount; }
    public void setCertificateCount(int certificateCount) { this.certificateCount = certificateCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
