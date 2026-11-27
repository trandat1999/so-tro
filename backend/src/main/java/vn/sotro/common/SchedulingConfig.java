package vn.sotro.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bật các tác vụ {@code @Scheduled} (hiện chỉ có dọn refresh token). */
@Configuration
@EnableScheduling
public class SchedulingConfig {

}
