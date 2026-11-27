package com.proyecto_final.ms_credit.application.service;

import com.proyecto_final.ms_credit.application.port.in.use_cases.FindCreditByIdUseCase;
import com.proyecto_final.ms_credit.application.port.out.CreditRepositoryPort;
import com.proyecto_final.ms_credit.domain.exception.CreditNotFoundException;
import com.proyecto_final.ms_credit.domain.model.Credit;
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DeleteCreditService depende de FindCreditByIdUseCase como colaborador (frontera de
 * aplicacion) y se simula; la logica propia de busqueda ya se prueba en FindCreditByIdServiceTest.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DeleteCreditService")
class DeleteCreditServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private FindCreditByIdUseCase findCreditByIdUseCase;

    @Mock
    private CreditRepositoryPort creditRepositoryPort;

    @Captor
    private ArgumentCaptor<Credit> creditCaptor;

    private DeleteCreditService deleteCreditService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        deleteCreditService = new DeleteCreditService(findCreditByIdUseCase, creditRepositoryPort, clock);
    }

    @Nested
    @DisplayName("delete")
    class Delete {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("delete - credito activo existente - lo guarda inactivo y completa")
            void delete_existingActiveCredit_savesItInactiveAndCompletes() {
                // Arrange
                Credit existing = CreditMother.activeLoan();
                when(findCreditByIdUseCase.findById(existing.getId())).thenReturn(Single.just(existing));
                when(creditRepositoryPort.save(any(Credit.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Void> testObserver = deleteCreditService.delete(existing.getId()).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertNoErrors();
                verify(creditRepositoryPort).save(creditCaptor.capture());
                Credit saved = creditCaptor.getValue();
                assertAll(
                        () -> assertEquals(existing.getId(), saved.getId()),
                        () -> assertFalse(saved.isActive()),
                        () -> assertEquals(FIXED_INSTANT, saved.getUpdatedAt())
                );
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("delete - credito inexistente o inactivo - propaga CreditNotFoundException sin guardar")
            void delete_creditNotFoundOrInactive_propagatesCreditNotFoundExceptionWithoutSaving() {
                // Arrange
                CreditNotFoundException notFound = new CreditNotFoundException("missing-id");
                when(findCreditByIdUseCase.findById("missing-id")).thenReturn(Single.error(notFound));

                // Act
                TestObserver<Void> testObserver = deleteCreditService.delete("missing-id").test();

                // Assert
                testObserver.assertError(CreditNotFoundException.class);
                verify(creditRepositoryPort, never()).save(any());
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("delete - el guardado falla con error no declarado - propaga el error")
            void delete_saveFailsWithUnexpectedError_propagatesError() {
                // Arrange
                Credit existing = CreditMother.activeLoan();
                RuntimeException databaseError = new RuntimeException("Mongo write timeout");
                when(findCreditByIdUseCase.findById(existing.getId())).thenReturn(Single.just(existing));
                when(creditRepositoryPort.save(any(Credit.class))).thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Void> testObserver = deleteCreditService.delete(existing.getId()).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
