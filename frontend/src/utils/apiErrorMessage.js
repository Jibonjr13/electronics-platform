const STATUS_MESSAGES = {
  400: 'Some information is invalid. Please review your entries and try again.',
  401: 'Your session may have expired. Please sign in again.',
  403: 'You do not have permission to perform this action.',
  404: 'The requested information could not be found.',
  409: 'This action conflicts with the current state. Refresh the page and try again.',
  413: 'The selected file is too large.',
  415: 'This file type is not supported.',
  422: 'Some information could not be processed. Please review your entries.',
  429: 'Too many attempts. Please wait a moment and try again.',
  500: 'Something went wrong on our side. Please try again later.',
  502: 'The service is temporarily unavailable. Please try again shortly.',
  503: 'The service is temporarily unavailable. Please try again shortly.',
  504: 'The request took too long. Please try again.',
};

function firstUsefulValue(value) {
  if (typeof value === 'string' && value.trim()) return value.trim();
  if (Array.isArray(value)) {
    const messages = value.map(firstUsefulValue).filter(Boolean);
    return messages.length ? messages.join(' ') : '';
  }
  return '';
}

export function getApiErrorMessage(error, fallback = 'We could not complete that action. Please try again.') {
  const data = error?.response?.data;

  const directMessage =
    firstUsefulValue(data?.userMessage) ||
    firstUsefulValue(data?.message) ||
    firstUsefulValue(data?.detail) ||
    firstUsefulValue(data?.title);

  if (directMessage) return directMessage;

  if (data?.error) {
    const errorMessage = firstUsefulValue(data.error);
    if (errorMessage) return errorMessage;
  }

  if (data?.errors && typeof data.errors === 'object') {
    const collectMessages = (value) => {
      if (typeof value === 'string') return value.trim() ? [value.trim()] : [];
      if (Array.isArray(value)) return value.flatMap(collectMessages);
      if (value && typeof value === 'object') {
        return Object.values(value).flatMap(collectMessages);
      }
      return [];
    };

    const validationMessages = collectMessages(data.errors);
    if (validationMessages.length) return [...new Set(validationMessages)].join(' ');
  }

  const status = error?.response?.status;
  if (status && STATUS_MESSAGES[status]) return STATUS_MESSAGES[status];

  if (error?.code === 'ECONNABORTED') {
    return 'The request took too long. Check your connection and try again.';
  }

  if (!error?.response && error?.request) {
    return 'Unable to reach the server. Check your internet connection and try again.';
  }

  return fallback;
}
