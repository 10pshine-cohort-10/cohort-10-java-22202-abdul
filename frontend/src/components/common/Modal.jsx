import { useEffect, useId, useRef } from 'react';
import { createPortal } from 'react-dom';

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'button',
  'textarea',
  'input',
  'select',
  '[tabindex]',
].join(', ');

function isFocusableElement(element) {
  if (!element) {
    return false;
  }
  if (element.disabled || element.matches?.(':disabled')) {
    return false;
  }
  if (element.type === 'hidden') {
    return false;
  }
  if (element.hidden || element.hasAttribute?.('hidden') || element.closest?.('[hidden]')) {
    return false;
  }
  if (typeof element.tabIndex !== 'number' || element.tabIndex < 0) {
    return false;
  }
  if (typeof element.getClientRects === 'function' && element.getClientRects().length === 0) {
    return false;
  }
  const view =
    element.ownerDocument?.defaultView ?? (typeof window !== 'undefined' ? window : null);
  const style = view?.getComputedStyle?.(element);
  if (
    style &&
    (style.display === 'none' || style.visibility === 'hidden' || style.visibility === 'collapse')
  ) {
    return false;
  }
  return true;
}

export function getFocusableElements(container) {
  if (!container) {
    return [];
  }
  return Array.from(container.querySelectorAll(FOCUSABLE_SELECTOR)).filter(isFocusableElement);
}

export function getFocusTrapTarget({ focusableElements, activeElement, dialogElement, shiftKey }) {
  if (focusableElements.length === 0) {
    return dialogElement ?? null;
  }

  const first = focusableElements[0];
  const last = focusableElements[focusableElements.length - 1];

  if (shiftKey) {
    if (activeElement === first || activeElement === dialogElement) {
      return last;
    }
    return null;
  }

  if (activeElement === last) {
    return first;
  }
  return null;
}

export default function Modal({
  isOpen = false,
  onClose,
  title,
  footer,
  size = 'md',
  closeOnEscape = true,
  closeOnBackdrop = true,
  className = '',
  children,
}) {
  const titleId = useId();
  const dialogRef = useRef(null);
  const onCloseRef = useRef(onClose);

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  useEffect(() => {
    if (!isOpen) {
      return undefined;
    }

    const previouslyFocused = document.activeElement;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    dialogRef.current?.focus();

    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && closeOnEscape) {
        event.stopPropagation();
        onCloseRef.current?.();
        return;
      }

      if (event.key !== 'Tab') {
        return;
      }

      const focusable = getFocusableElements(dialogRef.current);
      const target = getFocusTrapTarget({
        focusableElements: focusable,
        activeElement: document.activeElement,
        dialogElement: dialogRef.current,
        shiftKey: event.shiftKey,
      });
      if (target) {
        event.preventDefault();
        target.focus?.();
      }
    };

    document.addEventListener('keydown', handleKeyDown);

    return () => {
      document.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = previousOverflow;
      if (previouslyFocused instanceof HTMLElement) {
        previouslyFocused.focus();
      }
    };
  }, [isOpen, closeOnEscape]);

  if (!isOpen) {
    return null;
  }

  const handleBackdropMouseDown = (event) => {
    if (closeOnBackdrop && event.target === event.currentTarget) {
      onClose?.();
    }
  };

  const classes = ['cms-modal', `cms-modal--${size}`, className]
    .filter(Boolean)
    .join(' ');

  return createPortal(
    <div className="cms-modal-backdrop" onMouseDown={handleBackdropMouseDown}>
      <div
        ref={dialogRef}
        className={classes}
        role="dialog"
        aria-modal="true"
        aria-labelledby={title ? titleId : undefined}
        aria-label={title ? undefined : 'Dialog'}
        tabIndex={-1}
      >
        <div className="cms-modal__header">
          {title && (
            <h2 id={titleId} className="cms-modal__title">
              {title}
            </h2>
          )}
          <button
            type="button"
            className="cms-modal__close"
            aria-label="Close dialog"
            onClick={onClose}
          >
            {'\u00D7'}
          </button>
        </div>
        <div className="cms-modal__body">{children}</div>
        {footer != null && <div className="cms-modal__footer">{footer}</div>}
      </div>
    </div>,
    document.body,
  );
}
