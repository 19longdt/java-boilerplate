package com.company.boilerplate.presentation.web.unit;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.company.boilerplate.application.unit.ProductUnitService;
import com.company.boilerplate.presentation.web.dto.BaseResponse;
import com.company.boilerplate.presentation.web.unit.dto.ProductProductUnitRequest;
import com.company.boilerplate.presentation.web.unit.dto.ProductProductUnitResponse;
import com.company.boilerplate.presentation.web.unit.dto.ProductUnitCreateRequest;
import com.company.boilerplate.presentation.web.unit.dto.ProductUnitResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** REST adapter for product unit operations. */
@RestController
@Tag(name = "Product Units", description = "Quản lý đơn vị tính sản phẩm")
public class ProductUnitController {

    private final ProductUnitService productUnitService;
    private final ProductUnitWebMapper mapper;

    /**
     * Creates the controller with required dependencies.
     *
     * @param productUnitService unit service
     * @param mapper unit mapper
     */
    public ProductUnitController(ProductUnitService productUnitService, ProductUnitWebMapper mapper) {
        this.productUnitService = productUnitService;
        this.mapper = mapper;
    }

    /**
     * Creates a product unit.
     *
     * @param request request DTO
     * @return created unit
     */
    @PostMapping("/api/v1/product-units")
    @Operation(summary = "Tạo đơn vị tính", description = "Tạo mới một đơn vị tính sản phẩm.")
    @ApiResponse(responseCode = "201", description = "Đơn vị tính được tạo thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu đầu vào không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Đơn vị tính bị trùng",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<ProductUnitResponse>> createUnit(
            @Valid @RequestBody ProductUnitCreateRequest request) {
        ProductUnitResponse response =
                mapper.toResponse(productUnitService.createUnit(mapper.toCreateCommand(request)));
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.ok(response));
    }

    /**
     * Returns units by company.
     *
     * @param comId company identifier
     * @return units
     */
    @GetMapping("/api/v1/product-units")
    @Operation(
            summary = "Lấy danh sách đơn vị tính theo công ty",
            description = "Lấy toàn bộ đơn vị tính thuộc một công ty.")
    @ApiResponse(responseCode = "200", description = "Lấy danh sách đơn vị tính thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Tham số comId không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<List<ProductUnitResponse>>> getUnitsByComId(@RequestParam int comId) {
        List<ProductUnitResponse> response = productUnitService.getUnitsByComId(comId).stream()
                .map(mapper::toResponse)
                .toList();
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /**
     * Replaces product-unit links.
     *
     * @param id product identifier
     * @param requests request DTOs
     * @return saved links
     */
    @PutMapping("/api/v1/products/{id}/units")
    @Operation(
            summary = "Thay thế toàn bộ liên kết đơn vị tính của sản phẩm",
            description = "Thay thế toàn bộ danh sách đơn vị tính được gán với một sản phẩm.")
    @ApiResponse(responseCode = "200", description = "Lưu danh sách đơn vị tính của sản phẩm thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu đầu vào không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Không tìm thấy sản phẩm hoặc đơn vị tính",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<List<ProductProductUnitResponse>>> saveProductUnits(
            @PathVariable int id, @Valid @RequestBody List<ProductProductUnitRequest> requests) {
        List<ProductProductUnitResponse> response =
                productUnitService.saveProductUnits(id, mapper.toProductUnitCommands(requests)).stream()
                        .map(mapper::toResponse)
                        .toList();
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /**
     * Returns product-unit links for a product.
     *
     * @param id product identifier
     * @return product-unit links
     */
    @GetMapping("/api/v1/products/{id}/units")
    @Operation(
            summary = "Lấy danh sách đơn vị tính của sản phẩm",
            description = "Lấy danh sách đơn vị tính đang được gán với một sản phẩm.")
    @ApiResponse(responseCode = "200", description = "Lấy danh sách đơn vị tính của sản phẩm thành công")
    @ApiResponse(
            responseCode = "404",
            description = "Không tìm thấy sản phẩm",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<List<ProductProductUnitResponse>>> getProductUnits(@PathVariable int id) {
        List<ProductProductUnitResponse> response = productUnitService.getProductUnits(id).stream()
                .map(mapper::toResponse)
                .toList();
        return ResponseEntity.ok(BaseResponse.ok(response));
    }
}
