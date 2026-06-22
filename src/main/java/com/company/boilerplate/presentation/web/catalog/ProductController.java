package com.company.boilerplate.presentation.web.catalog;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.company.boilerplate.application.catalog.ProductCatalogService;
import com.company.boilerplate.domain.catalog.query.ProductFilterQuery;
import com.company.boilerplate.domain.catalog.query.ProductSearchQuery;
import com.company.boilerplate.presentation.web.catalog.dto.ProductCreateRequest;
import com.company.boilerplate.presentation.web.catalog.dto.ProductResponse;
import com.company.boilerplate.presentation.web.catalog.dto.ProductSummaryResponse;
import com.company.boilerplate.presentation.web.catalog.dto.ProductUpdateActiveRequest;
import com.company.boilerplate.presentation.web.catalog.dto.ProductUpdateRequest;
import com.company.boilerplate.presentation.web.dto.BaseResponse;
import com.company.boilerplate.presentation.web.dto.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** REST adapter for product catalog operations. */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products", description = "Quản lý sản phẩm")
public class ProductController {

    private final ProductCatalogService productCatalogService;
    private final ProductWebMapper mapper;

    /**
     * Creates the controller with required dependencies.
     *
     * @param productCatalogService catalog service
     * @param mapper web mapper
     */
    public ProductController(ProductCatalogService productCatalogService, ProductWebMapper mapper) {
        this.productCatalogService = productCatalogService;
        this.mapper = mapper;
    }

    /**
     * Creates a product.
     *
     * @param request create request
     * @return created product
     */
    @PostMapping
    @Operation(summary = "Tạo sản phẩm mới", description = "Tạo mới một sản phẩm trong công ty.")
    @ApiResponse(responseCode = "201", description = "Sản phẩm được tạo thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu đầu vào không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Mã sản phẩm bị trùng",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<ProductResponse>> createProduct(
            @Valid @RequestBody ProductCreateRequest request) {
        ProductResponse response =
                mapper.toResponse(productCatalogService.createProduct(mapper.toCreateCommand(request)));
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.ok(response));
    }

    /**
     * Returns a product by id.
     *
     * @param id product identifier
     * @return product details
     */
    @GetMapping("/{id}")
    @Operation(summary = "Lấy sản phẩm theo ID", description = "Lấy chi tiết một sản phẩm theo ID.")
    @ApiResponse(responseCode = "200", description = "Lấy sản phẩm thành công")
    @ApiResponse(
            responseCode = "404",
            description = "Không tìm thấy sản phẩm",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<ProductResponse>> getById(@PathVariable int id) {
        return ResponseEntity.ok(BaseResponse.ok(mapper.toResponse(productCatalogService.getById(id))));
    }

    /**
     * Updates mutable product fields.
     *
     * @param id product identifier
     * @param request update request
     * @return updated product
     */
    @PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật thông tin sản phẩm",
            description = "Cập nhật các trường cho phép thay đổi của sản phẩm.")
    @ApiResponse(responseCode = "200", description = "Cập nhật sản phẩm thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu đầu vào không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Không tìm thấy sản phẩm",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Mã sản phẩm bị trùng",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<ProductResponse>> updateProduct(
            @PathVariable int id, @Valid @RequestBody ProductUpdateRequest request) {
        ProductResponse response =
                mapper.toResponse(productCatalogService.updateProduct(mapper.toUpdateCommand(id, request)));
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /**
     * Updates product active state.
     *
     * @param id product identifier
     * @param request active update request
     * @return success response without payload
     */
    @PatchMapping("/{id}/active")
    @Operation(summary = "Cập nhật trạng thái active", description = "Bật hoặc tắt trạng thái active của sản phẩm.")
    @ApiResponse(responseCode = "200", description = "Cập nhật trạng thái thành công")
    @ApiResponse(
            responseCode = "404",
            description = "Không tìm thấy sản phẩm",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<Void>> updateActive(
            @PathVariable int id, @Valid @RequestBody ProductUpdateActiveRequest request) {
        productCatalogService.updateActive(id, request.active());
        return ResponseEntity.ok(BaseResponse.noContent());
    }

    /**
     * Filters products from the relational store.
     *
     * @param query filter query
     * @param pageable page request
     * @return paged product summaries
     */
    @GetMapping
    @Operation(
            summary = "Lọc sản phẩm từ RDBMS (filter chính xác)",
            description = "Lọc sản phẩm bằng bộ lọc chính xác trên dữ liệu quan hệ.")
    @ApiResponse(responseCode = "200", description = "Lọc sản phẩm thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Tham số lọc không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<PageResponse<ProductSummaryResponse>>> filterProducts(
            @ModelAttribute @Valid ProductFilterQuery query, Pageable pageable) {
        var page = productCatalogService.filterProducts(query, pageable);
        PageResponse<ProductSummaryResponse> response = new PageResponse<>(
                page.getContent().stream().map(mapper::toSummaryResponse).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                page.getTotalElements(),
                page.getTotalPages());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /**
     * Full-text searches products from Elasticsearch.
     *
     * @param query search query
     * @param pageable page request
     * @return paged product summaries
     */
    @GetMapping("/search")
    @Operation(
            summary = "Full-text search sản phẩm từ Elasticsearch",
            description = "Tìm kiếm sản phẩm full-text trên chỉ mục Elasticsearch.")
    @ApiResponse(responseCode = "200", description = "Tìm kiếm sản phẩm thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Tham số tìm kiếm không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<PageResponse<ProductSummaryResponse>>> search(
            @ModelAttribute @Valid ProductSearchQuery query, Pageable pageable) {
        var page = productCatalogService.search(query, pageable);
        PageResponse<ProductSummaryResponse> response = new PageResponse<>(
                page.getContent().stream().map(mapper::toSummaryResponse).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                page.getTotalElements(),
                page.getTotalPages());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }
}
