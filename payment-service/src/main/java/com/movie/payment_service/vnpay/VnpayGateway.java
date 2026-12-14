package com.movie.payment_service.vnpay;

import com.movie.payment_service.entity.Payment;

public interface VnpayGateway {

    default String name() {
        return "VNPay";
    }

    QueryResult query(Payment payment);

    RefundResult refund(Payment payment, String actor, String reason);

    record QueryResult(boolean reachable, String responseCode, String transactionStatus, String transactionNo,
                       String bankCode, String payDate, Long amount, String message) {
        public static QueryResult error(String message) {
            return new QueryResult(false, "ERR", null, null, null, null, null, message);
        }

        public boolean paid() {
            return reachable && "00".equals(responseCode) && "00".equals(transactionStatus);
        }

        public boolean notFound() {
            return reachable && "91".equals(responseCode);
        }

        public boolean pending() {
            return reachable && "00".equals(responseCode) && "01".equals(transactionStatus);
        }

        public boolean failed() {
            return reachable && "00".equals(responseCode) && transactionStatus != null
                    && !"00".equals(transactionStatus) && !"01".equals(transactionStatus)
                    && !"05".equals(transactionStatus) && !"06".equals(transactionStatus);
        }
    }

    record RefundResult(boolean success, String responseCode, String message, String transactionNo) {
    }
}
