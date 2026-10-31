package com.example.vivuviet.service.auth.impl;

import com.example.vivuviet.repository.auth.AuthSessionRepository;
import com.example.vivuviet.repository.auth.BlacklistTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
public class BlacklistCleanupService {

    private final BlacklistTokenRepository blacklistTokenRepository;
    private final AuthSessionRepository authSessionRepository;

    @Scheduled(fixedDelay = 3600000L)
    @Transactional
    public void cleanupExpiredTokens() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        blacklistTokenRepository.deleteExpiredBefore(now);
        authSessionRepository.deleteExpiredBefore(now.minusDays(7));
    }
}
