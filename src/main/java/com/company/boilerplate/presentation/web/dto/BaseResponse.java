package com.company.boilerplate.presentation.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Phong bì phản hồi chuẩn cho tất cả REST API. */
@Schema(description = "Phong bì phản hồi chuẩn cho tất cả REST API")
public record BaseResponse<T>(
        @Schema(description = "true khi thao tác thành công") boolean success,
        @Schema(description = "Mã lỗi nghiệp vụ — null khi thành công", nullable = true) String errorCode,
        @Schema(description = "Thông điệp mô tả kết quả") String message,
        @Schema(description = "Dữ liệu phản hồi — null khi lỗi", nullable = true) T data) {

    /**
     * Returns a successful response with payload.
     *
     * @param data response payload
     * @return success response
     * @param <T> payload type
     */
    public static <T> BaseResponse<T> ok(T data) {
        return new BaseResponse<>(true, null, "OK", data);
    }

    /**
     * Returns a successful response without payload.
     *
     * @return success response with null data
     */
    public static BaseResponse<Void> noContent() {
        return new BaseResponse<>(true, null, "OK", null);
    }

    /**
     * Returns an error response without payload.
     *
     * @param errorCode application error code
     * @param message human-readable message
     * @return error response
     * @param <T> payload type
     */
    public static <T> BaseResponse<T> error(String errorCode, String message) {
        return new BaseResponse<>(false, errorCode, message, null);
    }
}
