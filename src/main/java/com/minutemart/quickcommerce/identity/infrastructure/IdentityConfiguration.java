package com.minutemart.quickcommerce.identity.infrastructure;

import com.minutemart.quickcommerce.identity.application.IdentityAuthProperties;
import com.minutemart.quickcommerce.identity.application.IdentityClock;
import com.minutemart.quickcommerce.identity.application.InvitationDeliveryPort;
import com.minutemart.quickcommerce.identity.application.OtpCodeGenerator;
import com.minutemart.quickcommerce.identity.application.OtpDeliveryPort;
import com.minutemart.quickcommerce.identity.application.TokenDigester;
import com.minutemart.quickcommerce.identity.application.TokenGenerator;
import com.minutemart.quickcommerce.identity.domain.Invitation;
import com.minutemart.quickcommerce.identity.domain.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;

@Configuration
@EnableConfigurationProperties(IdentityAuthProperties.class)
public class IdentityConfiguration {

    @Bean
    PasswordEncoder identityPasswordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    IdentityClock identityClock() {
        Clock clock = Clock.systemUTC();
        return clock::instant;
    }

    @Bean
    TokenGenerator identityTokenGenerator() {
        SecureRandom random = new SecureRandom();
        return () -> {
            byte[] bytes = new byte[32];
            random.nextBytes(bytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        };
    }

    @Bean
    OtpCodeGenerator identityOtpCodeGenerator() {
        SecureRandom random = new SecureRandom();
        return () -> String.format("%06d", random.nextInt(1_000_000));
    }

    @Bean
    TokenDigester identityTokenDigester() {
        return rawValue -> {
            try {
                byte[] digest = MessageDigest.getInstance("SHA-256")
                        .digest(rawValue.getBytes(StandardCharsets.UTF_8));
                return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
            } catch (NoSuchAlgorithmException exception) {
                throw new IllegalStateException("SHA-256 is not available", exception);
            }
        };
    }

    @Bean
    @Profile("dev")
    OtpDeliveryPort developmentOtpDelivery() {
        return new DevelopmentOtpDelivery();
    }

    @Bean
    @Profile("dev")
    InvitationDeliveryPort developmentInvitationDelivery() {
        return new DevelopmentInvitationDelivery();
    }

    @Bean
    @Profile("!dev")
    OtpDeliveryPort productionOtpDeliveryRequired() {
        throw new IllegalStateException(
                "No production OTP delivery adapter is configured. "
                        + "Start with the 'dev' profile for local development or provide an adapter.");
    }

    @Bean
    @Profile("!dev")
    InvitationDeliveryPort productionInvitationDeliveryRequired() {
        throw new IllegalStateException(
                "No production invitation delivery adapter is configured. "
                        + "Start with the 'dev' profile for local development or provide an adapter.");
    }

    private static final class DevelopmentOtpDelivery implements OtpDeliveryPort {

        private static final Logger log = LoggerFactory.getLogger(DevelopmentOtpDelivery.class);

        @Override
        public void send(PhoneNumber phoneNumber, String code, Instant expiresAt) {
            log.info("DEVELOPMENT OTP delivery -> phone: {}, expiresAt: {}", phoneNumber.masked(), expiresAt);
            log.debug("DEVELOPMENT OTP code -> phone: {}, code: {}", phoneNumber.masked(), code);
        }
    }

    private static final class DevelopmentInvitationDelivery implements InvitationDeliveryPort {

        private static final Logger log = LoggerFactory.getLogger(DevelopmentInvitationDelivery.class);

        @Override
        public void send(Invitation invitation, String rawToken) {
            log.info("DEVELOPMENT invitation delivery -> phone: {}, role: {}, expiresAt: {}",
                    invitation.phoneNumber().masked(), invitation.role(), invitation.expiresAt());
            log.debug("DEVELOPMENT invitation token -> phone: {}, token: {}",
                    invitation.phoneNumber().masked(), rawToken);
        }
    }
}
