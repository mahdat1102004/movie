package com.movie.payment_service.vnpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.config.VnpayProperties;
import com.movie.payment_service.sepay.SepayApiGateway;
import com.movie.payment_service.sepay.SepayTransferGateway;
import com.movie.payment_service.repository.MockVnpayTransactionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Clock;

@Slf4j
@Configuration
public class VnpayGatewayConfig {

    @Bean
    public VnpayGateway vnpayGateway(VnpayProperties props, SepayProperties sepay, RestClient vnpayRestClient, Clock clock,
                                     MockVnpayTransactionRepository mockRepository, ObjectMapper mapper) {
        if (sepay.transferConfigured()) {
            log.info("Thanh toán bằng chuyển khoản qua SePay, tài khoản {} {}", sepay.bankName(), sepay.bankAccount());
            return new SepayTransferGateway(sepay, vnpayRestClient, mapper);
        }
        if (sepay.configured()) {
            log.info("Thanh toán qua SePay ({}) với merchant {}", sepay.modeName(), sepay.merchantId());
            return new SepayApiGateway(sepay, vnpayRestClient, mapper);
        }
        if (props.mock()) {
            log.warn("VNPay đang chạy chế độ GIẢ LẬP (chưa có VNPAY_TMN_CODE/VNPAY_HASH_SECRET)");
            return new MockVnpayGateway(props, mockRepository);
        }
        log.info("VNPay chạy chế độ SANDBOX với mã TMN {}", props.tmnCode());
        return new VnpayApiGateway(props, vnpayRestClient, clock);
    }
}
