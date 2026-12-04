package org.vros.deliveryrequest.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.vros.deliveryrequest.domain.DeliveryRequestEntity;
import org.vros.deliveryrequest.domain.DeliveryRequestRepository;
import org.vros.deliveryrequest.domain.DeliveryRequestStatus;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeliveryRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeliveryRequestRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void createsDeliveryRequest() throws Exception {
        mockMvc.perform(post("/api/v1/delivery-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 42, "quantity": 5,
                                 "latitude": 44.4268, "longitude": 26.1025,
                                 "notes": "Fragile"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerId").value(42))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.notes").value("Fragile"));
    }

    @Test
    void listsAndFiltersDeliveryRequests() throws Exception {
        save(7L, DeliveryRequestStatus.NEW);
        save(8L, DeliveryRequestStatus.CANCELLED);

        mockMvc.perform(get("/api/v1/delivery-requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/v1/delivery-requests").param("status", "NEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].customerId").value(7));
    }

    @Test
    void getsSingleDeliveryRequest() throws Exception {
        DeliveryRequestEntity saved = save(9L, DeliveryRequestStatus.NEW);

        mockMvc.perform(get("/api/v1/delivery-requests/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.customerId").value(9));
    }

    @Test
    void missingDeliveryRequestReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/delivery-requests/{id}", 999_999))
                .andExpect(status().isNotFound());
    }

    @Test
    void cancelsDeliveryRequest() throws Exception {
        DeliveryRequestEntity saved = save(10L, DeliveryRequestStatus.NEW);

        mockMvc.perform(post("/api/v1/delivery-requests/{id}/cancel", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(get("/api/v1/delivery-requests/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void cancellingTwiceReturns409() throws Exception {
        DeliveryRequestEntity saved = save(11L, DeliveryRequestStatus.NEW);

        mockMvc.perform(post("/api/v1/delivery-requests/{id}/cancel", saved.getId()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/delivery-requests/{id}/cancel", saved.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsInvalidDeliveryRequest() throws Exception {
        mockMvc.perform(post("/api/v1/delivery-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": null, "quantity": 0,
                                 "latitude": 200, "longitude": 26.1025}
                                """))
                .andExpect(status().isBadRequest());
    }

    private DeliveryRequestEntity save(Long customerId, DeliveryRequestStatus status) {
        return repository.save(DeliveryRequestEntity.builder()
                .customerId(customerId)
                .quantity(3)
                .latitude(44.4268)
                .longitude(26.1025)
                .notes("seed")
                .status(status)
                .build());
    }
}
