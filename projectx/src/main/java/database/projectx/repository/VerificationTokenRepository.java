package database.projectx.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import database.projectx.model.UserEmails;
import database.projectx.model.VerificationToken;

import java.time.LocalDateTime;


public interface VerificationTokenRepository extends JpaRepository<VerificationToken, Long>{
    Optional<VerificationToken> findByTokenHash(String tokenHash);

    @Modifying 
    @Query("UPDATE VerificationToken t SET t.usedAt = :now where t.tokenHash = :hash AND usedAt is NULL")
    int markUsed(@Param("hash") String hash, @Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM VerificationToken t WHERE t.userEmail = :userEmail")
    void deleteByUserEmail(@Param("userEmail") UserEmails userEmail);
}
