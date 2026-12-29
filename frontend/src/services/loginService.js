import api from './api';

/**
 * Builds the exact payload expected by the backend LoginRequest DTO.
 */
export function buildLoginPayload(values) {
  return {
    emailOrPhone: (values.emailOrPhone ?? '').trim(),
    password: values.password ?? '',
  };
}

/**
 * Calls POST /api/auth/login and returns { accessToken, tokenType, expiresIn }.
 * Token storage and auth state belong to F05.
 */
export async function loginUser(values) {
  const response = await api.post('/auth/login', buildLoginPayload(values));
  return response.data;
}

/**
 * Maps login failures to user-facing messages without revealing whether an account exists.
 */
export function getLoginErrorMessage(error) {
  const response = error?.response;
  if (!response) {
    return 'Unable to reach the server. Please check your connection and try again.';
  }

  const serverMessage =
    typeof response.data?.message === 'string' ? response.data.message.trim() : '';

  if (response.status === 401) {
    return 'Incorrect email/phone or password.';
  }
  if (response.status === 400) {
    return serverMessage || 'Please check your details and try again.';
  }
  if (response.status >= 500) {
    return 'Something went wrong on the server. Please try again later.';
  }
  return serverMessage || 'Login could not be completed. Please try again.';
}
