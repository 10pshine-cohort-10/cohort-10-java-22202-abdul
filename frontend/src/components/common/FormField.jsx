import { cloneElement, isValidElement, useId } from 'react';

export default function FormField({
  id,
  label,
  required = false,
  helperText = '',
  error = '',
  className = '',
  children,
}) {
  const generatedId = useId();
  const fieldId = id || generatedId;
  const controlId =
    isValidElement(children) && children.props.id ? children.props.id : fieldId;
  const errorId = `${controlId}-error`;
  const helperId = `${controlId}-helper`;
  const describedBy = error ? errorId : helperText ? helperId : undefined;

  let control = children;
  if (isValidElement(children)) {
    const childDescribedBy = children.props['aria-describedby'];
    control = cloneElement(children, {
      id: controlId,
      invalid: Boolean(error) || children.props.invalid,
      required: required || children.props.required,
      'aria-describedby': [childDescribedBy, describedBy]
        .filter(Boolean)
        .join(' ') || undefined,
    });
  }

  const classes = ['cms-form-field', className].filter(Boolean).join(' ');

  return (
    <div className={classes}>
      {label && (
        <label className="cms-label" htmlFor={controlId}>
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
