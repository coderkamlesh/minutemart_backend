package com.minutemart.quickcommerce.identity.internal.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "identity.otp", name = "sender", havingValue = "live")
@EnableConfigurationProperties(SmsGatewayProperties.class)
public class SmsGatewayConfig {
}
