export default function Loading({ text = '', size = 'md', className = '' }) {
  const classes = ['cms-loading', `cms-loading--${size}`, className]
    .filter(Boolean)
    .join(' ');

  return (
    <div className={classes} role="status" aria-live="polite">
      <span className="cms-spinner" aria-hidden="true" />
      {text ? (
        <span className="cms-loading__text">{text}</span>
      ) : (
        <span className="visually-hidden">Loading...</span>
      )}
    </div>
  );
}
