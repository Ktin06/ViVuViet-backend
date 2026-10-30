package com.example.vivuviet.repository.auth;

import com.example.vivuviet.entity.auth.BlacklistToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface BlacklistTokenRepository extends JpaRepository<BlacklistToken, UUID> {

    boolean existsByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from BlacklistToken b where b.expiresAt < :now")
    int deleteExpiredBefore(@Param("now") OffsetDateTime now);
}
