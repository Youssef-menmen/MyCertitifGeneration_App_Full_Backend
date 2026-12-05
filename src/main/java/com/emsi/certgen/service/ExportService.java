package com.emsi.certgen.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emsi.certgen.dto.ExportDtos.CertificateDto;
import com.emsi.certgen.dto.ExportDtos.ExportHistoryDto;
import com.emsi.certgen.dto.ExportDtos.RecordExportRequest;
import com.emsi.certgen.dto.ExportDtos.RecordExportResponse;
import com.emsi.certgen.dto.ExportDtos.StudentItem;
import com.emsi.certgen.dto.PageResponse;
import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.ExportHistory;
import com.emsi.certgen.entity.GeneratedCertificate;
import com.emsi.certgen.exception.ApiException;
import com.emsi.certgen.repository.AdminRepository;
import com.emsi.certgen.repository.ExportHistoryRepository;
import com.emsi.certgen.repository.GeneratedCertificateRepository;

@Service
public class ExportService {

    private final AdminRepository adminRepository;
    private final ExportHistoryRepository exportRepository;
    private final GeneratedCertificateRepository certificateRepository;

    public ExportService(AdminRepository adminRepository, ExportHistoryRepository exportRepository,
                         GeneratedCertificateRepository certificateRepository) {
        this.adminRepository = adminRepository;
        this.exportRepository = exportRepository;
        this.certificateRepository = certificateRepository;
    }

    private static String clean(String s, int max) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    /** Enregistre un lot (export_history) et une ligne par étudiant (generated_certificates). */
    @Transactional
    public RecordExportResponse record(Long adminId, RecordExportRequest req) {
        Admin admin = adminRepository.findById(adminId).orElseThrow(() -> ApiException.unauthorized("Compte introuvable."));
        ExportHistory batch = new ExportHistory();
        batch.setAdmin(admin);
        batch.setAdminUsername(admin.getUsername());
        batch.setAdminName(admin.getFullName());
        batch.setExportType(req.exportType());
        batch.setTemplateName(clean(req.templateName(), 255));
        batch.setFontName(clean(req.fontName(), 80));
        batch.setCertificateCount(req.students().size());
        batch = exportRepository.save(batch);

        List<GeneratedCertificate> rows = new ArrayList<>(req.students().size());
        for (StudentItem s : req.students()) {
            GeneratedCertificate c = new GeneratedCertificate();
            c.setNom(clean(s.nom(), 150));
            c.setPrenom(clean(s.prenom(), 150));
            c.setEmail(clean(s.email(), 190));
            c.setAdmin(admin);
            c.setAdminUsername(admin.getUsername());
            c.setExportType(req.exportType());
            c.setTemplateName(batch.getTemplateName());
            c.setBatch(batch);
            rows.add(c);
        }
        certificateRepository.saveAll(rows);
        return new RecordExportResponse(batch.getId(), rows.size());
    }

    @Transactional(readOnly = true)
    public PageResponse<ExportHistoryDto> listExports(int page, int size) {
        return PageResponse.of(exportRepository.findAllByOrderByCreatedAtDesc(pageRequest(page, size, null)),
                ExportHistoryDto::from);
    }

    @Transactional(readOnly = true)
    public List<ExportHistory> allExports() {
        return exportRepository.findAllByOrderByCreatedAtDesc();
    }

    static Specification<GeneratedCertificate> studentFilter(String q, Long batchId) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (batchId != null) {
                predicates.add(cb.equal(root.get("batch").get("id"), batchId));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("nom")), like),
                        cb.like(cb.lower(root.<String>get("prenom")), like),
                        cb.like(cb.lower(root.<String>get("email")), like),
                        cb.like(cb.lower(root.<String>get("adminUsername")), like),
                        cb.like(cb.lower(root.<String>get("templateName")), like)));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public PageResponse<CertificateDto> listStudents(String q, Long batchId, int page, int size) {
        Page<GeneratedCertificate> result = certificateRepository.findAll(studentFilter(q, batchId),
                pageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        return PageResponse.of(result, CertificateDto::from);
    }

    @Transactional(readOnly = true)
    public List<CertificateDto> allStudents(String q, Long batchId) {
        return certificateRepository.findAll(studentFilter(q, batchId),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")))
                .stream().map(CertificateDto::from).toList();
    }

    static PageRequest pageRequest(int page, int size, Sort sort) {
        int p = Math.max(0, page);
        int s = Math.min(200, Math.max(1, size));
        return sort == null ? PageRequest.of(p, s) : PageRequest.of(p, s, sort);
    }
}
