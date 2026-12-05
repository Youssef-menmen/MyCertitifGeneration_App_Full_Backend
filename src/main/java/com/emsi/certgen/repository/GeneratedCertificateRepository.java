package com.emsi.certgen.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.GeneratedCertificate;

public interface GeneratedCertificateRepository
        extends JpaRepository<GeneratedCertificate, Long>, JpaSpecificationExecutor<GeneratedCertificate> {

    /** Étudiants distincts : email si présent, sinon nom|prénom. */
    @Query("select count(distinct coalesce(nullif(lower(c.email), ''), concat(lower(c.nom), '|', lower(c.prenom)))) "
            + "from GeneratedCertificate c")
    long countDistinctStudents();

    long countByAdmin(Admin admin);

    @Modifying
    @Query("update GeneratedCertificate c set c.admin = null where c.admin = :admin")
    int detachAdmin(@Param("admin") Admin admin);
}
