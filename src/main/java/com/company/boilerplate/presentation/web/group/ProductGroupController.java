package com.company.boilerplate.presentation.web.group;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.company.boilerplate.application.group.ProductGroupService;
import com.company.boilerplate.presentation.web.catalog.ProductWebMapper;
import com.company.boilerplate.presentation.web.dto.BaseResponse;
import com.company.boilerplate.presentation.web.group.dto.ProductAssignGroupRequest;
import com.company.boilerplate.presentation.web.group.dto.ProductGroupCreateRequest;
import com.company.boilerplate.presentation.web.group.dto.ProductGroupResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** REST adapter for product group operations. */
@RestController
@RequestMapping("/api/v1/product-groups")
@Tag(name = "Product Groups", description = "Quản lý nhóm sản phẩm")
public class ProductGroupController {

    private final ProductGroupService productGroupService;
    private final ProductGroupWebMapper groupMapper;
    private final ProductWebMapper productWebMapper;

    /**
     * Creates the controller with required dependencies.
     *
     * @param productGroupService group service
     * @param groupMapper group mapper
     * @param productWebMapper product mapper
     */
    public ProductGroupController(
            ProductGroupService productGroupService,
            ProductGroupWebMapper groupMapper,
            ProductWebMapper productWebMapper) {
        this.productGroupService = productGroupService;
        this.groupMapper = groupMapper;
        this.productWebMapper = productWebMapper;
    }

    /**
     * Creates a group.
     *
     * @param request request DTO
     * @return created group
     */
    @PostMapping
    @Operation(summary = "Tạo nhóm sản phẩm", description = "Tạo mới một nhóm sản phẩm.")
    @ApiResponse(responseCode = "201", description = "Nhóm sản phẩm được tạo thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu đầu vào không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Mã nhóm bị trùng",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<ProductGroupResponse>> createGroup(
            @Valid @RequestBody ProductGroupCreateRequest request) {
        ProductGroupResponse response =
                groupMapper.toResponse(productGroupService.createGroup(groupMapper.toCreateCommand(request)));
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.ok(response));
    }

    /**
     * Returns a flat group tree list.
     *
     * @param comId company identifier
     * @return groups
     */
    @GetMapping
    @Operation(
            summary = "Lấy danh sách nhóm phẳng (frontend tự build tree)",
            description = "Lấy danh sách nhóm sản phẩm phẳng để frontend tự dựng cây.")
    @ApiResponse(responseCode = "200", description = "Lấy danh sách nhóm thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Tham số comId không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<List<ProductGroupResponse>>> getGroupTree(@RequestParam int comId) {
        List<ProductGroupResponse> response = productGroupService.getGroupTree(comId).stream()
                .map(groupMapper::toResponse)
                .toList();
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /**
     * Assigns products to a group.
     *
     * @param request request DTO
     * @return success response without payload
     */
    @PostMapping("/assignments")
    @Operation(summary = "Gán sản phẩm vào nhóm", description = "Gán nhiều sản phẩm vào một nhóm.")
    @ApiResponse(responseCode = "200", description = "Gán sản phẩm vào nhóm thành công")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu đầu vào không hợp lệ",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Không tìm thấy sản phẩm hoặc nhóm",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<Void>> assignProducts(@Valid @RequestBody ProductAssignGroupRequest request) {
        productGroupService.assignProducts(productWebMapper.toAssignCommand(request));
        return ResponseEntity.ok(BaseResponse.noContent());
    }

    /**
     * Removes one product-group assignment.
     *
     * @param groupId group identifier
     * @param productId product identifier
     * @return success response without payload
     */
    @DeleteMapping("/{groupId}/products/{productId}")
    @Operation(summary = "Bỏ gán sản phẩm khỏi nhóm", description = "Xóa liên kết giữa một sản phẩm và một nhóm.")
    @ApiResponse(responseCode = "200", description = "Bỏ gán sản phẩm khỏi nhóm thành công")
    public ResponseEntity<BaseResponse<Void>> unassignProduct(@PathVariable int groupId, @PathVariable int productId) {
        productGroupService.unassignProduct(productId, groupId);
        return ResponseEntity.ok(BaseResponse.noContent());
    }

    /**
     * Returns groups assigned to a product.
     *
     * @param productId product identifier
     * @return groups
     */
    @GetMapping("/by-product/{productId}")
    @Operation(
            summary = "Lấy các nhóm đã gán cho một sản phẩm",
            description = "Lấy danh sách nhóm mà một sản phẩm đang được gán vào.")
    @ApiResponse(responseCode = "200", description = "Lấy danh sách nhóm của sản phẩm thành công")
    @ApiResponse(
            responseCode = "404",
            description = "Không tìm thấy sản phẩm",
            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
    public ResponseEntity<BaseResponse<List<ProductGroupResponse>>> findGroupsByProduct(@PathVariable int productId) {
        List<ProductGroupResponse> response = productGroupService.findGroupsByProduct(productId).stream()
                .map(groupMapper::toResponse)
                .toList();
        return ResponseEntity.ok(BaseResponse.ok(response));
    }
}
