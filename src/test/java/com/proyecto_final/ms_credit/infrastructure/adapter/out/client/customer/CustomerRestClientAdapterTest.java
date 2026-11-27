package com.proyecto_final.ms_credit.infrastructure.adapter.out.client.customer;

import com.proyecto_final.ms_credit.application.port.out.dto.CustomerInfoDto;
import com.proyecto_final.ms_credit.domain.exception.CustomerNotFoundException;
import com.proyecto_final.ms_credit.domain.exception.CustomerServiceUnavailableException;
import com.proyecto_final.ms_credit.domain.model.CustomerTypeEnum;
import io.reactivex.rxjava3.observers.TestObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * CustomerRestClientAdapter usa WebClient directamente (sin colaborador intermedio),
 * por lo que la frontera a simular es el ExchangeFunction: así se controla la respuesta
 * HTTP sin levantar un servidor real ni depender de la red.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CustomerRestClientAdapter")
class CustomerRestClientAdapterTest {

    private static final String CUSTOMER_ID = "cust-001";

    @Mock
    private ExchangeFunction exchangeFunction;

    private CustomerRestClientAdapter customerRestClientAdapter;

    @BeforeEach
    void setUp() {
        WebClient webClient = WebClient.builder()
                .baseUrl("http://ms-customer")
                .exchangeFunction(exchangeFunction)
                .build();
        customerRestClientAdapter = new CustomerRestClientAdapter(webClient);
    }

    @Nested
    @DisplayName("findCustomerById")
    class FindCustomerById {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findCustomerById - ms-customer responde 200 - retorna el cliente mapeado")
            void findCustomerById_msCustomerRespondsOk_returnsMappedCustomer() {
                // Arrange
                ClientResponse response = ClientResponse.create(HttpStatus.OK)
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"id\":\"cust-001\",\"type\":\"PERSONAL\",\"legalName\":\"John Doe\"}")
                        .build();
                when(exchangeFunction.exchange(any())).thenReturn(Mono.just(response));

                // Act
                TestObserver<CustomerInfoDto> testObserver =
                        customerRestClientAdapter.findCustomerById(CUSTOMER_ID).test();

                // Assert
                testObserver.assertComplete();
                CustomerInfoDto customer = testObserver.values().get(0);
                assertAll(
                        () -> assertEquals(CUSTOMER_ID, customer.id()),
                        () -> assertEquals(CustomerTypeEnum.PERSONAL, customer.type())
                );
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("findCustomerById - ms-customer responde 404 - lanza CustomerNotFoundException")
            void findCustomerById_msCustomerRespondsNotFound_throwsCustomerNotFoundException() {
                // Arrange
                ClientResponse response = ClientResponse.create(HttpStatus.NOT_FOUND).build();
                when(exchangeFunction.exchange(any())).thenReturn(Mono.just(response));

                // Act
                TestObserver<CustomerInfoDto> testObserver =
                        customerRestClientAdapter.findCustomerById(CUSTOMER_ID).test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof CustomerNotFoundException
                                && ((CustomerNotFoundException) error).getCustomerId().equals(CUSTOMER_ID)
                );
            }

            @Test
            @DisplayName("findCustomerById - ms-customer responde error de servidor - "
                    + "lanza CustomerServiceUnavailableException")
            void findCustomerById_msCustomerRespondsServerError_throwsCustomerServiceUnavailableException() {
                // Arrange
                ClientResponse response = ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR).build();
                when(exchangeFunction.exchange(any())).thenReturn(Mono.just(response));

                // Act
                TestObserver<CustomerInfoDto> testObserver =
                        customerRestClientAdapter.findCustomerById(CUSTOMER_ID).test();

                // Assert
                testObserver.assertError(CustomerServiceUnavailableException.class);
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("findCustomerById - ms-customer no es alcanzable - "
                    + "lanza CustomerServiceUnavailableException")
            void findCustomerById_msCustomerNotReachable_throwsCustomerServiceUnavailableException() {
                // Arrange
                WebClientRequestException connectionError = new WebClientRequestException(
                        new IOException("Connection refused"),
                        HttpMethod.GET,
                        URI.create("http://ms-customer/customers/" + CUSTOMER_ID),
                        new org.springframework.http.HttpHeaders());
                when(exchangeFunction.exchange(any())).thenReturn(Mono.error(connectionError));

                // Act
                TestObserver<CustomerInfoDto> testObserver =
                        customerRestClientAdapter.findCustomerById(CUSTOMER_ID).test();

                // Assert
                testObserver.assertError(CustomerServiceUnavailableException.class);
            }
        }
    }
}
