package com.proyecto_final.ms_credit.application.service;

import com.proyecto_final.ms_credit.application.port.out.CreditRepositoryPort;
import com.proyecto_final.ms_credit.domain.exception.CreditNotFoundException;
import com.proyecto_final.ms_credit.domain.model.Credit;
import com.proyecto_final.ms_credit.support.CreditMother;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.observers.TestObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FindCreditByIdService")
class FindCreditByIdServiceTest {

    @Mock
    private CreditRepositoryPort creditRepositoryPort;

    private FindCreditByIdService findCreditByIdService;

    @BeforeEach
    void setUp() {
        findCreditByIdService = new FindCreditByIdService(creditRepositoryPort);
    }

    @Nested
    @DisplayName("findById")
    class FindById {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findById - credito activo existente - retorna el credito")
            void findById_existingActiveCredit_returnsCredit() {
                // Arrange
                Credit credit = CreditMother.activeLoan();
                when(creditRepositoryPort.findActiveById(CreditMother.VALID_CREDIT_ID))
                        .thenReturn(Maybe.just(credit));

                // Act
                TestObserver<Credit> testObserver =
                        findCreditByIdService.findById(CreditMother.VALID_CREDIT_ID).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertValue(credit);
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("findById - credito inexistente o inactivo - lanza CreditNotFoundException")
            void findById_creditNotFoundOrInactive_throwsCreditNotFoundException() {
                // Arrange
                when(creditRepositoryPort.findActiveById("missing-id")).thenReturn(Maybe.empty());

                // Act
                TestObserver<Credit> testObserver = findCreditByIdService.findById("missing-id").test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof CreditNotFoundException
                                && ((CreditNotFoundException) error).getCreditId().equals("missing-id")
                );
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("findById - el repositorio falla con error no declarado - propaga el error")
            void findById_repositoryFailsWithUnexpectedError_propagatesError() {
                // Arrange
                RuntimeException databaseError = new RuntimeException("Mongo connection lost");
                when(creditRepositoryPort.findActiveById(CreditMother.VALID_CREDIT_ID))
                        .thenReturn(Maybe.error(databaseError));

                // Act
                TestObserver<Credit> testObserver =
                        findCreditByIdService.findById(CreditMother.VALID_CREDIT_ID).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
