package vn.sotro.admin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import vn.sotro.auth.PhoneNumber;

/** Tạo tài khoản quản trị lần đầu từ cấu hình. Không đổi mật khẩu nếu tài khoản đã có. */
@Component
public class AdminAccountSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminAccountSeeder.class);
	private static final int MIN_PASSWORD_LENGTH = 8;

	private final AdminProperties properties;
	private final AdminAccountRepository accounts;
	private final PasswordEncoder passwordEncoder;

	public AdminAccountSeeder(AdminProperties properties, AdminAccountRepository accounts,
			PasswordEncoder passwordEncoder) {
		this.properties = properties;
		this.accounts = accounts;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	public void run(ApplicationArguments args) {
		String phone = PhoneNumber.normalize(properties.phone()).orElse("");
		String password = properties.password() == null ? "" : properties.password();
		if (phone.isBlank() && password.isBlank()) {
			log.info("Chưa cấu hình tài khoản quản trị (ADMIN_PHONE, ADMIN_PASSWORD)");
			return;
		}
		if (phone.isBlank() || password.isBlank()) {
			throw new IllegalStateException("ADMIN_PHONE và ADMIN_PASSWORD phải cùng có hoặc cùng để trống");
		}
		if (password.length() < MIN_PASSWORD_LENGTH || password.length() > 72) {
			throw new IllegalStateException("ADMIN_PASSWORD phải từ 8 đến 72 ký tự");
		}
		if (accounts.existsByPhone(phone)) {
			return;
		}
		String name = properties.name() == null || properties.name().isBlank() ? "Quản trị" : properties.name().trim();
		accounts.save(new AdminAccount(name, phone, passwordEncoder.encode(password)));
		log.info("Đã tạo tài khoản quản trị");
	}

}
