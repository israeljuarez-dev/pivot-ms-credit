package com.proyecto_final.ms_credit.support;

import com.proyecto_final.ms_credit.application.port.in.dto.CreateCreditDto;
import com.proyecto_final.ms_credit.application.port.in.dto.UpdateCreditDto;
import com.proyecto_final.ms_credit.application.port.out.dto.CustomerInfoDto;
import com.proyecto_final.ms_credit.domain.model.Credit;
import com.proyecto_final.ms_credit.domain.model.CreditTypeEnum;
import com.proyecto_final.ms_credit.domain.model.CustomerTypeEnum;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Object Mother: crea instancias validas y nuevas de Credit y sus DTOs para los tests.
 * Cada metodo devuelve una instancia nueva; nunca se comparte una misma referencia entre tests.
 */

public final class CreditMother {

    public static final String VALID_CREDIT_ID = "credit-001";
    public static final String VALID_CUSTOMER_ID = "cust-001";
    public static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    private CreditMother() {
    }

    public static Credit activeLoan() {
        return Credit.builder()
                .id(VALID_CREDIT_ID)
                .customerId(VALID_CUSTOMER_ID)
                .customerType(CustomerTypeEnum.PERSONAL)
                .type(CreditTypeEnum.LOAN)
                .approvedAmount(new BigDecimal("5000.00"))
                .creditLimit(null)
                .isActive(true)
                .createdAt(FIXED_INSTANT)
                .updatedAt(FIXED_INSTANT)
                .build();
    }

    public static Credit activeCreditCard() {
        return Credit.builder()
                .id("credit-002")
                .customerId("cust-002")
                .customerType(CustomerTypeEnum.BUSINESS)
                .type(CreditTypeEnum.CREDIT_CARD)
                .approvedAmount(null)
                .creditLimit(new BigDecimal("10000.00"))
                .isActive(true)
                .createdAt(FIXED_INSTANT)
                .updatedAt(FIXED_INSTANT)
                .build();
    }

    public static CreateCreditDto createLoanDto() {
        return CreateCreditDto.builder()
                .customerId(VALID_CUSTOMER_ID)
                .type(CreditTypeEnum.LOAN)
                .approvedAmount(new BigDecimal("5000.00"))
                .creditLimit(null)
                .build();
    }

    public static CreateCreditDto createCreditCardDto() {
        return CreateCreditDto.builder()
                .customerId(VALID_CUSTOMER_ID)
                .type(CreditTypeEnum.CREDIT_CARD)
                .approvedAmount(null)
                .creditLimit(new BigDecimal("10000.00"))
                .build();
    }

    public static UpdateCreditDto updateLoanDto(String creditId) {
        return UpdateCreditDto.builder()
                .creditId(creditId)
                .approvedAmount(new BigDecimal("7500.00"))
                .creditLimit(null)
                .build();
    }

    public static CustomerInfoDto personalCustomerInfo() {
        return new CustomerInfoDto(VALID_CUSTOMER_ID, CustomerTypeEnum.PERSONAL);
    }

    public static CustomerInfoDto businessCustomerInfo() {
        return new CustomerInfoDto("cust-002", CustomerTypeEnum.BUSINESS);
    }
}
