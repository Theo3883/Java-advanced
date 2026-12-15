package org.vros.distance.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.vros.distance.service.FaultInjectionService;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DistanceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FaultInjectionService faults;

    @BeforeEach
    void resetFaults() {
        faults.reset();
    }

    @Test
    void estimatesDistanceWithGet() throws Exception {
        mockMvc.perform(get("/api/v1/distance")
                        .param("fromLat", "44.4268")
                        .param("fromLng", "26.1025")
                        .param("toLat", "46.7712")
                        .param("toLng", "23.6236"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("HAVERSINE"))
                .andExpect(jsonPath("$.unit").value("km"))
                .andExpect(jsonPath("$.distanceKm").value(org.hamcrest.Matchers.greaterThan(300.0)));
    }

    @Test
    void estimatesDistanceWithPost() throws Exception {
        mockMvc.perform(post("/api/v1/distance/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromLat": 44.4268, "fromLng": 26.1025,
                                 "toLat": 46.7712, "toLng": 23.6236}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceKm").isNumber());
    }

    @Test
    void rejectsOutOfRangeCoordinates() throws Exception {
        mockMvc.perform(post("/api/v1/distance/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromLat": 100, "fromLng": 26.1025,
                                 "toLat": 46.7712, "toLng": 23.6236}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void injectedErrorReturns500() throws Exception {
        configureFault("ERROR", null);

        mockMvc.perform(get("/api/v1/distance")
                        .param("fromLat", "44.4268")
                        .param("fromLng", "26.1025")
                        .param("toLat", "46.7712")
                        .param("toLng", "23.6236"))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void injectedUnavailabilityReturns503() throws Exception {
        configureFault("UNAVAILABLE", null);

        mockMvc.perform(get("/api/v1/distance")
                        .param("fromLat", "44.4268")
                        .param("fromLng", "26.1025")
                        .param("toLat", "46.7712")
                        .param("toLng", "23.6236"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void slowModeDelaysTheResponse() throws Exception {
        configureFault("SLOW", 150L);

        long startedAt = System.nanoTime();
        mockMvc.perform(get("/api/v1/distance")
                        .param("fromLat", "44.4268")
                        .param("fromLng", "26.1025")
                        .param("toLat", "46.7712")
                        .param("toLng", "23.6236"))
                .andExpect(status().isOk());
        long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L;

        org.assertj.core.api.Assertions.assertThat(elapsedMs).isGreaterThanOrEqualTo(140L);
    }

    @Test
    void faultCanBeReset() throws Exception {
        configureFault("ERROR", null);

        mockMvc.perform(post("/api/v1/distance/fault/reset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("NONE"));

        mockMvc.perform(get("/api/v1/distance")
                        .param("fromLat", "44.4268")
                        .param("fromLng", "26.1025")
                        .param("toLat", "46.7712")
                        .param("toLng", "23.6236"))
                .andExpect(status().isOk());
    }

    private void configureFault(String mode, Long delayMs) throws Exception {
        String body = delayMs == null
                ? "{\"mode\": \"" + mode + "\"}"
                : "{\"mode\": \"" + mode + "\", \"slowDelayMs\": " + delayMs + "}";
        mockMvc.perform(put("/api/v1/distance/fault")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }
}
