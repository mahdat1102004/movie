package com.movie.payment_service.vnpay;

import com.movie.payment_service.config.VnpayProperties;
import com.movie.payment_service.entity.MockVnpayTransaction;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.repository.MockVnpayTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class MockVnpayGateway implements VnpayGateway {

    private final VnpayProperties props;
    private final MockVnpayTransactionRepository repository;

    @Override
    @Transactional(readOnly = true)
    public QueryResult query(Payment payment) {
        return repository.findById(payment.getTxnRef())
                .map(t -> new QueryResult(true, "00", t.isRefunded() ? "06" : t.getTransactionStatus(),
                        t.getTransactionNo(), t.getBankCode(), t.getPayDate(), t.getAmount(), "Giả lập VNPay"))
                .orElseGet(() -> new QueryResult(true, "91", null, null, null, null, null, "Không tìm thấy giao dịch"));
    }

    @Override
    @Transactional
    public RefundResult refund(Payment payment, String actor, String reason) {
        if (props.mockRefundFail()) {
            return new RefundResult(false, "99", "Giả lập: VNPay từ chối hoàn tiền", null);
        }
        MockVnpayTransaction t = repository.findById(payment.getTxnRef()).orElse(null);
        if (t == null || !"00".equals(t.getTransactionStatus())) {
            return new RefundResult(false, "95", "Giao dịch gốc không thành công, không hoàn tiền được", null);
        }
        t.setRefunded(true);
        repository.save(t);
        return new RefundResult(true, "00", "Giả lập: hoàn tiền thành công", "R" + t.getTransactionNo());
    }
}
