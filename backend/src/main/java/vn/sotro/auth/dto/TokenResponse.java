package vn.sotro.auth.dto;

/**
 * @param expiresIn số giây còn lại của access token
 */
public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {
}
