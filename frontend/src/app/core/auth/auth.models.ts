export interface AuthTokens {
  accessToken: string;
  refreshToken: string;
}

/** Phản hồi của login/register/refresh; chỉ lưu hai token cần dùng. */
export interface TokenResponse extends AuthTokens {
  tokenType: string;
  expiresIn: number;
}

export interface Owner {
  id: number;
  name: string;
  phone: string;
}

export interface LoginRequest {
  phone: string;
  password: string;
}

export interface RegisterRequest extends LoginRequest {
  name: string;
}
