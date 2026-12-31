export default function Button({
  variant = 'primary',
  size = 'md',
  type = 'button',
  disabled = false,
  loading = false,
  className = '',
  children,
  ...props
}) {
  const isDisabled = disabled || loading;
  const classes = ['cms-btn', `cms-btn--${variant}`, `cms-btn--${size}`, className]
    .filter(Boolean)
    .join(' ');

  return (
    <button
      type={type}
      className={classes}
      disabled={isDisabled}
      aria-busy={loading || undefined}
      {...props}
    >
      {loading && <span className="cms-btn__spinner" aria-hidden="true" />}
      {children}
    </button>
  );
}
