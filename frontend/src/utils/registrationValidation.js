const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^(?=(?:\D*\d){7,20}\D*$)[\d+()\-\s]{1,20}$/;

export const FIRST_NAME_MAX_LENGTH = 50;
export const LAST_NAME_MAX_LENGTH = 50;
export const EMAIL_MAX_LENGTH = 255;
export const PHONE_MAX_LENGTH = 20;
export const PASSWORD_MIN_LENGTH = 8;
export const PASSWORD_MAX_LENGTH = 100;
export const PASSWORD_MAX_BYTES = 72;

function utf8ByteLength(value) {
  return new TextEncoder().encode(value).length;
}

/**
 * Validates the registration form using the same rules as the backend
 * UserRegistrationRequest DTO. Returns { fieldName: message } for each
 * invalid field; confirmPassword is frontend-only.
 */
export function validateRegistration(values) {
  const errors = {};
  const firstName = (values.firstName ?? '').trim();
  const lastName = (values.lastName ?? '').trim();
  const email = (values.email ?? '').trim();
  const phone = (values.phone ?? '').trim();
  const password = values.password ?? '';
  const confirmPassword = values.confirmPassword ?? '';

  if (!firstName) {
    errors.firstName = 'First name is required.';
  } else if (firstName.length > FIRST_NAME_MAX_LENGTH) {
    errors.firstName = `First name must be at most ${FIRST_NAME_MAX_LENGTH} characters.`;
  }

  if (!lastName) {
    errors.lastName = 'Last name is required.';
  } else if (lastName.length > LAST_NAME_MAX_LENGTH) {
    errors.lastName = `Last name must be at most ${LAST_NAME_MAX_LENGTH} characters.`;
  }

  if (!email && !phone) {
    errors.email = 'Enter an email address or a phone number.';
  }

  if (email) {
    if (email.length > EMAIL_MAX_LENGTH) {
      errors.email = `Email must be at most ${EMAIL_MAX_LENGTH} characters.`;
    } else if (!EMAIL_PATTERN.test(email)) {
      errors.email = 'Enter a valid email address.';
    }
  }

  if (phone && !PHONE_PATTERN.test(phone)) {
    errors.phone =
      'Phone must contain 7-20 digits and be at most 20 characters (+ and spaces allowed).';
  }

  if (!password.trim()) {
    errors.password = 'Password is required.';
  } else if (password.length < PASSWORD_MIN_LENGTH || password.length > PASSWORD_MAX_LENGTH) {
    errors.password = `Password must be between ${PASSWORD_MIN_LENGTH} and ${PASSWORD_MAX_LENGTH} characters.`;
  } else if (utf8ByteLength(password) > PASSWORD_MAX_BYTES) {
    errors.password = `Password must be at most ${PASSWORD_MAX_BYTES} bytes.`;
  }

  if (!confirmPassword) {
    errors.confirmPassword = 'Please confirm your password.';
  } else if (confirmPassword !== password) {
    errors.confirmPassword = 'Passwords do not match.';
  }

  return errors;
}
