package com.emsi.certgen.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.Invitation;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {

    Optional<Invitation> findByTokenHash(String tokenHash);

    /** Invitations ni acceptées ni annulées (y compris expirées). */
    List<Invitation> findAllByAcceptedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc();

    List<Invitation> findAllByEmailIgnoreCaseAndAcceptedAtIsNullAndRevokedAtIsNull(String email);

    @Modifying
    @Query("update Invitation i set i.createdBy = null where i.createdBy = :admin")
    int detachAdmin(@Param("admin") Admin admin);
}
