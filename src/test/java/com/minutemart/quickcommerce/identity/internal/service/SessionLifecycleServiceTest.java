package com.minutemart.quickcommerce.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.config.JwtProperties;
import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.config.SecurityProperties;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.entity.RefreshToken;
import com.minutemart.quickcommerce.identity.internal.entity.Session;
import com.minutemart.quickcommerce.identity.internal.enums.RevocationReason;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RefreshTokenRepository;
import com.minutemart.quickcommerce.identity.internal.repository.SessionRepository;
import com.minutemart.quickcommerce.identity.internal.web.RefreshCookieFactory;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class SessionLifecycleServiceTest {

    private static final String SECRET = "test-only-jwt-signing-secret-at-least-32-bytes!";

    private SessionRepository sessionRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private AccountRepository accountRepository;
    private AccountRoleRepository accountRoleRepository;
    private TokenCryptoService tokenCryptoService;
    private JwtDecoder jwtDecoder;
    private SessionLifecycleService sessionLifecycleService;
    private SessionRevocationService sessionRevocationService;

    @BeforeEach
    void setUp() {
        sessionRepository = mock(SessionRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        accountRepository = mock(AccountRepository.class);
        accountRoleRepository = mock(AccountRoleRepository.class);

        OtpProperties otpProperties = new OtpProperties(
                Duration.ofMinutes(5), 5, Duration.ofSeconds(60), 5, Duration.ofMinutes(10), SECRET);
        tokenCryptoService = new TokenCryptoService(otpProperties);

        JwtProperties jwtProperties = new JwtProperties(
                "minutemart-identity", "minutemart-api", SECRET, Duration.ofMinutes(10));
        SecretKeySpec key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        AccessTokenService accessTokenService = new AccessTokenService(
                new NimbusJwtEncoder(new ImmutableSecret<>(key)), jwtProperties);
        jwtDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();

        SecurityProperties securityProperties = new SecurityProperties(
                List.of("http://localhost:3000"),
                new SecurityProperties.RefreshCookie(
                        "mm_refresh", "/api/v1/identity/auth", true, true, "Lax", Duration.ofDays(14)));
        RefreshCookieFactory refreshCookieFactory = new RefreshCookieFactory(securityProperties);

        sessionLifecycleService = new SessionLifecycleService(
                sessionRepository,
                refreshTokenRepository,
                accountRepository,
                new AccountRoleService(accountRoleRepository),
                tokenCryptoService,
                accessTokenService,
                refreshCookieFactory,
                passThroughTransactionTemplate());

        sessionRevocationService = new SessionRevocationService(
                sessionRepository,
                refreshTokenRepository,
                tokenCryptoService,
                refreshCookieFactory);
    }

    @Test
    void refreshRotatesTokenPreservingAbsoluteSessionExpiryAndIssuesValidJwt() {
        UUID accountId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID successorId = UUID.randomUUID();
        String rawToken = tokenCryptoService.generateOpaqueToken();
        String tokenHash = tokenCryptoService.hashOpaqueToken(rawToken);
        Instant now = Instant.now();
        Instant absoluteExpiry = now.plus(Duration.ofDays(7));

        Session session = new Session(accountId, tokenHash, "web", "127.0.0.1", absoluteExpiry, now.minus(Duration.ofDays(7)));
        ReflectionTestUtils.setField(session, "id", sessionId);

        RefreshToken presented = new RefreshToken(sessionId, tokenHash, now.minusSeconds(60), absoluteExpiry);
        ReflectionTestUtils.setField(presented, "id", UUID.randomUUID());

        Account account = new Account(null, "+919876543210", null);
        ReflectionTestUtils.setField(account, "id", accountId);

        when(refreshTokenRepository.findSessionIdByTokenHash(tokenHash)).thenReturn(Optional.of(sessionId));
        when(sessionRepository.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(refreshTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(presented));
        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(accountRoleRepository.findAllByAccountId(accountId))
                .thenReturn(List.of(new AccountRole(accountId, RoleName.CUSTOMER)));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> {
            RefreshToken saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", successorId);
            assertThat(saved.getExpiresAt()).isEqualTo(absoluteExpiry);
            return saved;
        });

        IssuedSessionResult result = sessionLifecycleService.refresh(rawToken);

        assertThat(presented.isConsumed()).isTrue();
        assertThat(presented.getReplacedByTokenId()).isEqualTo(successorId);
        assertThat(session.getRefreshTokenHash()).isNotEqualTo(tokenHash);
        assertThat(result.refreshCookieHeader()).contains("mm_refresh=").contains("HttpOnly").contains("SameSite=Lax");

        Jwt decoded = jwtDecoder.decode(result.accessToken());
        assertThat(decoded.getSubject()).isEqualTo(accountId.toString());
        assertThat(decoded.getClaimAsString("sid")).isEqualTo(sessionId.toString());
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("CUSTOMER");
        assertThat(decoded.getAudience()).containsExactly("minutemart-api");
    }

    @Test
    void refreshRevokesSessionFamilyWhenConsumedTokenIsReplayed() {
        UUID accountId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        String rawToken = tokenCryptoService.generateOpaqueToken();
        String tokenHash = tokenCryptoService.hashOpaqueToken(rawToken);
        Instant now = Instant.now();

        Session session = new Session(accountId, "newer-hash", "web", "127.0.0.1", now.plus(Duration.ofDays(10)), now);
        ReflectionTestUtils.setField(session, "id", sessionId);

        RefreshToken consumed = new RefreshToken(sessionId, tokenHash, now.minusSeconds(120), now.plus(Duration.ofDays(10)));
        consumed.markConsumed(now.minusSeconds(60), UUID.randomUUID());

        when(refreshTokenRepository.findSessionIdByTokenHash(tokenHash)).thenReturn(Optional.of(sessionId));
        when(sessionRepository.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(refreshTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(consumed));

        assertThatThrownBy(() -> sessionLifecycleService.refresh(rawToken))
                .isInstanceOf(IdentityException.class)
                .satisfies(ex -> assertThat(((IdentityException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));

        assertThat(session.isRevoked()).isTrue();
        assertThat(session.getRevocationReason()).isEqualTo(RevocationReason.REPLAY_DETECTED.name());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void refreshRejectsUnknownTokenWithoutRevokingAnything() {
        String rawToken = tokenCryptoService.generateOpaqueToken();
        String tokenHash = tokenCryptoService.hashOpaqueToken(rawToken);
        when(refreshTokenRepository.findSessionIdByTokenHash(tokenHash)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sessionLifecycleService.refresh(rawToken))
                .isInstanceOf(IdentityException.class)
                .satisfies(ex -> assertThat(((IdentityException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));

        verify(sessionRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void logoutRevokesCurrentSessionAndClearsCookie() {
        UUID sessionId = UUID.randomUUID();
        String rawToken = tokenCryptoService.generateOpaqueToken();
        String tokenHash = tokenCryptoService.hashOpaqueToken(rawToken);
        Instant now = Instant.now();
        Session session = new Session(UUID.randomUUID(), tokenHash, "web", "127.0.0.1", now.plusSeconds(3600), now);
        ReflectionTestUtils.setField(session, "id", sessionId);

        when(refreshTokenRepository.findSessionIdByTokenHash(tokenHash)).thenReturn(Optional.of(sessionId));
        when(sessionRepository.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        String clearCookie = sessionRevocationService.logout(rawToken);

        assertThat(session.isRevoked()).isTrue();
        assertThat(session.getRevocationReason()).isEqualTo(RevocationReason.LOGOUT.name());
        assertThat(clearCookie).contains("mm_refresh=").contains("Max-Age=0");
    }

    @Test
    void logoutAllRevokesAllActiveSessionsForAccount() {
        UUID accountId = UUID.randomUUID();
        Instant now = Instant.now();
        Session s1 = new Session(accountId, "h1", "d1", "127.0.0.1", now.plusSeconds(3600), now);
        Session s2 = new Session(accountId, "h2", "d2", "127.0.0.1", now.plusSeconds(3600), now);
        when(sessionRepository.findActiveByAccountIdForUpdate(accountId)).thenReturn(List.of(s1, s2));

        sessionRevocationService.logoutAll(accountId);

        assertThat(s1.isRevoked()).isTrue();
        assertThat(s1.getRevocationReason()).isEqualTo(RevocationReason.LOGOUT_ALL.name());
        assertThat(s2.isRevoked()).isTrue();
        assertThat(s2.getRevocationReason()).isEqualTo(RevocationReason.LOGOUT_ALL.name());
    }

    private static TransactionTemplate passThroughTransactionTemplate() {
        return new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(new SimpleTransactionStatus());
            }
        };
    }
}
