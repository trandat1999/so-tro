package vn.sotro.auth.dto;

/** Thông tin chủ trọ đang đăng nhập. Không bao gồm mật khẩu. */
public record OwnerResponse(Long id, String name, String phone) {
}
