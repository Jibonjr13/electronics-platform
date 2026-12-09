
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export default function TermsOfServicePage() {
  return (
    <div className="min-h-screen bg-gray-50 px-4 py-10 dark:bg-gray-950 sm:py-14">
      <article className="mx-auto max-w-4xl rounded-2xl border border-gray-200 bg-white p-6 shadow-sm dark:border-gray-800 dark:bg-gray-900 sm:p-10">
        <Link
          to="/"
          className="mb-8 inline-flex items-center gap-2 text-sm font-medium text-brand-orange hover:underline"
        >
          <ArrowLeft size={16} />
          Back to Home
        </Link>

        <h1 className="text-3xl font-bold text-gray-900 dark:text-white sm:text-4xl">
          Terms of Service
        </h1>

        <p className="mt-3 text-sm text-gray-500 dark:text-gray-400">
          Last updated: December 4, 2026
        </p>

        <div className="mt-8 space-y-8 text-sm leading-7 text-gray-600 dark:text-gray-300">
          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              1. Introduction
            </h2>
            <p>
              Welcome to Electronics Platform. These Terms of Service govern
              your access to and use of our website, services, and shopping
              features. By accessing or using the platform, you agree to
              these terms. If you do not agree, please do not use our
              services.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              2. Eligibility and Account
            </h2>
            <ul className="list-disc space-y-2 pl-5">
              <li>
                You may browse, search, and view publicly available products
                without creating an account.
              </li>
              <li>
                You must sign in to your account to place an order or
                complete checkout.
              </li>
              <li>
                You are responsible for providing accurate account
                information and keeping your login credentials secure.
              </li>
              <li>
                You must notify us through our available support channels
                if you believe your account has been accessed without
                authorization.
              </li>
            </ul>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              3. Products and Information
            </h2>
            <p>
              We make reasonable efforts to display product descriptions,
              images, specifications, prices, and availability accurately.
              However, product information may contain errors or may change
              over time. Product images are illustrative and may differ
              slightly from the actual product.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              4. Orders and Pricing
            </h2>
            <ul className="list-disc space-y-2 pl-5">
              <li>
                Product prices and availability may change without prior
                notice.
              </li>
              <li>
                Placing an order constitutes a purchase request. An order
                may be subject to verification and acceptance.
              </li>
              <li>
                We reserve the right to correct pricing or product
                information errors and to cancel orders affected by
                significant errors, subject to applicable law.
              </li>
              <li>
                Any applicable delivery charges, taxes, or additional costs
                should be presented during checkout.
              </li>
            </ul>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              5. Payments, Delivery and Returns
            </h2>
            <p>
              Available payment methods, delivery conditions, cancellation
              rules, return eligibility, refund procedures, and warranty
              conditions are governed by the applicable information
              presented on the platform at the time of purchase and by
              applicable law.
            </p>
            <p className="mt-2">
              Please review the relevant order and product information
              before completing a purchase.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              6. Acceptable Use
            </h2>
            <p>You agree not to:</p>
            <ul className="mt-2 list-disc space-y-2 pl-5">
              <li>Use the platform for unlawful or fraudulent activities.</li>
              <li>Attempt to gain unauthorized access to accounts or systems.</li>
              <li>Interfere with the security or operation of the platform.</li>
              <li>Submit misleading, abusive, or harmful content.</li>
              <li>Abuse promotions, discounts, or platform features.</li>
            </ul>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              7. Intellectual Property
            </h2>
            <p>
              The platform's original content, branding, design, text, and
              other materials are protected by applicable intellectual
              property laws. You may not reproduce, distribute, or use
              protected materials without appropriate permission.
            </p>
            <p className="mt-2">
              Product names, trademarks, and logos may belong to their
              respective owners.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              8. Account Suspension and Termination
            </h2>
            <p>
              We may restrict, suspend, or terminate access where reasonably
              necessary to protect the platform, users, or comply with
              applicable law. Account deactivation and deletion requests
              are handled according to the available account features and
              applicable legal requirements.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              9. Limitation of Liability
            </h2>
            <p>
              To the extent permitted by applicable law, Electronics
              Platform will not be liable for indirect or consequential
              losses arising from the use of the platform. Nothing in
              these terms excludes liability that cannot legally be
              excluded.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              10. Changes to These Terms
            </h2>
            <p>
              We may update these Terms of Service from time to time.
              Updated terms will be published on this page with a revised
              update date. Continued use of the platform after an update
              means you acknowledge the updated terms, subject to
              applicable law.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              11. Contact
            </h2>
            <p>
              If you have questions about these terms, please contact us
              through the official support channels provided on the
              Electronics Platform.
            </p>
          </section>

          <div className="border-t border-gray-200 pt-5 dark:border-gray-700">
            <Link
              to="/privacy"
              className="font-medium text-brand-orange hover:underline"
            >
              Read our Privacy Policy
            </Link>
          </div>
        </div>
      </article>
    </div>
  );
}
