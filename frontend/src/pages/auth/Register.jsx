import { useRef, useState } from 'react';
import Alert from '../../components/common/Alert';
import Button from '../../components/common/Button';
import FormField from '../../components/common/FormField';
import Input from '../../components/common/Input';
import Loading from '../../components/common/Loading';
import { getRegistrationErrorMessage, registerUser } from '../../services/authService';
import { validateRegistration } from '../../utils/registrationValidation';

const INITIAL_VALUES = {
  firstName: '',
  lastName: '',
  email: '',
  phone: '',
  password: '',
  confirmPassword: '',
};

const FIELD_ORDER = ['firstName', 'lastName', 'email', 'phone', 'password', 'confirmPassword'];

export default function Register() {
  const [values, setValues] = useState(INITIAL_VALUES);
  const [errors, setErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [registeredUser, setRegisteredUser] = useState(null);
  const submittingRef = useRef(false);

  const handleChange = (event) => {
    const { name, value } = event.target;
    setValues((previous) => ({ ...previous, [name]: value }));
    setErrors((previous) => {
      const next = { ...previous };
      delete next[name];
      if (name === 'email' || name === 'phone') {
        delete next.email;
        delete next.phone;
      }
      if (name === 'password' || name === 'confirmPassword') {
        delete next.password;
        delete next.confirmPassword;
      }
      return next;
    });
    if (submitError) {
      setSubmitError('');
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (submittingRef.current) {
      return;
    }

    const validationErrors = validateRegistration(values);
    setErrors(validationErrors);
    setSubmitError('');

    if (Object.keys(validationErrors).length > 0) {
      const firstInvalidField = FIELD_ORDER.find((field) => validationErrors[field]);
      if (firstInvalidField) {
        document.getElementById(firstInvalidField)?.focus();
      }
      return;
    }

    submittingRef.current = true;
    setIsSubmitting(true);

    try {
      const user = await registerUser(values);
      setValues(INITIAL_VALUES);
      setRegisteredUser(user);
    } catch (error) {
      setSubmitError(getRegistrationErrorMessage(error));
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
  };

  if (registeredUser) {
    const fullName = [registeredUser.firstName, registeredUser.lastName]
      .filter(Boolean)
      .join(' ');

    return (
      <main className="container py-5">
        <div className="row justify-content-center">
          <div className="col-12 col-md-9 col-lg-7 col-xl-6">
            <div className="p-4 bg-white rounded-3 shadow-sm">
              <h1 className="h3 mb-3">Registration complete</h1>
              <Alert variant="success" title="Account created">
                {fullName ? `Welcome, ${fullName}. ` : ''}
                Your account has been created successfully.
              </Alert>
            </div>
          </div>
        </div>
      </main>
    );
  }

  return (
    <main className="container py-5">
      <div className="row justify-content-center">
        <div className="col-12 col-md-9 col-lg-7 col-xl-6">
          <div className="p-4 bg-white rounded-3 shadow-sm">
            <h1 className="h3 mb-2">Create your account</h1>
            <p className="text-muted mb-4">
              Enter your details to register for Contact Manager. An email address or a phone
              number is required.
            </p>

            {submitError && (
              <div className="mb-3">
                <Alert variant="error" title="Registration failed">
                  {submitError}
                </Alert>
              </div>
            )}

            <form onSubmit={handleSubmit} noValidate>
              <div className="row">
                <div className="col-12 col-md-6">
                  <FormField
                    id="firstName"
                    label="First name"
                    required
                    error={errors.firstName}
                  >
                    <Input
                      name="firstName"
                      type="text"
                      placeholder="Jane"
                      value={values.firstName}
                      onChange={handleChange}
                      autoComplete="given-name"
                      maxLength={50}
                      disabled={isSubmitting}
                    />
                  </FormField>
                </div>
                <div className="col-12 col-md-6">
                  <FormField id="lastName" label="Last name" required error={errors.lastName}>
                    <Input
                      name="lastName"
                      type="text"
                      placeholder="Doe"
                      value={values.lastName}
                      onChange={handleChange}
                      autoComplete="family-name"
                      maxLength={50}
                      disabled={isSubmitting}
                    />
                  </FormField>
                </div>
              </div>

              <div className="row">
                <div className="col-12 col-md-6">
                  <FormField
                    id="email"
                    label="Email"
                    error={errors.email}
                    helperText="Optional if you provide a phone number."
                  >
                    <Input
                      name="email"
                      type="email"
                      placeholder="jane@example.com"
                      value={values.email}
                      onChange={handleChange}
                      autoComplete="email"
                      maxLength={255}
                      disabled={isSubmitting}
                    />
                  </FormField>
                </div>
                <div className="col-12 col-md-6">
                  <FormField
                    id="phone"
                    label="Phone"
                    error={errors.phone}
                    helperText="Optional if you provide an email address."
                  >
                    <Input
                      name="phone"
                      type="tel"
                      placeholder="+1 (555) 123-4567"
                      value={values.phone}
                      onChange={handleChange}
                      autoComplete="tel"
                      maxLength={20}
                      disabled={isSubmitting}
                    />
                  </FormField>
                </div>
              </div>

              <FormField
                id="password"
                label="Password"
                required
                error={errors.password}
                helperText="Use 8-100 characters."
              >
                <Input
                  name="password"
                  type="password"
                  placeholder="Create a password"
                  value={values.password}
                  onChange={handleChange}
                  autoComplete="new-password"
                  maxLength={100}
                  disabled={isSubmitting}
                />
              </FormField>

              <FormField
                id="confirmPassword"
                label="Confirm password"
                required
                error={errors.confirmPassword}
              >
                <Input
                  name="confirmPassword"
                  type="password"
                  placeholder="Re-enter your password"
                  value={values.confirmPassword}
                  onChange={handleChange}
                  autoComplete="new-password"
                  maxLength={100}
                  disabled={isSubmitting}
                />
              </FormField>

              <Button
                type="submit"
                variant="primary"
                className="w-100"
                disabled={isSubmitting}
              >
                Create account
              </Button>

              {isSubmitting && (
                <div className="d-flex justify-content-center mt-3">
                  <Loading size="sm" text="Creating your account..." />
                </div>
              )}
            </form>
          </div>
        </div>
      </div>
    </main>
  );
}
