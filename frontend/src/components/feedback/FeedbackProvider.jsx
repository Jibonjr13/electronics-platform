import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Info,
  ShieldAlert,
  X,
} from 'lucide-react';

const FeedbackContext = createContext(null);

const toastStyles = {
  success: {
    icon: CheckCircle2,
    iconClass: 'text-emerald-600',
    borderClass: 'border-emerald-200',
  },
  error: {
    icon: AlertCircle,
    iconClass: 'text-red-600',
    borderClass: 'border-red-200',
  },
  info: {
    icon: Info,
    iconClass: 'text-blue-600',
    borderClass: 'border-blue-200',
  },
};

function ToastItem({ item, onDismiss }) {
  const style = toastStyles[item.type] || toastStyles.info;
  const Icon = style.icon;

  useEffect(() => {
    const timeout = window.setTimeout(
      () => onDismiss(item.id),
      item.duration,
    );
    return () => window.clearTimeout(timeout);
  }, [item.id, item.duration, onDismiss]);

  return (
    <div
      role={item.type === 'error' ? 'alert' : 'status'}
      aria-live={item.type === 'error' ? 'assertive' : 'polite'}
      className={`pointer-events-auto flex w-full items-start gap-3 rounded-xl border bg-white px-4 py-3 shadow-lg dark:bg-brand-surface dark:text-brand-text ${style.borderClass}`}
    >
      <Icon size={19} className={`mt-0.5 shrink-0 ${style.iconClass}`} />
      <p className="min-w-0 flex-1 text-sm leading-5 text-slate-800 dark:text-brand-text">
        {item.message}
      </p>
      <button
        type="button"
        onClick={() => onDismiss(item.id)}
        aria-label="Dismiss notification"
        className="rounded-md p-1 text-slate-400 transition hover:bg-slate-100 hover:text-slate-700 dark:hover:bg-slate-700 dark:hover:text-white"
      >
        <X size={16} />
      </button>
    </div>
  );
}

function DialogHost({ dialog, onResolve }) {
  const [inputValue, setInputValue] = useState('');
  const inputRef = useRef(null);

  useEffect(() => {
    setInputValue(dialog?.defaultValue ?? '');
    if (dialog?.type === 'prompt') {
      requestAnimationFrame(() => inputRef.current?.focus());
    }
  }, [dialog]);

  useEffect(() => {
    if (!dialog) return undefined;

    const onKeyDown = (event) => {
      if (event.key === 'Escape' && dialog.dismissible !== false) {
        onResolve(null);
      }
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [dialog, onResolve]);

  if (!dialog) return null;

  const isPrompt = dialog.type === 'prompt';
  const Icon = dialog.destructive ? ShieldAlert : Info;

  const submit = (event) => {
    event.preventDefault();
    if (isPrompt) {
      const value = dialog.inputType === 'password'
        ? inputValue
        : inputValue.trim();
      const isEmpty = dialog.inputType === 'password'
        ? inputValue.length === 0
        : !inputValue.trim();
      if (dialog.required && isEmpty) return;
      onResolve(value);
    } else {
      onResolve(true);
    }
  };

  return (
    <div
      className="fixed inset-0 z-[120] flex items-center justify-center bg-slate-950/45 p-4 backdrop-blur-[2px]"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && dialog.dismissible !== false) {
          onResolve(null);
        }
      }}
    >
      <form
        onSubmit={submit}
        role="dialog"
        aria-modal="true"
        aria-labelledby="feedback-dialog-title"
        className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-5 shadow-2xl dark:border-brand-border dark:bg-brand-surface sm:p-6"
      >
        <div className="flex items-start gap-3">
          <span className={`grid h-10 w-10 shrink-0 place-items-center rounded-full ${dialog.destructive ? 'bg-red-50 text-red-600' : 'bg-blue-50 text-blue-600'}`}>
            <Icon size={20} />
          </span>
          <div className="min-w-0 flex-1">
            <h2 id="feedback-dialog-title" className="text-base font-bold text-slate-900 dark:text-brand-text">
              {dialog.title}
            </h2>
            {dialog.message && (
              <p className="mt-2 whitespace-pre-line text-sm leading-6 text-slate-600 dark:text-brand-muted">
                {dialog.message}
              </p>
            )}
          </div>
          {dialog.dismissible !== false && (
            <button
              type="button"
              onClick={() => onResolve(null)}
              aria-label="Close dialog"
              className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
            >
              <X size={18} />
            </button>
          )}
        </div>

        {isPrompt && (
          <div className="mt-5">
            {dialog.label && (
              <label htmlFor="feedback-dialog-input" className="mb-1.5 block text-sm font-medium text-slate-700 dark:text-brand-text">
                {dialog.label}
              </label>
            )}
            <input
              ref={inputRef}
              id="feedback-dialog-input"
              type={dialog.inputType || 'text'}
              value={inputValue}
              onChange={(event) => setInputValue(event.target.value)}
              placeholder={dialog.placeholder}
              autoComplete={dialog.inputType === 'password' ? 'current-password' : 'off'}
              required={dialog.required}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-sm text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-blue-500 focus:ring-2 focus:ring-blue-100 dark:border-brand-border dark:bg-brand-background dark:text-brand-text"
            />
          </div>
        )}

        <div className="mt-6 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
          {dialog.dismissible !== false && (
            <button
              type="button"
              onClick={() => onResolve(null)}
              className="rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 dark:border-brand-border dark:text-brand-text dark:hover:bg-slate-700"
            >
              {dialog.cancelLabel || 'Cancel'}
            </button>
          )}
          <button
            type="submit"
            disabled={isPrompt && dialog.required && (dialog.inputType === 'password' ? inputValue.length === 0 : !inputValue.trim())}
            className={`inline-flex items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-sm font-semibold text-white transition disabled:cursor-not-allowed disabled:opacity-50 ${dialog.destructive ? 'bg-red-600 hover:bg-red-700' : 'bg-blue-600 hover:bg-blue-700'}`}
          >
            {dialog.confirmLabel || (isPrompt ? 'Continue' : 'Confirm')}
          </button>
        </div>
      </form>
    </div>
  );
}

export function FeedbackProvider({ children }) {
  const [toasts, setToasts] = useState([]);
  const [dialog, setDialog] = useState(null);
  const dialogResolver = useRef(null);
  const nextId = useRef(1);

  const dismissToast = useCallback((id) => {
    setToasts((current) => current.filter((item) => item.id !== id));
  }, []);

  const toast = useCallback((message, options = {}) => {
    const text = String(message ?? '').trim();
    if (!text) return;

    const type = ['success', 'error', 'info'].includes(options.type)
      ? options.type
      : 'info';

    setToasts((current) => {
      if (current.some((item) => item.message === text && item.type === type)) {
        return current;
      }

      const item = {
        id: nextId.current++,
        message: text,
        type,
        duration: Math.max(2000, Math.min(options.duration ?? 4000, 10000)),
      };

      return [...current.slice(-2), item];
    });
  }, []);

  const openDialog = useCallback((config) => {
    if (dialogResolver.current) {
      dialogResolver.current(null);
      dialogResolver.current = null;
    }

    return new Promise((resolve) => {
      dialogResolver.current = resolve;
      setDialog(config);
    });
  }, []);

  const resolveDialog = useCallback((value) => {
    const resolve = dialogResolver.current;
    dialogResolver.current = null;
    setDialog(null);
    resolve?.(value);
  }, []);

  const confirm = useCallback((options = {}) => {
    return openDialog({
      type: 'confirm',
      title: options.title || 'Please confirm',
      message: options.message || '',
      confirmLabel: options.confirmLabel || 'Continue',
      cancelLabel: options.cancelLabel || 'Cancel',
      destructive: Boolean(options.destructive),
      required: false,
    }).then(Boolean);
  }, [openDialog]);

  const prompt = useCallback((options = {}) => {
    return openDialog({
      type: 'prompt',
      title: options.title || 'Enter a value',
      message: options.message || '',
      label: options.label || '',
      placeholder: options.placeholder || '',
      defaultValue: options.defaultValue || '',
      inputType: options.inputType || 'text',
      confirmLabel: options.confirmLabel || 'Continue',
      cancelLabel: options.cancelLabel || 'Cancel',
      required: Boolean(options.required),
      destructive: Boolean(options.destructive),
    });
  }, [openDialog]);

  const value = useMemo(
    () => ({ toast, confirm, prompt }),
    [toast, confirm, prompt],
  );

  return (
    <FeedbackContext.Provider value={value}>
      {children}

      <div className="pointer-events-none fixed inset-x-0 top-4 z-[130] mx-auto flex w-full max-w-md flex-col gap-2 px-4 sm:right-5 sm:left-auto sm:mx-0 sm:px-0">
        {toasts.map((item) => (
          <ToastItem key={item.id} item={item} onDismiss={dismissToast} />
        ))}
      </div>

      <DialogHost dialog={dialog} onResolve={resolveDialog} />
    </FeedbackContext.Provider>
  );
}

export function useFeedback() {
  const context = useContext(FeedbackContext);
  if (!context) {
    throw new Error('useFeedback must be used inside FeedbackProvider.');
  }
  return context;
}
