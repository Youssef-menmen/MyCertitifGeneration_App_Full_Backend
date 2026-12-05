package com.emsi.certgen.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.ExportHistory;

public interface ExportHistoryRepository extends JpaRepository<ExportHistory, Long> {

    Page<ExportHistory> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<ExportHistory> findAllByOrderByCreatedAtDesc();

    long countByAdmin(Admin admin);

    @Modifying
    @Query("update ExportHistory e set e.admin = null where e.admin = :admin")
    int detachAdmin(@Param("admin") Admin admin);
}
