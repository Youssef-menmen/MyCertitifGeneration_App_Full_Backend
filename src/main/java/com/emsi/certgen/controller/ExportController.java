package com.emsi.certgen.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.emsi.certgen.dto.ExportDtos.CertificateDto;
import com.emsi.certgen.dto.ExportDtos.ExportHistoryDto;
import com.emsi.certgen.dto.ExportDtos.RecordExportRequest;
import com.emsi.certgen.dto.ExportDtos.RecordExportResponse;
import com.emsi.certgen.dto.ExportDtos.StatsDto;
import com.emsi.certgen.dto.PageResponse;
import com.emsi.certgen.entity.ExportHistory;
import com.emsi.certgen.security.CurrentAdmin;
import com.emsi.certgen.service.CsvExporter;
import com.emsi.certgen.service.ExportService;
import com.emsi.certgen.service.StatsService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
public class ExportController {

    private final ExportService exportService;
    private final StatsService statsService;

    public ExportController(ExportService exportService, StatsService statsService) {
        this.exportService = exportService;
        this.statsService = statsService;
    }

    /** Appelé par le frontend après chaque export (tout admin connecté). */
    @PostMapping("/exports/record")
    @ResponseStatus(HttpStatus.CREATED)
    public RecordExportResponse record(@Valid @RequestBody RecordExportRequest req) {
        return exportService.record(CurrentAdmin.get().id(), req);
    }

    /* ----- Super admin ----- */

    @GetMapping("/stats")
    public StatsDto stats() {
        return statsService.stats();
    }

    @GetMapping("/exports")
    public PageResponse<ExportHistoryDto> exports(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return exportService.listExports(page, size);
    }

    @GetMapping("/exports/export.csv")
    public ResponseEntity<byte[]> exportsCsv() {
        List<ExportHistory> rows = exportService.allExports();
        return CsvExporter.response("historique_exports.csv",
                List.of("Lot", "Date", "Admin", "Nom de l'admin", "Type d'export", "Modèle", "Police", "Certificats"),
                rows.stream().map(e -> List.<Object>of(
                        e.getId(), CsvExporter.date(e.getCreatedAt()), e.getAdminUsername(),
                        e.getAdminName() == null ? "" : e.getAdminName(), e.getExportType().name(),
                        e.getTemplateName() == null ? "" : e.getTemplateName(),
                        e.getFontName() == null ? "" : e.getFontName(), e.getCertificateCount())).toList());
    }

    @GetMapping("/students")
    public PageResponse<CertificateDto> students(@RequestParam(required = false) String q,
                                                 @RequestParam(required = false) Long batchId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return exportService.listStudents(q, batchId, page, size);
    }

    @GetMapping("/students/export.csv")
    public ResponseEntity<byte[]> studentsCsv(@RequestParam(required = false) String q,
                                              @RequestParam(required = false) Long batchId) {
        List<CertificateDto> rows = exportService.allStudents(q, batchId);
        return CsvExporter.response("etudiants_certifies.csv",
                List.of("Nom", "Prénom", "Email", "Admin", "Date", "Type d'export", "Modèle", "Lot"),
                rows.stream().map(c -> List.<Object>of(
                        nz(c.nom()), nz(c.prenom()), nz(c.email()), c.adminUsername(),
                        CsvExporter.date(c.createdAt()), c.exportType().name(), nz(c.templateName()), c.batchId()))
                        .toList());
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
