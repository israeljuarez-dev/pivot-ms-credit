package com.proyecto_final.ms_credit.application.service;

import com.proyecto_final.ms_credit.application.port.out.CreditRepositoryPort;
import com.proyecto_final.ms_credit.domain.model.Credit;
import com.proyecto_final.ms_credit.support.CreditMother;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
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
@DisplayName("FindAllCreditsService")
class FindAllCreditsServiceTest {

    @Mock
    private CreditRepositoryPort creditRepositoryPort;

    private FindAllCreditsService findAllCreditsService;

    @BeforeEach
    void setUp() {
        findAllCreditsService = new FindAllCreditsService(creditRepositoryPort);
    }

    @Nested
    @DisplayName("findAll")
    class FindAll {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findAll - existen creditos activos - retorna todos los creditos")
            void findAll_activeCreditsExist_returnsAllCredits() {
                // Arrange
                Credit first = CreditMother.activeLoan();
                Credit second = CreditMother.activeCreditCard();
                when(creditRepositoryPort.findAllActive()).thenReturn(Flowable.just(first, second));

                // Act
                TestSubscriber<Credit> testSubscriber = findAllCreditsService.findAll().test();

                // Assert
                testSubscriber.assertComplete();
                testSubscriber.assertValues(first, second);
            }
        }

        @Nested
        @Tag("rare-case")
        @DisplayName("Casos poco frecuentes")
        class RareCases {

            @Test
            @DisplayName("findAll - no existen creditos activos - retorna un flujo vacio")
            void findAll_noActiveCredits_returnsEmptyFlow() {
                // Arrange
                when(creditRepositoryPort.findAllActive()).thenReturn(Flowable.empty());

                // Act
                TestSubscriber<Credit> testSubscriber = findAllCreditsService.findAll().test();

                // Assert
                testSubscriber.assertComplete();
                testSubscriber.assertNoValues();
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("findAll - el repositorio falla con error no declarado - propaga el error")
            void findAll_repositoryFailsWithUnexpectedError_propagatesError() {
                // Arrange
                RuntimeException databaseError = new RuntimeException("Mongo connection lost");
                when(creditRepositoryPort.findAllActive()).thenReturn(Flowable.error(databaseError));

                // Act
                TestSubscriber<Credit> testSubscriber = findAllCreditsService.findAll().test();

                // Assert
                testSubscriber.assertError(databaseError);
            }
        }
    }
}
