package com.company.boilerplate.presentation.web.catalog;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.company.boilerplate.application.catalog.ProductCatalogService;
import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.exception.NotFoundException;
import com.company.boilerplate.presentation.web.catalog.dto.ProductCreateRequest;
import com.company.boilerplate.presentation.web.catalog.dto.ProductResponse;

/** Unit tests for {@link ProductController}. */
@WebMvcTest(ProductController.class)
@WithMockUser
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProductCatalogService productCatalogService;

    @MockBean
    private ProductWebMapper mapper;

    @Test
    void shouldReturn201WithProductResponse() throws Exception {
        var request = new ProductCreateRequest(
                1,
                "P001",
                "Product One",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                "desc",
                true,
                7,
                "img",
                true);
        var command = new CreateProductCommand(
                1,
                "P001",
                "Product One",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                "desc",
                true,
                7,
                "img",
                true);
        var result = product(1);
        var response = new ProductResponse(
                1,
                1,
                "P001",
                "Product One",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                5,
                BigDecimal.ZERO,
                "desc",
                true,
                7,
                8,
                LocalDateTime.now(),
                LocalDateTime.now(),
                "img",
                true);

        when(mapper.toCreateCommand(any(ProductCreateRequest.class))).thenReturn(command);
        when(productCatalogService.createProduct(command)).thenReturn(result);
        when(mapper.toResponse(result)).thenReturn(response);

        mockMvc.perform(post("/api/v1/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.code").value("P001"));
    }

    @Test
    void shouldReturn200WhenFound() throws Exception {
        ProductResult result = product(5);
        ProductResponse response = new ProductResponse(
                5,
                1,
                "P005",
                "Product Five",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                5,
                BigDecimal.ZERO,
                "desc",
                true,
                7,
                8,
                LocalDateTime.now(),
                LocalDateTime.now(),
                "img",
                true);

        when(productCatalogService.getById(5)).thenReturn(result);
        when(mapper.toResponse(result)).thenReturn(response);

        mockMvc.perform(get("/api/v1/products/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.code").value("P005"));
    }

    @Test
    void shouldReturn404WithErrorCodeWhenProductNotFound() throws Exception {
        when(productCatalogService.getById(999))
                .thenThrow(new NotFoundException("PRODUCT_NOT_FOUND", "Product id=999 not found"));

        mockMvc.perform(get("/api/v1/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void shouldReturn200WhenActiveUpdated() throws Exception {
        mockMvc.perform(patch("/api/v1/products/5/active")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("OK"));
    }

    private ProductResult product(int id) {
        return new ProductResult(
                id,
                1,
                "P00" + id,
                "Product Five",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                5,
                BigDecimal.ZERO,
                "desc",
                true,
                7,
                8,
                LocalDateTime.now(),
                LocalDateTime.now(),
                "img",
                true);
    }
}
