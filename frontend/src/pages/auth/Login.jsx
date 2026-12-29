import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import Alert from '../../components/common/Alert';
import Button from '../../components/common/Button';
import FormField from '../../components/common/FormField';
import Input from '../../components/common/Input';
import Loading from '../../components/common/Loading';
import { getLoginErrorMessage, loginUser } from '../../services/loginService';
import { validateLogin } from '../../utils/loginValidation';
import useAuth from '../../hooks/useAuth';

const INITIAL_VALUES = {
  emailOrPhone: '',
  password: '',
};

const FIELD_ORDER = ['emailOrPhone', 'password'];

function PasswordInput({
  id,
  invalid = false,
  required = false,
  'aria-describedby': ariaDescribedBy,
  ...inputProps
}) {
  const [visible, setVisible] = useState(false);

  return (
    <div className="d-flex gap-2">
      <div className="flex-grow-1">
        <Input
          id={id}
          invalid={invalid}
          required={required}
          aria-describedby={ariaDescribedBy}
          {...inputProps}
          type={visible ? 'text' : 'password'}
        />
      </div>
      <Button
        type="button"
        variant="ghost"
        className="flex-shrink-0"
        onClick={() => setVisible((previous) => !previous)}
        aria-label={visible ? 'Hide password' : 'Show password'}
        aria-pressed={visible}
      >
        {visible ? 'Hide' : 'Show'}
      </Button>
    </div>
  );
}

export default function Login() {
  const [values, setValues] = useState(INITIAL_VALUES);
  const [errors, setErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [successMessage, setSuccessMessage] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);
  const isMountedRef = useRef(false);
  const pendingAttemptRef = useRef(null);
  const { login, startLoginAttempt, cancelLoginAttempt } = useAuth();

  useEffect(() => {
    isMountedRef.current = true;
    return () => {
      isMountedRef.current = false;
      if (pendingAttemptRef.current !== null) {
        cancelLoginAttempt(pendingAttemptRef.current);
        pendingAttemptRef.current = null;
      }
    };
  }, [cancelLoginAttempt]);

  const handleChange = (event) => {
    const { name, value } = event.target;
    setValues((previous) => ({ ...previous, [name]: value }));
    setErrors((previous) => {
      const next = { ...previous };
      delete next[name];
      return next;
    });
    if (submitError) {
      setSubmitError('');
    }
    if (successMessage) {
      setSuccessMessage('');
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (submittingRef.current) {
      return;
    }

    const validationErrors = validateLogin(values);
    setErrors(validationErrors);
    setSubmitError('');
    setSuccessMessage('');

    if (Object.keys(validationErrors).length > 0) {
      const firstInvalidField = FIELD_ORDER.find((field) => validationErrors[field]);
      if (firstInvalidField) {
        document.getElementById(firstInvalidField)?.focus();
      }
      return;
    }

    submittingRef.current = true;
    setIsSubmitting(true);
    const attemptId = startLoginAttempt();
    pendingAttemptRef.current = attemptId;

    try {
      const loginResponse = await loginUser(values);
      if (!isMountedRef.current) {
        return;
      }
      if (login(loginResponse, attemptId)) {
        setValues((previous) => ({ ...previous, password: '' }));
        setSuccessMessage('You are now signed in.');
      } else {
        setSubmitError('The server returned an invalid session token. Please try again.');
      }
    } catch (error) {
      if (!isMountedRef.current) {
        return;
      }
      setSubmitError(getLoginErrorMessage(error));
    } finally {
      submittingRef.current = false;
      if (pendingAttemptRef.current === attemptId) {
        pendingAttemptRef.current = null;
      }
      if (isMountedRef.current) {
        setIsSubmitting(false);
      }
    }
  };

  return (
    <main className="container py-5">
      <div className="row justify-content-center">
        <div className="col-12 col-md-9 col-lg-7 col-xl-6">
          <div className="p-4 bg-white rounded-3 shadow-sm">
            <h1 className="h3 mb-2">Sign in to your account</h1>
            <p className="text-muted mb-4">
              Use your registered email address or phone number and your password.
            </p>

            {successMessage && (
              <div className="mb-3">
                <Alert variant="success" title="Login successful">
                  {successMessage}
                </Alert>
              </div>
            )}

            {submitError && (
              <div className="mb-3">
                <Alert variant="error" title="Login failed">
                  {submitError}
                </Alert>
              </div>
            )}

            <form onSubmit={handleSubmit} noValidate>
              <FormField
                id="emailOrPhone"
                label="Email or phone"
                required
                error={errors.emailOrPhone}
                helperText="Use the email address or phone number from your registration."
              >
                <Input
                  name="emailOrPhone"
                  type="text"
                  placeholder="jane@example.com or +1 (555) 123-4567"
                  value={values.emailOrPhone}
                  onChange={handleChange}
                  autoComplete="username"
                  disabled={isSubmitting}
                />
              </FormField>

              <FormField id="password" label="Password" required error={errors.password}>
                <PasswordInput
                  name="password"
                  placeholder="Enter your password"
                  value={values.password}
                  onChange={handleChange}
                  autoComplete="current-password"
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
                Sign in
              </Button>

              {isSubmitting && (
                <div className="d-flex justify-content-center mt-3">
                  <Loading size="sm" text="Signing in..." />
                </div>
              )}
            </form>

            <p className="text-center text-muted mt-4 mb-0">
              Don&apos;t have an account?{' '}
              <Link to="/register">Register</Link>
            </p>
          </div>
        </div>
      </div>
    </main>
  );
}
