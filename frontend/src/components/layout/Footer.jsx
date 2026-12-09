
import {
  Globe,
  Camera,
  Video,
  Mail,
  Phone,
  MapPin,
  Truck,
  ShieldCheck,
  Headphones,
} from 'lucide-react';

import { Link } from 'react-router-dom';

const CURRENT_YEAR = new Date().getFullYear();

function Footer() {
  return (
    <footer className="mt-16 bg-[#F1F5F9] pb-24 text-slate-900 dark:bg-[#263449] dark:text-white md:pb-0">
      {/* Service Highlights */}
      <div
        id="services"
        className="mx-auto grid max-w-360 gap-7 border-b border-slate-300 px-5 py-9 dark:border-white/10 sm:grid-cols-3 sm:px-8 lg:px-10"
      >
        <div className="flex items-center gap-4">
          <Truck size={27} className="shrink-0 text-brand-orange" />

          <div>
            <h3 className="text-sm font-semibold">
              Reliable Delivery
            </h3>

            <p className="mt-1 text-xs text-slate-600 dark:text-white/60">
              Delivery options at checkout
            </p>
          </div>
        </div>

        <div className="flex items-center gap-4">
          <ShieldCheck
            size={27}
            className="shrink-0 text-brand-orange"
          />

          <div>
            <h3 className="text-sm font-semibold">
              Secure Payments
            </h3>

            <p className="mt-1 text-xs text-slate-600 dark:text-white/60">
              Secure online payment options
            </p>
          </div>
        </div>

        <div className="flex items-center gap-4">
          <Headphones
            size={27}
            className="shrink-0 text-brand-orange"
          />

          <div>
            <h3 className="text-sm font-semibold">
              Customer Support
            </h3>

            <p className="mt-1 text-xs text-slate-600 dark:text-white/60">
              We're here to help
            </p>
          </div>
        </div>
      </div>

      {/* Main Footer Content */}
      <div className="mx-auto grid max-w-360 gap-10 px-5 py-12 sm:grid-cols-2 sm:px-8 lg:grid-cols-4 lg:px-10">
        {/* Brand Information */}
        <div>
          <Link
            to="/"
            className="text-2xl font-black tracking-tight"
          >
            ELNIKOLA<span className="text-brand-orange">.</span>
          </Link>

          <p className="mt-4 max-w-xs text-sm leading-7 text-slate-600 dark:text-white/60">
            Discover technology for work, creativity and everyday life.
            Find the right products for your needs.
          </p>

          <div className="mt-5 flex items-center gap-4">
            <a
              href="#facebook"
              aria-label="Facebook"
              className="text-slate-700 transition-colors hover:text-brand-orange dark:text-white/70"
            >
              <Globe size={19} />
            </a>

            <a
              href="#instagram"
              aria-label="Instagram"
              className="text-slate-700 transition-colors hover:text-brand-orange dark:text-white/70"
            >
              <Camera size={19} />
            </a>

            <a
              href="#youtube"
              aria-label="YouTube"
              className="text-slate-700 transition-colors hover:text-brand-orange dark:text-white/70"
            >
              <Video size={18} />
            </a>
          </div>
        </div>

        {/* Shop Links */}
        <div>
          <h3 className="mb-5 text-sm font-bold">
            Shop
          </h3>

          <ul className="space-y-3 text-sm text-slate-600 dark:text-white/60">
            <li>
              <a href="/#categories" className="hover:text-brand-orange">
                Categories
              </a>
            </li>

            <li>
              <a href="/#products" className="hover:text-brand-orange">
                All Products
              </a>
            </li>

            <li>
              <a href="/#brands" className="hover:text-brand-orange">
                Popular Brands
              </a>
            </li>

            <li>
              <Link to="/wishlist" className="hover:text-brand-orange">
                Wishlist
              </Link>
            </li>

            <li>
              <Link to="/cart" className="hover:text-brand-orange">
                Shopping Cart
              </Link>
            </li>
          </ul>
        </div>

        {/* Customer Service Links */}
        <div>
          <h3 className="mb-5 text-sm font-bold">
            Customer Service
          </h3>

          <ul className="space-y-3 text-sm text-slate-600 dark:text-white/60">
            <li>
              <Link to="/account" className="hover:text-brand-orange">
                My Account
              </Link>
            </li>

            <li>
              <Link
                to="/account/addresses"
                className="hover:text-brand-orange"
              >
                My Addresses
              </Link>
            </li>

            <li>
              <Link
                to="/account/orders"
                className="hover:text-brand-orange"
              >
                My Orders
              </Link>
            </li>

            <li>
              <Link
                to="/account/reviews"
                className="hover:text-brand-orange"
              >
                My Reviews
              </Link>
            </li>
          </ul>
        </div>

        {/* Contact Information */}
        <div>
          <h3 className="mb-5 text-sm font-bold">
            Get in Touch
          </h3>

          <ul className="space-y-4 text-sm text-slate-600 dark:text-white/60">
            <li className="flex items-start gap-3">
              <MapPin
                size={18}
                className="mt-0.5 shrink-0 text-brand-orange"
              />

              <span>Bangladesh</span>
            </li>

            <li className="flex items-center gap-3">
              <Phone
                size={18}
                className="shrink-0 text-brand-orange"
              />

              <span>Contact information coming soon</span>
            </li>

            <li className="flex items-center gap-3">
              <Mail
                size={18}
                className="shrink-0 text-brand-orange"
              />

              <span>Support information coming soon</span>
            </li>
          </ul>
        </div>
      </div>

      {/* Copyright and Legal Links */}
      <div className="border-t border-slate-300 dark:border-white/10">
        <div className="mx-auto flex max-w-360 flex-col gap-3 px-5 py-5 text-xs text-slate-500 dark:text-white/50 sm:flex-row sm:items-center sm:justify-between sm:px-8 lg:px-10">
          <p>
            © {CURRENT_YEAR} ELNIKOLA. All rights reserved.
          </p>

          <nav
            aria-label="Legal links"
            className="flex items-center gap-5"
          >
            <Link
              to="/terms"
              className="transition-colors hover:text-brand-orange"
            >
              Terms of Service
            </Link>

            <Link
              to="/privacy"
              className="transition-colors hover:text-brand-orange"
            >
              Privacy Policy
            </Link>
          </nav>
        </div>
      </div>
    </footer>
  );
}

export default Footer;
