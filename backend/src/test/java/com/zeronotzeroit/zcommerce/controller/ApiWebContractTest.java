package com.zeronotzeroit.zcommerce.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.zeronotzeroit.zcommerce.authentication.*;
import com.zeronotzeroit.zcommerce.catalog.controller.ProductController;
import com.zeronotzeroit.zcommerce.catalog.service.InventoryService;
import com.zeronotzeroit.zcommerce.collections.service.CollectionService;
import com.zeronotzeroit.zcommerce.config.SecurityConfig;
import com.zeronotzeroit.zcommerce.filter.SecurityErrors;
import com.zeronotzeroit.zcommerce.testing.FixtureTime;
import com.zeronotzeroit.zcommerce.utility.ResponseBuilder;
import org.junit.jupiter.api.Test;
import com.zeronotzeroit.zcommerce.customer.BuyerSessions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ProductController.class, excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import({SecurityConfig.class, SecurityErrors.class, ResponseBuilder.class, FixtureTime.class})
class ApiWebContractTest {
    @MockitoBean BuyerSessions buyers;

    @Autowired MockMvc mvc;
    @MockitoBean StaffSessions sessions;
    @MockitoBean InventoryService inventory;
    @MockitoBean CollectionService lists;

    @Test void missingSessionUsesTheSameJsonErrorContractBeforeMvc() throws Exception {
        mvc.perform(get("/api/v1/product/all-products"))
            .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"))
            .andExpect(jsonPath("$.statusCode").value(401)).andExpect(jsonPath("$.status").value("Unauthorized"))
            .andExpect(jsonPath("$.message").isString()).andExpect(jsonPath("$.content").doesNotExist());
        verifyNoInteractions(inventory, lists);
    }

    @Test void validationReturnsFieldErrorsWithActualHttp400() throws Exception {
        when(sessions.authenticate("fixture")).thenReturn(new StaffPrincipal(StaffRole.MANAGER, "manager", 1, "sid", "test-only", 0, com.zeronotzeroit.zcommerce.access.model.Features.ceiling(StaffRole.MANAGER)));
        mvc.perform(post("/api/v1/product/create").header("Authorization", "Bearer fixture")
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\":0,\"name\":\"\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400))
            .andExpect(jsonPath("$.errorResponseDTO[?(@.field == 'price')].message").isNotEmpty());
        verifyNoInteractions(inventory);
    }

    @Test void wrongVerbAndUnreadableInputDoNotLookLikeSuccessfulUpdates() throws Exception {
        when(sessions.authenticate("fixture")).thenReturn(new StaffPrincipal(StaffRole.MANAGER, "manager", 1, "sid", "test-only", 0, com.zeronotzeroit.zcommerce.access.model.Features.ceiling(StaffRole.MANAGER)));
        mvc.perform(post("/api/v1/product/update/mango").header("Authorization", "Bearer fixture"))
            .andExpect(status().isMethodNotAllowed()).andExpect(header().exists("Allow"))
            .andExpect(jsonPath("$.statusCode").value(405));
        mvc.perform(put("/api/v1/product/update/mango").header("Authorization", "Bearer fixture")
                .contentType(MediaType.APPLICATION_JSON).content("{not-json"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Invalid request body."));
        verifyNoInteractions(inventory);
    }

    @Test void representativeCannotReadInventoryEvenWithAValidSession() throws Exception {
        when(sessions.authenticate("fixture")).thenReturn(new StaffPrincipal(StaffRole.REPRESENTATIVE, "staff-id", 1, "sid", "test-only", 0, com.zeronotzeroit.zcommerce.access.model.Features.ceiling(StaffRole.REPRESENTATIVE)));
        mvc.perform(get("/api/v1/product/details/mango").header("Authorization", "Bearer fixture"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.statusCode").value(403));
        verifyNoInteractions(inventory);
    }
}
