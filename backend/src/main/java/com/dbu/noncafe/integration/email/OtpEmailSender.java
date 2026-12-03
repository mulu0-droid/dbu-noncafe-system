package com.dbu.noncafe.integration.email;

import java.time.Duration;

public interface OtpEmailSender {
    /** @throws com.dbu.noncafe.common.EmailDeliveryException if the message could not be handed to the mail server */
    void sendOtp(String toEmail, String code, Duration validFor);
}
