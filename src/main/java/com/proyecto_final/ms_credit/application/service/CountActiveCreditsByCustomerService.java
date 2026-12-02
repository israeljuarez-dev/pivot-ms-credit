package com.proyecto_final.ms_credit.application.service;

import com.proyecto_final.ms_credit.application.port.in.use_cases.CountActiveCreditsByCustomerUseCase;
import com.proyecto_final.ms_credit.application.port.out.CreditRepositoryPort;
import com.proyecto_final.ms_credit.domain.model.CreditTypeEnum;
import io.reactivex.rxjava3.core.Single;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CountActiveCreditsByCustomerService implements CountActiveCreditsByCustomerUseCase {

    private final CreditRepositoryPort creditRepositoryPort;

    @Override
    public Single<Long> countActiveByCustomerIdAndType(String customerId, CreditTypeEnum type) {
        return creditRepositoryPort.countActiveByCustomerIdAndType(customerId, type);
    }
}
