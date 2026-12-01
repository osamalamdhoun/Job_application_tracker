/* Temporary contract subset matching backend AuthDtos. Replace with npm run generate:api against a running backend. */
export interface components {
  schemas: {
    LoginRequest: { email: string; password: string };
    RegisterRequest: { email: string; password: string; displayName: string };
    RefreshRequest: { refreshToken: string };
    TokenResponse: { accessToken: string; tokenType: string; expiresIn: number; refreshToken: string };
    UserResponse: { id: string; email: string; displayName: string };
  };
}
