package com.proyecto_final.ms_credit.application.service;

import com.proyecto_final.ms_credit.application.port.in.dto.UpdateCreditDto;
import com.proyecto_final.ms_credit.application.port.in.use_cases.FindCreditByIdUseCase;
import com.proyecto_final.ms_credit.application.port.out.CreditRepositoryPort;
import com.proyecto_final.ms_credit.application.validator.CreditRulesValidator;
import com.proyecto_final.ms_credit.domain.exception.CreditNotFoundException;
import com.proyecto_final.ms_credit.domain.exception.InvalidCreditConditionsException;
import com.proyecto_final.ms_credit.domain.model.Credit;
import com.proyecto_final.ms_credit.domain.model.CreditTypeEnum;

import com.proyecto_final.ms_credit.support.CreditMother;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.observers.TestObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * CreditRulesValidator es un colaborador simple y puro: se usa una instancia real para
 * ejercer sus ramas desde el servicio, en vez de un mock.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateCreditService")
class UpdateCreditServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private FindCreditByIdUseCase findCreditByIdUseCase;

    @Mock
    private CreditRepositoryPort creditRepositoryPort;

    @Captor
    private ArgumentCaptor<Credit> creditCaptor;

    private UpdateCreditService updateCreditService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        updateCreditService = new UpdateCreditService(
                findCreditByIdUseCase, creditRepositoryPort, new CreditRulesValidator(), clock);
    }

    @Nested
    @DisplayName("update")
    class Update {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("update - prestamo activo existente con monto coherente - "
                    + "actualiza el monto y conserva la identidad")
            void update_existingLoanWithMatchingAmount_updatesAmountAndKeepsIdentity() {
                // Arrange
                Credit existing = CreditMother.activeLoan();
                UpdateCreditDto dto = CreditMother.updateLoanDto(existing.getId());
                when(findCreditByIdUseCase.findById(existing.getId())).thenReturn(Single.just(existing));
                when(creditRepositoryPort.save(any(Credit.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Credit> testObserver = updateCreditService.update(dto).test();

                // Assert
                testObserver.assertComplete();
                verify(creditRepositoryPort).save(creditCaptor.capture());
                Credit saved = creditCaptor.getValue();
                assertAll(
                        () -> assertEquals(existing.getId(), saved.getId()),
                        () -> assertEquals(existing.getType(), saved.getType()),
                        () -> assertEquals(existing.getCustomerId(), saved.getCustomerId()),
                        () -> assertEquals(dto.approvedAmount(), saved.getApprovedAmount()),
                        () -> assertEquals(FIXED_INSTANT, saved.getUpdatedAt())
                );
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("update - credito inexistente o inactivo - propaga CreditNotFoundException sin guardar")
            void update_creditNotFoundOrInactive_propagatesCreditNotFoundExceptionWithoutSaving() {
                // Arrange
                UpdateCreditDto dto = CreditMother.updateLoanDto("missing-id");
                when(findCreditByIdUseCase.findById("missing-id"))
                        .thenReturn(Single.error(new CreditNotFoundException("missing-id")));

                // Act
                TestObserver<Credit> testObserver = updateCreditService.update(dto).test();

                // Assert
                testObserver.assertError(CreditNotFoundException.class);
                verify(creditRepositoryPort, never()).save(any());
            }

            @Test
            @DisplayName("update - monto nuevo no corresponde al tipo de credito - "
                    + "lanza InvalidCreditConditionsException sin guardar")
            void update_newAmountDoesNotMatchCreditType_throwsInvalidCreditConditionsExceptionWithoutSaving() {
                // Arrange
                Credit existing = CreditMother.activeLoan();
                UpdateCreditDto dto = UpdateCreditDto.builder()
                        .creditId(existing.getId())
                        .approvedAmount(null)
                        .creditLimit(new BigDecimal("1000.00"))
                        .build();
                when(findCreditByIdUseCase.findById(existing.getId())).thenReturn(Single.just(existing));

                // Act
                TestObserver<Credit> testObserver = updateCreditService.update(dto).test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof InvalidCreditConditionsException
                                && ((InvalidCreditConditionsException) error).getCreditType() == CreditTypeEnum.LOAN
                );

                verify(creditRepositoryPort, never()).save(any());
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("update - el guardado falla con error no declarado - propaga el error")
            void update_saveFailsWithUnexpectedError_propagatesError() {
                // Arrange
                Credit existing = CreditMother.activeLoan();
                UpdateCreditDto dto = CreditMother.updateLoanDto(existing.getId());
                RuntimeException databaseError = new RuntimeException("Mongo write timeout");
                when(findCreditByIdUseCase.findById(existing.getId())).thenReturn(Single.just(existing));
                when(creditRepositoryPort.save(any(Credit.class))).thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Credit> testObserver = updateCreditService.update(dto).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
