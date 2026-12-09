import { Children, isValidElement, useEffect, useId, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { ChevronDown, Check } from 'lucide-react';

/**
 * Viewport-aware select replacement.
 *
 * Keeps the familiar native-select child API:
 * <CustomSelect value={value} onChange={eventHandler}>
 *   <option value="">Choose...</option>
 * </CustomSelect>
 *
 * onChange receives a select-like event: { target: { value, name } }.
 */
function getOptionLabel(children) {
  if (typeof children === 'string' || typeof children === 'number') {
    return String(children);
  }

  return Children.toArray(children)
    .map((child) => {
      if (typeof child === 'string' || typeof child === 'number') {
        return String(child);
      }

      if (isValidElement(child)) {
        return getOptionLabel(child.props.children);
      }

      return '';
    })
    .join('');
}

function CustomSelect({
  children,
  value,
  defaultValue,
  onChange,
  className = '',
  disabled = false,
  id,
  name,
  'aria-label': ariaLabel,
  'aria-labelledby': ariaLabelledBy,
  placeholder,
  size = 'md',
  placement = 'auto',
  maxMenuHeight = 280,
  minMenuWidth,
  menuClassName = '',
  required = false,
  autoComplete: _autoComplete,
  ...buttonProps
}) {
  const generatedId = useId();
  const listboxId = `${id || generatedId}-listbox`;
  const triggerRef = useRef(null);
  const menuRef = useRef(null);
  const optionRefs = useRef([]);
  const [isOpen, setIsOpen] = useState(false);
  const [menuPosition, setMenuPosition] = useState(null);
  const [activeIndex, setActiveIndex] = useState(0);
  const [internalValue, setInternalValue] = useState(defaultValue ?? '');

  const selectedValue = value !== undefined ? String(value ?? '') : String(internalValue ?? '');

  const options = useMemo(
    () =>
      Children.toArray(children)
        .filter((child) => isValidElement(child) && child.type === 'option')
        .map((child, index) => ({
          key: child.key ?? `${child.props.value ?? 'option'}-${index}`,
          value: String(child.props.value ?? getOptionLabel(child.props.children)),
          label: getOptionLabel(child.props.children),
          disabled: Boolean(child.props.disabled),
        })),
    [children],
  );

  const selectedOption = options.find((option) => option.value === selectedValue);
  const selectedLabel = selectedOption?.label ?? placeholder ?? 'Select an option';
  const triggerSizeClass =
    size === 'sm'
      ? 'min-h-8 py-1.5 text-xs'
      : size === 'lg'
        ? 'min-h-12 py-3 text-base'
        : 'min-h-10 py-2.5 text-sm';

  const closeMenu = () => {
    setIsOpen(false);
    setMenuPosition(null);
  };

  const updatePosition = () => {
    const trigger = triggerRef.current;
    if (!trigger || typeof window === 'undefined') return;

    const rect = trigger.getBoundingClientRect();
    const viewportWidth = document.documentElement.clientWidth;
    const viewportHeight = window.innerHeight;
    const edge = 8;
    const gap = 4;
    const availableBelow = Math.max(0, viewportHeight - rect.bottom - edge - gap);
    const availableAbove = Math.max(0, rect.top - edge - gap);
    const preferredHeight = Math.min(Number(maxMenuHeight) || 280, 420);
    const shouldOpenUp =
      placement === 'top' ||
      (placement === 'auto' &&
        availableBelow < Math.min(preferredHeight, 180) &&
        availableAbove > availableBelow);

    const availableHeight = shouldOpenUp ? availableAbove : availableBelow;
    const widthLimit = Math.max(120, viewportWidth - edge * 2);
    const desiredWidth = Math.max(rect.width, Number(minMenuWidth) || 0);
    const width = Math.min(desiredWidth, widthLimit);
    const left = Math.min(
      Math.max(edge, rect.left),
      Math.max(edge, viewportWidth - width - edge),
    );
    const height = Math.max(0, Math.min(preferredHeight, availableHeight));

    setMenuPosition({
      left,
      width,
      maxHeight: height,
      ...(shouldOpenUp
        ? { bottom: Math.max(edge, viewportHeight - rect.top + gap) }
        : { top: Math.min(viewportHeight - edge, rect.bottom + gap) }),
    });
  };

  useEffect(() => {
    if (!isOpen) return undefined;

    updatePosition();

    const handleOutsidePointer = (event) => {
      if (
        !triggerRef.current?.contains(event.target) &&
        !menuRef.current?.contains(event.target)
      ) {
        closeMenu();
      }
    };

    const handleEscape = (event) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        closeMenu();
        triggerRef.current?.focus();
      }
    };

    document.addEventListener('pointerdown', handleOutsidePointer);
    document.addEventListener('keydown', handleEscape);
    window.addEventListener('resize', updatePosition);
    window.addEventListener('scroll', updatePosition, true);

    return () => {
      document.removeEventListener('pointerdown', handleOutsidePointer);
      document.removeEventListener('keydown', handleEscape);
      window.removeEventListener('resize', updatePosition);
      window.removeEventListener('scroll', updatePosition, true);
    };
  }, [isOpen, maxMenuHeight, minMenuWidth, placement]);

  useEffect(() => {
    if (isOpen) {
      const selectedIndex = options.findIndex(
        (option) => option.value === selectedValue && !option.disabled,
      );
      const firstEnabledIndex = options.findIndex((option) => !option.disabled);
      setActiveIndex(selectedIndex >= 0 ? selectedIndex : Math.max(0, firstEnabledIndex));
      menuRef.current?.focus();
    }
  }, [isOpen]);

  const chooseOption = (option) => {
    if (!option || option.disabled) return;

    if (value === undefined) {
      setInternalValue(option.value);
    }

    onChange?.({
      target: {
        value: option.value,
        name: name ?? '',
      },
      currentTarget: {
        value: option.value,
        name: name ?? '',
      },
    });

    closeMenu();
    triggerRef.current?.focus();
  };

  const moveActive = (direction) => {
    if (!options.length) return;

    let next = activeIndex;
    for (let attempt = 0; attempt < options.length; attempt += 1) {
      next = (next + direction + options.length) % options.length;
      if (!options[next].disabled) {
        setActiveIndex(next);
        optionRefs.current[next]?.scrollIntoView({ block: 'nearest' });
        break;
      }
    }
  };

  const handleTriggerKeyDown = (event) => {
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (!isOpen) {
        setIsOpen(true);
      } else {
        moveActive(event.key === 'ArrowDown' ? 1 : -1);
      }
    } else if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      if (!isOpen) setIsOpen(true);
      else chooseOption(options[activeIndex]);
    }
  };

  const handleMenuKeyDown = (event) => {
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      moveActive(event.key === 'ArrowDown' ? 1 : -1);
    } else if (event.key === 'Home') {
      event.preventDefault();
      const index = options.findIndex((option) => !option.disabled);
      if (index >= 0) setActiveIndex(index);
    } else if (event.key === 'End') {
      event.preventDefault();
      for (let index = options.length - 1; index >= 0; index -= 1) {
        if (!options[index].disabled) {
          setActiveIndex(index);
          break;
        }
      }
    } else if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      chooseOption(options[activeIndex]);
    } else if (event.key === 'Tab') {
      closeMenu();
    }
  };

  return (
    <>
      <button
        {...buttonProps}
        ref={triggerRef}
        id={id}
        name={name}
        type="button"
        disabled={disabled}
        aria-label={ariaLabel}
        aria-labelledby={ariaLabelledBy}
        aria-haspopup="listbox"
        aria-expanded={isOpen}
        aria-required={required || undefined}
        aria-controls={listboxId}
        onClick={() => {
          if (isOpen) closeMenu();
          else setIsOpen(true);
        }}
        onKeyDown={handleTriggerKeyDown}
        className={`relative inline-flex w-full min-w-0 items-center justify-between gap-3 rounded-lg border border-brand-border bg-white px-3 pr-9 text-left text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15 disabled:cursor-not-allowed disabled:bg-brand-surface disabled:opacity-60 ${triggerSizeClass} ${className}`}
      >
        <span className={`min-w-0 flex-1 truncate ${!selectedOption && placeholder ? 'text-brand-muted' : ''}`}>
          {selectedLabel}
        </span>
        <ChevronDown
          aria-hidden="true"
          size={16}
          className={`pointer-events-none absolute right-3 shrink-0 transition-transform ${isOpen ? 'rotate-180' : ''}`}
        />
      </button>

      {isOpen &&
        typeof document !== 'undefined' &&
        createPortal(
          <div
            ref={menuRef}
            id={listboxId}
            role="listbox"
            aria-label={ariaLabel || ariaLabelledBy ? undefined : 'Select an option'}
            aria-activedescendant={`${listboxId}-option-${activeIndex}`}
            tabIndex={0}
            onKeyDown={handleMenuKeyDown}
            style={{
              position: 'fixed',
              zIndex: 10000,
              left: menuPosition?.left ?? 8,
              top: menuPosition?.top,
              bottom: menuPosition?.bottom,
              width: menuPosition?.width ?? 'min(calc(100vw - 16px), 320px)',
              maxHeight: menuPosition?.maxHeight ?? maxMenuHeight,
              visibility: menuPosition ? 'visible' : 'hidden',
            }}
            className={`overflow-y-auto overscroll-contain rounded-lg border border-brand-border bg-white py-1 shadow-2xl outline-none ${menuClassName}`}
          >
            {options.map((option, index) => {
              const isSelected = option.value === selectedValue;
              const isActive = index === activeIndex;

              return (
                <button
                  key={option.key}
                  ref={(node) => {
                    optionRefs.current[index] = node;
                  }}
                  id={`${listboxId}-option-${index}`}
                  type="button"
                  role="option"
                  aria-selected={isSelected}
                  disabled={option.disabled}
                  onMouseEnter={() => setActiveIndex(index)}
                  onClick={() => chooseOption(option)}
                  className={`flex min-h-10 w-full items-center justify-between gap-3 px-3 py-2.5 text-left text-sm transition-colors disabled:cursor-not-allowed disabled:opacity-40 ${
                    isSelected
                      ? 'bg-brand-surface font-semibold text-brand-orange'
                      : isActive
                        ? 'bg-brand-surface text-brand-dark'
                        : 'text-brand-dark hover:bg-brand-surface'
                  }`}
                >
                  <span className="min-w-0 wrap-break-word">{option.label}</span>
                  {isSelected && <Check size={15} className="shrink-0" aria-hidden="true" />}
                </button>
              );
            })}
          </div>,
          document.body,
        )}
      {name && (
        <input type="hidden" name={name} value={selectedValue} disabled={disabled} />
      )}
    </>
  );
}

export default CustomSelect;
