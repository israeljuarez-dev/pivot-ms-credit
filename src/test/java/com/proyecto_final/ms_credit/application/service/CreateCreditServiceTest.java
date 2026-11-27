package com.proyecto_final.ms_credit.application.service;

import com.proyecto_final.ms_credit.application.port.in.dto.CreateCreditDto;
import com.proyecto_final.ms_credit.application.port.out.CreditRepositoryPort;
import com.proyecto_final.ms_credit.application.port.out.client.customer.CustomerClientPort;
import com.proyecto_final.ms_credit.application.port.out.dto.CustomerInfoDto;
import com.proyecto_final.ms_credit.application.validator.CreditRulesValidator;
import com.proyecto_final.ms_credit.domain.exception.CustomerNotFoundException;
import com.proyecto_final.ms_credit.domain.exception.CustomerServiceUnavailableException;
import com.proyecto_final.ms_credit.domain.exception.InvalidCreditConditionsException;
import com.proyecto_final.ms_credit.domain.exception.MaxCreditsExceededException;
import com.proyecto_final.ms_credit.domain.model.Credit;
import com.proyecto_final.ms_credit.domain.model.CreditTypeEnum;
import com.proyecto_final.ms_credit.domain.model.CustomerTypeEnum;
import com.proyecto_final.ms_credit.support.CreditMother;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.observers.TestObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias reactivas de CreateCreditService.
 * CreditRulesValidator es un colaborador simple y puro (sin dependencias ni I/O):
 * se usa una instancia real para ejercer sus ramas, no un mock.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CreateCreditService")
class CreateCreditServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private CreditRepositoryPort creditRepositoryPort;

    @Mock
    private CustomerClientPort customerClientPort;

    private CreateCreditService createCreditService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        createCreditService = new CreateCreditService(
                creditRepositoryPort, customerClientPort, new CreditRulesValidator(), clock);
    }

    @Nested
    @DisplayName("create")
    class Create {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("create - cliente personal sin prestamos activos - crea el prestamo")
            void create_personalCustomerWithNoActiveLoans_createsLoan() {
                // Arrange
                CreateCreditDto dto = CreditMother.createLoanDto();
                CustomerInfoDto customer = CreditMother.personalCustomerInfo();
                when(customerClientPort.findCustomerById(dto.customerId())).thenReturn(Single.just(customer));
                when(creditRepositoryPort.countActiveByCustomerIdAndType(dto.customerId(), dto.type()))
                        .thenReturn(Single.just(0L));
                when(creditRepositoryPort.save(any(Credit.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertNoErrors();
                Credit saved = testObserver.values().get(0);
                assertNotNull(saved);
                assertAll(
                        () -> assertEquals(dto.customerId(), saved.getCustomerId()),
                        () -> assertEquals(CustomerTypeEnum.PERSONAL, saved.getCustomerType()),
                        () -> assertEquals(CreditTypeEnum.LOAN, saved.getType()),
                        () -> assertEquals(dto.approvedAmount(), saved.getApprovedAmount()),
                        () -> assertTrue(saved.isActive()),
                        () -> assertEquals(FIXED_INSTANT, saved.getCreatedAt())
                );
            }
        }

        @Nested
        @Tag("rare-case")
        @DisplayName("Casos poco frecuentes")
        class RareCases {

            @Test
            @DisplayName("create - tarjeta de credito sin limite por tipo de cliente - "
                    + "crea la tarjeta sin importar cuantas tenga ya")
            void create_creditCardType_hasNoLimitRegardlessOfExistingCount() {
                // Arrange
                CreateCreditDto dto = CreditMother.createCreditCardDto();
                CustomerInfoDto customer = CreditMother.businessCustomerInfo();
                when(customerClientPort.findCustomerById(dto.customerId())).thenReturn(Single.just(customer));
                when(creditRepositoryPort.countActiveByCustomerIdAndType(dto.customerId(), dto.type()))
                        .thenReturn(Single.just(100L));
                when(creditRepositoryPort.save(any(Credit.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertValueCount(1);
            }

            @Test
            @DisplayName("create - prestamo para cliente empresarial sin tope definido - "
                    + "crea el prestamo sin importar cuantos tenga ya")
            void create_loanForBusinessCustomerWithoutLimitEntry_createsLoanRegardlessOfExistingCount() {
                // Arrange
                CreateCreditDto dto = CreateCreditDto.builder()
                        .customerId("cust-002")
                        .type(CreditTypeEnum.LOAN)
                        .approvedAmount(new BigDecimal("3000.00"))
                        .creditLimit(null)
                        .build();
                CustomerInfoDto customer = CreditMother.businessCustomerInfo();
                when(customerClientPort.findCustomerById(dto.customerId())).thenReturn(Single.just(customer));
                when(creditRepositoryPort.countActiveByCustomerIdAndType(dto.customerId(), dto.type()))
                        .thenReturn(Single.just(5L));
                when(creditRepositoryPort.save(any(Credit.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertValueCount(1);
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("create - montos no corresponden al tipo de credito - "
                    + "lanza InvalidCreditConditionsException sin consultar ms-customer")
            void create_amountsDoNotMatchCreditType_throwsInvalidCreditConditionsExceptionWithoutQueryingCustomer() {
                // Arrange
                CreateCreditDto dto = CreateCreditDto.builder()
                        .customerId(CreditMother.VALID_CUSTOMER_ID)
                        .type(CreditTypeEnum.LOAN)
                        .approvedAmount(null)
                        .creditLimit(new BigDecimal("1000.00"))
                        .build();

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof InvalidCreditConditionsException
                                && ((InvalidCreditConditionsException) error).getCreditType() == CreditTypeEnum.LOAN
                );

                verify(customerClientPort, never()).findCustomerById(anyString());
                verify(creditRepositoryPort, never()).save(any());
            }

            @Test
            @DisplayName("create - el cliente no existe en ms-customer - propaga CustomerNotFoundException sin guardar")
            void create_customerNotFoundInMsCustomer_propagatesCustomerNotFoundExceptionWithoutSaving() {
                // Arrange
                CreateCreditDto dto = CreditMother.createLoanDto();
                when(customerClientPort.findCustomerById(dto.customerId()))
                        .thenReturn(Single.error(new CustomerNotFoundException(dto.customerId())));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertError(CustomerNotFoundException.class);
                verify(creditRepositoryPort, never()).countActiveByCustomerIdAndType(any(), any());
                verify(creditRepositoryPort, never()).save(any());
            }

            @Test
            @DisplayName("create - ms-customer no disponible - propaga CustomerServiceUnavailableException")
            void create_customerServiceUnavailable_propagatesCustomerServiceUnavailableException() {
                // Arrange
                CreateCreditDto dto = CreditMother.createLoanDto();
                when(customerClientPort.findCustomerById(dto.customerId()))
                        .thenReturn(Single.error(new CustomerServiceUnavailableException("timeout")));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertError(CustomerServiceUnavailableException.class);
                verify(creditRepositoryPort, never()).save(any());
            }

            @Test
            @DisplayName("create - cliente personal ya tiene el maximo de prestamos - "
                    + "lanza MaxCreditsExceededException sin guardar")
            void create_personalCustomerReachedLoanLimit_throwsMaxCreditsExceededExceptionWithoutSaving() {
                // Arrange
                CreateCreditDto dto = CreditMother.createLoanDto();
                CustomerInfoDto customer = CreditMother.personalCustomerInfo();
                when(customerClientPort.findCustomerById(dto.customerId())).thenReturn(Single.just(customer));
                when(creditRepositoryPort.countActiveByCustomerIdAndType(dto.customerId(), dto.type()))
                        .thenReturn(Single.just(1L));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof MaxCreditsExceededException
                                && ((MaxCreditsExceededException) error).getCustomerId().equals(dto.customerId())
                                && ((MaxCreditsExceededException) error).getCreditType() == CreditTypeEnum.LOAN
                );

                verify(creditRepositoryPort, never()).save(any());
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("create - el conteo de creditos activos falla con error no declarado - "
                    + "propaga el error sin guardar")
            void create_countActiveCreditsFailsWithUnexpectedError_propagatesErrorWithoutSaving() {
                // Arrange
                CreateCreditDto dto = CreditMother.createLoanDto();
                CustomerInfoDto customer = CreditMother.personalCustomerInfo();
                RuntimeException databaseError = new RuntimeException("Mongo connection lost");
                when(customerClientPort.findCustomerById(dto.customerId())).thenReturn(Single.just(customer));
                when(creditRepositoryPort.countActiveByCustomerIdAndType(dto.customerId(), dto.type()))
                        .thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertError(databaseError);
                verify(creditRepositoryPort, never()).save(any());
            }

            @Test
            @DisplayName("create - el guardado falla con error no declarado - propaga el error")
            void create_saveFailsWithUnexpectedError_propagatesError() {
                // Arrange
                CreateCreditDto dto = CreditMother.createLoanDto();
                CustomerInfoDto customer = CreditMother.personalCustomerInfo();
                RuntimeException databaseError = new RuntimeException("Mongo write timeout");
                when(customerClientPort.findCustomerById(dto.customerId())).thenReturn(Single.just(customer));
                when(creditRepositoryPort.countActiveByCustomerIdAndType(dto.customerId(), dto.type()))
                        .thenReturn(Single.just(0L));
                when(creditRepositoryPort.save(any(Credit.class))).thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Credit> testObserver = createCreditService.create(dto).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
