import api from './api';

/**
 * Builds the exact payload expected by the backend UserRegistrationRequest DTO.
 * Blank optional fields are omitted so the backend validates only what was sent.
 */
export function buildRegistrationPayload(values) {
  const payload = {
    firstName: (values.firstName ?? '').trim(),
    lastName: (values.lastName ?? '').trim(),
    password: values.password ?? '',
  };

  const email = (values.email ?? '').trim();
  const phone = (values.phone ?? '').trim();

  if (email) {
    payload.email = email;
  }
  if (phone) {
    payload.phone = phone;
  }

  return payload;
}

export async function registerUser(values) {
  const response = await api.post('/auth/register', buildRegistrationPayload(values));
  return response.data;
}

/**
 * Maps registration failures to user-facing messages without exposing internal details.
 */
export function getRegistrationErrorMessage(error) {
  const response = error?.response;
  if (!response) {
    return 'Unable to reach the server. Please check your connection and try again.';
  }

  const serverMessage =
    typeof response.data?.message === 'string' ? response.data.message.trim() : '';

  if (response.status === 409) {
    return serverMessage || 'An account with these details is already registered.';
  }
  if (response.status === 400) {
    return serverMessage || 'Please check your details and try again.';
  }
  if (response.status >= 500) {
    return 'Something went wrong on the server. Please try again later.';
  }
  return serverMessage || 'Registration could not be completed. Please try again.';
}
