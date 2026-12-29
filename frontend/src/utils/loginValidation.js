import {
  PASSWORD_MAX_BYTES,
  PASSWORD_MAX_LENGTH,
} from './registrationValidation';

function utf8ByteLength(value) {
  return new TextEncoder().encode(value).length;
}

/**
 * Validates the login form using the same rules as the backend LoginRequest DTO.
 * Returns { fieldName: message } for each invalid field.
 */
export function validateLogin(values) {
  const errors = {};
  const emailOrPhone = (values.emailOrPhone ?? '').trim();
  const password = values.password ?? '';

  if (!emailOrPhone) {
    errors.emailOrPhone = 'Email or phone number is required.';
  }

  if (!password.trim()) {
    errors.password = 'Password is required.';
  } else if (password.length > PASSWORD_MAX_LENGTH) {
    errors.password = `Password must be at most ${PASSWORD_MAX_LENGTH} characters.`;
  } else if (utf8ByteLength(password) > PASSWORD_MAX_BYTES) {
    errors.password = `Password must be at most ${PASSWORD_MAX_BYTES} bytes.`;
  }

  return errors;
}
