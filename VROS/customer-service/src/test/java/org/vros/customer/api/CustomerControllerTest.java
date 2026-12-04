package org.vros.customer.api;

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
class CustomerControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void createsAndReadsCustomer() {
        ResponseEntity<CustomerResponse> created = restTemplate.postForEntity(
                "/api/v1/customers",
                Map.of("name", "Test Customer", "email", "test@vros.local", "lat", 44.4, "lng", 26.1),
                CustomerResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().getEmail()).isEqualTo("test@vros.local");

        ResponseEntity<CustomerResponse> fetched = restTemplate.getForEntity(
                "/api/v1/customers/" + created.getBody().getId(), CustomerResponse.class);
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fetched.getBody().getName()).isEqualTo("Test Customer");
    }
}
