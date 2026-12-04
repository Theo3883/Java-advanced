package org.vros.delivery.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles({"dev", "test"})
class DeliveryRequestControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void createsListsAndCancelsDeliveryRequest() {
        ResponseEntity<DeliveryRequestResponse> created = restTemplate.postForEntity(
                "/api/v1/delivery-requests",
                Map.of("customerId", 1, "quantity", 3, "latitude", 44.4, "longitude", 26.1),
                DeliveryRequestResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().status().name()).isEqualTo("NEW");

        ResponseEntity<DeliveryRequestResponse[]> list = restTemplate.getForEntity(
                "/api/v1/delivery-requests", DeliveryRequestResponse[].class);
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(list.getBody()).hasSize(1);

        ResponseEntity<DeliveryRequestResponse> cancelled = restTemplate.postForEntity(
                "/api/v1/delivery-requests/" + created.getBody().id() + "/cancel", null,
                DeliveryRequestResponse.class);
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cancelled.getBody().status().name()).isEqualTo("CANCELLED");
    }
}
