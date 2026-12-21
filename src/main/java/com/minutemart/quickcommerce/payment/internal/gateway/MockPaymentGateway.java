package com.minutemart.quickcommerce.payment.internal.gateway;

import com.minutemart.quickcommerce.payment.internal.dto.GatewayPayment;
import com.minutemart.quickcommerce.payment.internal.dto.GatewayRefund;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("(dev | test) & !prod & !production")
public class MockPaymentGateway implements PaymentGateway {
    private final ConcurrentMap<UUID, Charge> charges = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, Reversal> refunds = new ConcurrentHashMap<>();
    private final byte[] signingKey = new byte[32];

    MockPaymentGateway() {
        new SecureRandom().nextBytes(signingKey);
    }

    @Override
    public String provider() {
        return "MOCK";
    }

    @Override
    public Charge createPayment(GatewayPayment payment) {
        return charges.computeIfAbsent(payment.attemptId(),
                id -> new Charge("mock-pay-" + id, ChargeStatus.PENDING, null));
    }

    @Override
    public Charge getPaymentStatus(UUID attemptId) {
        var result = charges.get(attemptId);
        if (result == null) {
            throw new PaymentException(PaymentError.PAYMENT_UNRESOLVED);
        }
        return result;
    }

    public Charge resolve(UUID attemptId, ChargeStatus next) {
        return charges.compute(attemptId, (id, current) -> {
            if (current == null) {
                throw new PaymentException(PaymentError.PAYMENT_UNRESOLVED);
            }
            if (current.status() == ChargeStatus.CAPTURED || next == ChargeStatus.PENDING) {
                return current;
            }
            String capture = next == ChargeStatus.CAPTURED ? "mock-capture-" + id : null;
            return new Charge(current.reference(), next, capture);
        });
    }

    @Override
    public Reversal createRefund(GatewayRefund refund) {
        return refunds.computeIfAbsent(refund.refundId(),
                id -> new Reversal("mock-refund-" + id, RefundStatus.PENDING));
    }

    public void resolveRefund(UUID refundId, RefundStatus next) {
        refunds.compute(refundId, (id, current) -> {
            if (current == null) {
                throw new PaymentException(PaymentError.PAYMENT_UNRESOLVED);
            }
            return current.status() == RefundStatus.SUCCEEDED ? current : new Reversal(current.reference(), next);
        });
    }

    @Override
    public Reversal getRefundStatus(UUID refundId) {
        var result = refunds.get(refundId);
        if (result == null) {
            throw new PaymentException(PaymentError.PAYMENT_UNRESOLVED);
        }
        return result;
    }

    public String sign(byte[] rawBody) {
        return HexFormat.of().formatHex(mac(rawBody));
    }

    @Override
    public boolean verifyWebhook(byte[] rawBody, String signature) {
        if (rawBody == null || signature == null || signature.length() != 64) {
            return false;
        }
        try {
            return MessageDigest.isEqual(mac(rawBody), HexFormat.of().parseHex(signature));
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    private byte[] mac(byte[] rawBody) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return mac.doFinal(rawBody);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Mock signature unavailable", failure);
        }
    }
}
