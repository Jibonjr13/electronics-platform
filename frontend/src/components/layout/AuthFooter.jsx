
import { Link } from 'react-router-dom';

export default function AuthFooter() {
  return (
    <footer className="border-t border-gray-200 bg-white px-4 py-5 dark:border-gray-700 dark:bg-gray-900">
      <div className="mx-auto flex max-w-5xl flex-col items-center justify-between gap-3 text-center sm:flex-row">
        <p className="text-xs text-gray-500 dark:text-gray-400">
          © {new Date().getFullYear()} Electronics Platform. All rights reserved.
        </p>

        <nav
          aria-label="Legal links"
          className="flex items-center gap-5 text-xs font-medium"
        >
          <Link
            to="/terms"
            className="text-gray-600 transition-colors hover:text-brand-orange dark:text-gray-300 dark:hover:text-brand-orange"
          >
            Terms of Service
          </Link>

          <Link
            to="/privacy"
            className="text-gray-600 transition-colors hover:text-brand-orange dark:text-gray-300 dark:hover:text-brand-orange"
          >
            Privacy Policy
          </Link>
        </nav>
      </div>
    </footer>
  );
}
