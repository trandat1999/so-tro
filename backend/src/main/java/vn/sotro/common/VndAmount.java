package vn.sotro.common;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Số tiền VND hợp lệ: bắt buộc, không âm, không có phần thập phân, tối đa 12 chữ số. */
@Documented
@Constraint(validatedBy = {})
@ReportAsSingleViolation
@NotNull
@DecimalMin("0")
@Digits(integer = 12, fraction = 0)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface VndAmount {

	String message() default "Số tiền phải là số nguyên không âm (VND không có phần thập phân)";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
