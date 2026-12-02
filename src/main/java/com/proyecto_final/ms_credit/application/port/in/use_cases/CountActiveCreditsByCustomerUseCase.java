package com.proyecto_final.ms_credit.application.port.in.use_cases;

import com.proyecto_final.ms_credit.domain.model.CreditTypeEnum;
import io.reactivex.rxjava3.core.Single;

/**
 * Caso de uso: contar los créditos activos de un tipo que tiene un cliente.
 * Lo usa ms-account para validar que el cliente ya tenga tarjeta de crédito.
 */
public interface CountActiveCreditsByCustomerUseCase {

    Single<Long> countActiveByCustomerIdAndType(String customerId, CreditTypeEnum type);
}
