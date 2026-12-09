
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export default function PrivacyPolicyPage() {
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
          Privacy Policy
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
              Your privacy matters to us. This Privacy Policy explains how
              Electronics Platform may collect, use, store, and protect
              information when you access our website or use our services.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              2. Information We May Collect
            </h2>
            <p>Depending on how you use the platform, information may include:</p>
            <ul className="mt-2 list-disc space-y-2 pl-5">
              <li>
                Account information, such as your name, email address,
                and phone number.
              </li>
              <li>
                Order and transaction-related information, such as purchased
                products, order status, and delivery details.
              </li>
              <li>
                Shopping activity, such as cart items, wishlist items,
                and product interactions.
              </li>
              <li>
                Communication information, such as messages or support
                requests you submit.
              </li>
              <li>
                Technical information, such as browser type, device
                information, and security-related logs.
              </li>
            </ul>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              3. How We May Use Information
            </h2>
            <p>Information may be used to:</p>
            <ul className="mt-2 list-disc space-y-2 pl-5">
              <li>Create and manage customer accounts.</li>
              <li>Process orders and provide shopping services.</li>
              <li>Manage carts, wishlists, and customer preferences.</li>
              <li>Send essential account, security, and order notifications.</li>
              <li>Respond to customer support requests.</li>
              <li>Improve platform performance, reliability, and security.</li>
              <li>Detect, prevent, and investigate fraudulent or abusive activity.</li>
              <li>Meet applicable legal obligations.</li>
            </ul>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              4. Cookies and Similar Technologies
            </h2>
            <p>
              The platform may use cookies or similar technologies to
              support essential website functionality, maintain sessions,
              remember preferences, and improve the user experience.
              You can manage cookies through your browser settings.
              Disabling certain cookies may affect some platform features.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              5. Sharing of Information
            </h2>
            <p>
              We do not sell your personal information. Information may be
              shared only when reasonably necessary, such as:
            </p>
            <ul className="mt-2 list-disc space-y-2 pl-5">
              <li>
                With service providers involved in operating the platform,
                processing payments, or delivering orders, where applicable.
              </li>
              <li>
                With authorized personnel who need the information to
                perform their responsibilities.
              </li>
              <li>
                When required by law or a valid legal process.
              </li>
              <li>
                When necessary to protect the rights, security, and safety
                of the platform, users, or others.
              </li>
            </ul>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              6. Data Security
            </h2>
            <p>
              We aim to protect information using appropriate technical
              and organizational safeguards. However, no internet
              transmission or electronic storage method can be guaranteed
              to be completely secure.
            </p>
            <p className="mt-2">
              You should also protect your account credentials and avoid
              sharing your password with others.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              7. Data Retention
            </h2>
            <p>
              Information may be retained for as long as necessary to
              provide services, maintain business records, resolve
              disputes, protect platform security, and comply with legal
              obligations. Retention periods may vary depending on the
              type of information and applicable requirements.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              8. Your Privacy Choices
            </h2>
            <p>
              Depending on applicable law and available platform features,
              you may be able to:
            </p>
            <ul className="mt-2 list-disc space-y-2 pl-5">
              <li>Review and update your account information.</li>
              <li>Manage available notification preferences.</li>
              <li>Request account deactivation or deletion.</li>
              <li>Ask questions about how your information is handled.</li>
            </ul>
            <p className="mt-2">
              Some information may need to be retained where required by
              law or for legitimate operational and security purposes.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              9. Third-Party Services
            </h2>
            <p>
              Some platform features may rely on third-party services.
              Those services may process information under their own
              privacy policies and terms. We encourage you to review
              their policies when using such services.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              10. Children's Privacy
            </h2>
            <p>
              Our platform is not intended to knowingly collect personal
              information from children in violation of applicable law.
              If you believe a child has provided personal information
              improperly, please contact us through our official support
              channels.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              11. Changes to This Policy
            </h2>
            <p>
              We may update this Privacy Policy when our practices or
              legal requirements change. Any revised version will be
              published on this page with an updated date.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              12. Marketplace Messages
            </h2>
            <p>
              Messages and photos you send through Marketplace chat are stored
              on our servers so they can be delivered to the other person and
              shown in your conversation history. They are protected in
              transit and photos are only available to the two people in the
              conversation, but they are not end-to-end encrypted. Authorised
              administrators may review messages only when a report is
              submitted, to investigate fraud or abuse, or when required by
              law. Messages you unsend are removed for both people, and
              unsent photos are deleted from our storage. Never share
              passwords, OTP codes or PINs in chat.
            </p>
          </section>

          <section>
            <h2 className="mb-2 text-lg font-semibold text-gray-900 dark:text-white">
              13. Contact Us
            </h2>
            <p>
              If you have questions or requests regarding this Privacy
              Policy or your personal information, please contact us
              through the official support channels provided on the
              Electronics Platform.
            </p>
          </section>

          <div className="border-t border-gray-200 pt-5 dark:border-gray-700">
            <Link
              to="/terms"
              className="font-medium text-brand-orange hover:underline"
            >
              Read our Terms of Service
            </Link>
          </div>
        </div>
      </article>
    </div>
  );
}
