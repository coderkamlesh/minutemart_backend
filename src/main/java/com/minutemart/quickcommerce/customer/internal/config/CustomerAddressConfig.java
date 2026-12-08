package com.minutemart.quickcommerce.customer.internal.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CustomerAddressProperties.class)
public class CustomerAddressConfig {
}
