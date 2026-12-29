import { useState } from 'react';

export default function Alert({
  variant = 'info',
  title = '',
  dismissible = false,
  onDismiss,
  className = '',
  children,
}) {
  const [dismissed, setDismissed] = useState(false);

  if (dismissed) {
    return null;
  }

  const role = variant === 'error' || variant === 'warning' ? 'alert' : 'status';
  const classes = ['cms-alert', `cms-alert--${variant}`, className]
    .filter(Boolean)
    .join(' ');

  const handleDismiss = () => {
    setDismissed(true);
    onDismiss?.();
  };

  return (
    <div className={classes} role={role}>
      <div className="cms-alert__body">
        {title && <strong className="cms-alert__title">{title}</strong>}
        <div className="cms-alert__content">{children}</div>
      </div>
      {dismissible && (
        <button
          type="button"
          className="cms-alert__close"
          aria-label="Dismiss alert"
          onClick={handleDismiss}
        >
          {'\u00D7'}
        </button>
      )}
    </div>
  );
}
