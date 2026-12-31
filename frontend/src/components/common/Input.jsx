import { useId } from 'react';

export default function Input({
  id,
  label,
  type = 'text',
  invalid = false,
  error = '',
  helperText = '',
  required = false,
  className = '',
  'aria-describedby': ariaDescribedBy,
  ...props
}) {
  const generatedId = useId();
  const inputId = id || generatedId;
  const isInvalid = invalid || Boolean(error);
  const errorId = `${inputId}-error`;
  const helperId = `${inputId}-helper`;
  const describedBy =
    [ariaDescribedBy, error ? errorId : helperText ? helperId : null]
      .filter(Boolean)
      .join(' ') || undefined;
  const inputClasses = ['cms-input', isInvalid ? 'cms-input--invalid' : '', className]
    .filter(Boolean)
    .join(' ');

  const control = (
    <input
      id={inputId}
      type={type}
      className={inputClasses}
      required={required}
      aria-invalid={isInvalid || undefined}
      aria-describedby={describedBy}
      {...props}
    />
  );

  if (!label && !helperText && !error) {
    return control;
  }

  return (
    <div className="cms-form-field">
      {label && (
        <label className="cms-label" htmlFor={inputId}>
          {label}
          {required && (
            <span className="cms-required" aria-hidden="true">
              {' *'}
            </span>
          )}
        </label>
      )}
      {control}
      {error ? (
        <p className="cms-error-text" id={errorId} role="alert">
          {error}
        </p>
      ) : helperText ? (
        <p className="cms-helper-text" id={helperId}>
          {helperText}
        </p>
      ) : null}
    </div>
  );
}
