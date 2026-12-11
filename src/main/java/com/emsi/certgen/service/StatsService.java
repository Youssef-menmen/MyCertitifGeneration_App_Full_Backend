package com.emsi.certgen.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emsi.certgen.dto.ExportDtos.ExportHistoryDto;
import com.emsi.certgen.dto.ExportDtos.StatsDto;
import com.emsi.certgen.repository.AdminRepository;
import com.emsi.certgen.repository.ExportHistoryRepository;
import com.emsi.certgen.repository.GeneratedCertificateRepository;

@Service
public class StatsService {

    private final ExportHistoryRepository exportRepository;
    private final GeneratedCertificateRepository certificateRepository;
    private final AdminRepository adminRepository;

    public StatsService(ExportHistoryRepository exportRepository, GeneratedCertificateRepository certificateRepository,
                        AdminRepository adminRepository) {
        this.exportRepository = exportRepository;
        this.certificateRepository = certificateRepository;
        this.adminRepository = adminRepository;
    }

    @Transactional(readOnly = true)
    public StatsDto stats() {
        return new StatsDto(
                exportRepository.count(),
                certificateRepository.count(),
                certificateRepository.countDistinctStudents(),
                adminRepository.count(),
                exportRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 5)).getContent().stream()
                        .map(ExportHistoryDto::from).toList());
    }
}
