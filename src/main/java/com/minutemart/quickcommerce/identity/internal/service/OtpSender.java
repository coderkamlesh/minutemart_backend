package com.minutemart.quickcommerce.identity.internal.service;

public interface OtpSender {

    void send(String mobileNumber, String code);
}
