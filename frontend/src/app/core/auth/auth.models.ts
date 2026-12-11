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
  /** Phải là true. Ô trên form không được tích sẵn. */
  acceptPrivacy: boolean;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export interface ForgotPasswordResponse {
  message: string;
  devCode?: string | null;
}

export interface ResetPasswordRequest {
  phone: string;
  code: string;
  newPassword: string;
}
