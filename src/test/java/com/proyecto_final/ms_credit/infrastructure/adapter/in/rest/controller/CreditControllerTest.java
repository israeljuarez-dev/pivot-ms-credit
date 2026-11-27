package com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.controller;

import com.proyecto_final.ms_credit.application.port.in.use_cases.*;
import com.proyecto_final.ms_credit.domain.exception.*;
import com.proyecto_final.ms_credit.domain.model.Credit;
import com.proyecto_final.ms_credit.domain.model.CreditTypeEnum;
import com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.dto.request.CreateCreditRequestDto;
import com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.dto.request.UpdateCreditRequestDto;
import com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.dto.response.CreditResponseDto;
import com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.exception.GlobalExceptionHandler;
import com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.mappper.CreditRestMapper;
import com.proyecto_final.ms_credit.support.CreditMother;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias reactivas del controller con WebTestClient.bindToController,
 * incluyendo el GlobalExceptionHandler real para verificar el codigo de estado exacto.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CreditController")
class CreditControllerTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private CreateCreditUseCase createCreditUseCase;

    @Mock
    private FindAllCreditsUseCase findAllCreditsUseCase;

    @Mock
    private FindCreditByIdUseCase findCreditByIdUseCase;

    @Mock
    private UpdateCreditUseCase updateCreditUseCase;

    @Mock
    private DeleteCreditUseCase deleteCreditUseCase;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        // CreditRestMapper es un colaborador simple y puro: se usa una instancia real, no un mock.
        CreditRestMapper creditRestMapper = new CreditRestMapper();
        CreditController creditController = new CreditController(
                createCreditUseCase,
                findAllCreditsUseCase,
                findCreditByIdUseCase,
                updateCreditUseCase,
                deleteCreditUseCase,
                creditRestMapper);
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);

        webTestClient = WebTestClient.bindToController(creditController)
                .controllerAdvice(new GlobalExceptionHandler(fixedClock))
                .build();
    }

    @Nested
    @DisplayName("POST /credits")
    class Create {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("create - solicitud valida - retorna 201 con el credito creado")
            void create_validRequest_returns201WithCreatedCredit() {
                // Arrange
                CreateCreditRequestDto request = CreateCreditRequestDto.builder()
                        .customerId(CreditMother.VALID_CUSTOMER_ID)
                        .type(CreditTypeEnum.LOAN)
                        .approvedAmount(new BigDecimal("5000.00"))
                        .creditLimit(null)
                        .build();
                Credit created = CreditMother.activeLoan();
                when(createCreditUseCase.create(any())).thenReturn(Single.just(created));

                // Act + Assert
                webTestClient.post().uri("/credits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isCreated()
                        .expectBody(CreditResponseDto.class)
                        .value(response -> assertEquals(created.getId(), response.id()));
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("create - montos no corresponden al tipo - retorna 422")
            void create_amountsDoNotMatchType_returns422() {
                // Arrange
                CreateCreditRequestDto request = CreateCreditRequestDto.builder()
                        .customerId(CreditMother.VALID_CUSTOMER_ID)
                        .type(CreditTypeEnum.LOAN)
                        .approvedAmount(new BigDecimal("5000.00"))
                        .creditLimit(new BigDecimal("1000.00"))
                        .build();
                when(createCreditUseCase.create(any()))
                        .thenReturn(Single.error(new InvalidCreditConditionsException(CreditTypeEnum.LOAN)));

                // Act + Assert
                webTestClient.post().uri("/credits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isEqualTo(422);
            }

            @Test
            @DisplayName("create - cliente inexistente en ms-customer - retorna 422")
            void create_customerNotFound_returns422() {
                // Arrange
                CreateCreditRequestDto request = CreateCreditRequestDto.builder()
                        .customerId("missing-customer")
                        .type(CreditTypeEnum.LOAN)
                        .approvedAmount(new BigDecimal("5000.00"))
                        .creditLimit(null)
                        .build();
                when(createCreditUseCase.create(any()))
                        .thenReturn(Single.error(new CustomerNotFoundException("missing-customer")));

                // Act + Assert
                webTestClient.post().uri("/credits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isEqualTo(422);
            }

            @Test
            @DisplayName("create - maximo de creditos del tipo alcanzado - retorna 409")
            void create_maxCreditsExceeded_returns409() {
                // Arrange
                CreateCreditRequestDto request = CreateCreditRequestDto.builder()
                        .customerId(CreditMother.VALID_CUSTOMER_ID)
                        .type(CreditTypeEnum.LOAN)
                        .approvedAmount(new BigDecimal("5000.00"))
                        .creditLimit(null)
                        .build();
                when(createCreditUseCase.create(any())).thenReturn(Single.error(
                        new MaxCreditsExceededException(CreditMother.VALID_CUSTOMER_ID, CreditTypeEnum.LOAN)));

                // Act + Assert
                webTestClient.post().uri("/credits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isEqualTo(409);
            }

            @Test
            @DisplayName("create - ms-customer no disponible - retorna 503")
            void create_customerServiceUnavailable_returns503() {
                // Arrange
                CreateCreditRequestDto request = CreateCreditRequestDto.builder()
                        .customerId(CreditMother.VALID_CUSTOMER_ID)
                        .type(CreditTypeEnum.LOAN)
                        .approvedAmount(new BigDecimal("5000.00"))
                        .creditLimit(null)
                        .build();
                when(createCreditUseCase.create(any()))
                        .thenReturn(Single.error(new CustomerServiceUnavailableException("timeout")));

                // Act + Assert
                webTestClient.post().uri("/credits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isEqualTo(503);
            }
        }
    }

    @Nested
    @DisplayName("GET /credits")
    class FindAll {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findAll - existen creditos - retorna 200 con la lista")
            void findAll_creditsExist_returns200WithList() {
                // Arrange
                when(findAllCreditsUseCase.findAll()).thenReturn(Flowable.just(
                        CreditMother.activeLoan(), CreditMother.activeCreditCard()));

                // Act + Assert
                webTestClient.get().uri("/credits")
                        .exchange()
                        .expectStatus().isOk()
                        .expectBodyList(CreditResponseDto.class)
                        .hasSize(2);
            }
        }

        @Nested
        @Tag("rare-case")
        @DisplayName("Casos poco frecuentes")
        class RareCases {

            @Test
            @DisplayName("findAll - no existen creditos - retorna 200 con lista vacia")
            void findAll_noCredits_returns200WithEmptyList() {
                // Arrange
                when(findAllCreditsUseCase.findAll()).thenReturn(Flowable.empty());

                // Act + Assert
                webTestClient.get().uri("/credits")
                        .exchange()
                        .expectStatus().isOk()
                        .expectBodyList(CreditResponseDto.class)
                        .hasSize(0);
            }
        }
    }

    @Nested
    @DisplayName("GET /credits/{creditId}")
    class FindById {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findById - credito existente - retorna 200 con el credito")
            void findById_existingCredit_returns200WithCredit() {
                // Arrange
                Credit credit = CreditMother.activeLoan();
                when(findCreditByIdUseCase.findById(credit.getId())).thenReturn(Single.just(credit));

                // Act + Assert
                webTestClient.get().uri("/credits/{creditId}", credit.getId())
                        .exchange()
                        .expectStatus().isOk()
                        .expectBody(CreditResponseDto.class)
                        .value(response -> assertEquals(credit.getId(), response.id()));
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("findById - credito inexistente - retorna 404")
            void findById_missingCredit_returns404() {
                // Arrange
                when(findCreditByIdUseCase.findById("missing-id"))
                        .thenReturn(Single.error(new CreditNotFoundException("missing-id")));

                // Act + Assert
                webTestClient.get().uri("/credits/{creditId}", "missing-id")
                        .exchange()
                        .expectStatus().isNotFound();
            }
        }
    }

    @Nested
    @DisplayName("PUT /credits/{creditId}")
    class Update {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("update - solicitud valida - retorna 200 con el credito actualizado")
            void update_validRequest_returns200WithUpdatedCredit() {
                // Arrange
                Credit updated = CreditMother.activeLoan().toBuilder()
                        .approvedAmount(new BigDecimal("8000.00"))
                        .build();
                UpdateCreditRequestDto request = UpdateCreditRequestDto.builder()
                        .approvedAmount(new BigDecimal("8000.00"))
                        .creditLimit(null)
                        .build();
                when(updateCreditUseCase.update(any())).thenReturn(Single.just(updated));

                // Act + Assert
                webTestClient.put().uri("/credits/{creditId}", updated.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isOk()
                        .expectBody(CreditResponseDto.class)
                        .value(response -> {
                            assert response != null;
                            assertEquals(new BigDecimal("8000.00"), response.approvedAmount());
                        });
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("update - credito inexistente - retorna 404")
            void update_missingCredit_returns404() {
                // Arrange
                UpdateCreditRequestDto request = UpdateCreditRequestDto.builder()
                        .approvedAmount(new BigDecimal("8000.00"))
                        .creditLimit(null)
                        .build();
                when(updateCreditUseCase.update(any()))
                        .thenReturn(Single.error(new CreditNotFoundException("missing-id")));

                // Act + Assert
                webTestClient.put().uri("/credits/{creditId}", "missing-id")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isNotFound();
            }
        }
    }

    @Nested
    @DisplayName("DELETE /credits/{creditId}")
    class Delete {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("delete - credito existente - retorna 204 sin contenido")
            void delete_existingCredit_returns204NoContent() {
                // Arrange
                when(deleteCreditUseCase.delete(CreditMother.VALID_CREDIT_ID)).thenReturn(Completable.complete());

                // Act + Assert
                webTestClient.delete().uri("/credits/{creditId}", CreditMother.VALID_CREDIT_ID)
                        .exchange()
                        .expectStatus().isNoContent()
                        .expectBody().isEmpty();
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("delete - credito inexistente - retorna 404")
            void delete_missingCredit_returns404() {
                // Arrange
                when(deleteCreditUseCase.delete("missing-id"))
                        .thenReturn(Completable.error(new CreditNotFoundException("missing-id")));

                // Act + Assert
                webTestClient.delete().uri("/credits/{creditId}", "missing-id")
                        .exchange()
                        .expectStatus().isNotFound();
            }
        }
    }
}
