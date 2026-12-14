package com.movie.payment_service.sepay;

import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.entity.Payment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class SepayCheckout {

    private final SepayProperties props;

    public Map<String, String> formFields(Payment payment) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("merchant", props.merchantId());
        f.put("currency", "VND");
        f.put("order_amount", String.valueOf(payment.getAmount()));
        f.put("operation", "PURCHASE");
        f.put("order_description", payment.getOrderInfo());
        if (props.paymentMethod() != null && !props.paymentMethod().isBlank()) {
            f.put("payment_method", props.paymentMethod());
        }
        f.put("order_invoice_number", payment.getTxnRef());
        f.put("customer_id", payment.getUserId());
        f.put("success_url", returnUrl(payment, "success"));
        f.put("error_url", returnUrl(payment, "error"));
        f.put("cancel_url", returnUrl(payment, "cancel"));
        f.put("signature", SepaySigner.sign(props.secretKey(), f));
        return f;
    }

    private String returnUrl(Payment payment, String result) {
        return props.returnUrl() + "?txnRef=" + payment.getTxnRef() + "&result=" + result;
    }
}
