package com.emsi.certgen.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.emsi.certgen.entity.ExportHistory;
import com.emsi.certgen.entity.ExportType;
import com.emsi.certgen.entity.GeneratedCertificate;
import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ExportDtos {

    private ExportDtos() {}

    public record StudentItem(@Size(max = 150) String nom, @Size(max = 150) String prenom, @Size(max = 190) String email) {}

    public record RecordExportRequest(
            @NotNull(message = "Type d'export requis") ExportType exportType,
            @Size(max = 255) String templateName,
            @Size(max = 80) String fontName,
            @NotEmpty(message = "Liste d'étudiants vide") @Size(max = 20000, message = "20 000 étudiants maximum par lot")
            List<@Valid StudentItem> students) {}

    public record RecordExportResponse(Long batchId, int certificateCount) {}

    public record ExportHistoryDto(
            Long id,
            String adminUsername,
            String adminName,
            ExportType exportType,
            String templateName,
            String fontName,
            int certificateCount,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime createdAt) {

        public static ExportHistoryDto from(ExportHistory e) {
            return new ExportHistoryDto(e.getId(), e.getAdminUsername(), e.getAdminName(), e.getExportType(),
                    e.getTemplateName(), e.getFontName(), e.getCertificateCount(), e.getCreatedAt());
        }
    }

    public record CertificateDto(
            Long id,
            String nom,
            String prenom,
            String email,
            String adminUsername,
            ExportType exportType,
            String templateName,
            Long batchId,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime createdAt) {

        public static CertificateDto from(GeneratedCertificate c) {
            return new CertificateDto(c.getId(), c.getNom(), c.getPrenom(), c.getEmail(), c.getAdminUsername(),
                    c.getExportType(), c.getTemplateName(), c.getBatch().getId(), c.getCreatedAt());
        }
    }

    public record StatsDto(
            long totalBatches,
            long totalCertificates,
            long distinctStudents,
            long totalAdmins,
            List<ExportHistoryDto> recentExports) {}
}
