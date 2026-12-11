package vn.sotro.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

/** Tạo access token (JWT HS256). Subject là owner id, không đưa thông tin cá nhân vào token. */
@Service
public class JwtTokenService {

	static final String ISSUER = "sotro";

	private final JwtEncoder encoder;
	private final JwtProperties properties;
	private final Clock clock;

	public JwtTokenService(JwtProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
		byte[] keyBytes = properties.secret().getBytes(StandardCharsets.UTF_8);
		this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(keyBytes));
	}

	public String createAccessToken(Long ownerId) {
		return encode(ownerId, "OWNER");
	}

	public String createAdminAccessToken(Long adminId) {
		return encode(adminId, "ADMIN");
	}

	private String encode(Long subjectId, String role) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(ISSUER)
				.subject(subjectId.toString())
				.claim("role", role)
				.issuedAt(now)
				.expiresAt(now.plus(properties.accessTokenTtl()))
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

}
