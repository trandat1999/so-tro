package vn.sotro.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Tiêm owner id của chủ trọ đang đăng nhập (lấy từ JWT) vào tham số controller kiểu {@code Long}.
 * Đây là cách duy nhất để controller biết owner_id, nhằm tránh nhận owner_id từ request.
 */
@Documented
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentOwnerId {
}
