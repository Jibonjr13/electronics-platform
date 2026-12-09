
import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';

import {
  Search,
  ShoppingBag,
  Heart,
  Gift,
  UserRound,
  X,
  House,
  Grid2X2,
  Grid3X3,
  ChevronRight,
  Settings,
  Tag,
  Store,
  LogOut,
  Wrench,
  Bell,
} from 'lucide-react';

import { useAuth } from '../../context/useAuth';
import { useQuery, useQueryClient } from '@tanstack/react-query';

import { getCart } from '../../api/cartApi';
import { getWishlist } from '../../api/wishlistApi';
import NotificationBell from '../notifications/NotificationBell';


// Safely get the number of wishlist items.
function getWishlistItemCount(wishlist) {
  if (Array.isArray(wishlist)) {
    return wishlist.length;
  }

  if (Array.isArray(wishlist?.items)) {
    return wishlist.items.length;
  }

  if (Array.isArray(wishlist?.content)) {
    return wishlist.content.length;
  }

  return 0;
}


// Safely get the total cart quantity.
function getCartItemCount(cart) {
  if (typeof cart?.totalQuantity === 'number') {
    return cart.totalQuantity;
  }

  const items = Array.isArray(cart)
    ? cart
    : Array.isArray(cart?.items)
      ? cart.items
      : Array.isArray(cart?.cartItems)
        ? cart.cartItems
        : [];

  return items.reduce(
    (total, item) => total + (Number(item?.quantity) || 0),
    0
  );
}


function getInitials(name) {
  if (!name) return 'U';

  return name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('');
}


// Profile image with initials fallback.
function ProfileAvatar({
  user,
  size = 'size-9',
  textSize = 'text-sm',
}) {
  const initials = getInitials(user?.name);

  const profileImage = [
    user?.profileImageUrl,
    user?.avatarUrl,
    user?.profilePictureUrl,
    user?.photoUrl,
    user?.picture,
  ].find(
    (value) =>
      typeof value === 'string' && value.trim().length > 0
  );

  return (
    <span
      className={`relative inline-flex ${size} shrink-0 items-center justify-center overflow-hidden rounded-full bg-brand-orange font-bold text-white ${textSize}`}
    >
      <span>{initials}</span>

      {profileImage && (
        <img
          src={profileImage}
          alt="Profile"
          className="absolute inset-0 size-full rounded-full object-cover"
          onError={(event) => {
            event.currentTarget.style.display = 'none';
          }}
        />
      )}
    </span>
  );
}


function Navbar() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [accountMenuOpen, setAccountMenuOpen] = useState(false);
  const [appsMenuOpen, setAppsMenuOpen] = useState(false);
  const [menuSearch, setMenuSearch] = useState('');
  const [loggingOut, setLoggingOut] = useState(false);
  const [isNavVisible, setIsNavVisible] = useState(true);

  const tabletAppsMenuRef = useRef(null);
  const desktopAppsMenuRef = useRef(null);
  const mobileAppsMenuRef = useRef(null);
  const tabletAccountMenuRef = useRef(null);
  const desktopAccountMenuRef = useRef(null);
  const mobileAccountMenuRef = useRef(null);
  const mobileMenuRef = useRef(null);

  const { isAuthenticated, user, logout,accessToken } = useAuth();

  const navigate = useNavigate();
  const location = useLocation();

  const isCustomer =
    isAuthenticated && user?.roles?.includes('CUSTOMER');

  const isTechnician =
    isAuthenticated && user?.roles?.includes('TECHNICIAN');

  const isHomeActive = location.pathname === '/';

  const isWishlistActive =
    location.pathname === '/wishlist' ||
    location.pathname.startsWith('/wishlist/');

  const isCartActive =
    location.pathname === '/cart' ||
    location.pathname.startsWith('/cart/');

  const isAccountActive =
    location.pathname === '/account' ||
    location.pathname.startsWith('/account/');

  const isCategoriesActive =
    isHomeActive && location.hash === '#categories';

  const isDiscoverActive = location.pathname.startsWith('/marketplace');


  // Cart query.
  const { data: cart } = useQuery({
    queryKey: ['cart'],
    queryFn: getCart,
    enabled: isCustomer,
    staleTime: 60 * 1000,
  });


  // Wishlist query.
  const { data: wishlist = [] } = useQuery({
    queryKey: ['wishlist'],
    queryFn: getWishlist,
    enabled: isCustomer,
    staleTime: 60 * 1000,
  });


  const cartCount = getCartItemCount(cart);
  const wishlistCount = getWishlistItemCount(wishlist);



  // Close mobile drawer.
  const closeMenu = () => setMenuOpen(false);


  // Close open UI before navigating to shopping pages.
  const handleShoppingNavigation = () => {
    setMenuOpen(false);
    setSearchOpen(false);
    setAccountMenuOpen(false);
    setAppsMenuOpen(false);
  };


  // Navigate to a homepage section.
  const navigateToSection = (sectionId) => {
    setMenuOpen(false);
    setSearchOpen(false);
    setAccountMenuOpen(false);

    if (location.pathname === '/') {
      if (location.hash !== `#${sectionId}`) {
        navigate(`/#${sectionId}`);
      } else {
        document.getElementById(sectionId)?.scrollIntoView({
          behavior: 'smooth',
          block: 'start',
        });
      }

      return;
    }

    navigate(`/#${sectionId}`);
  };


  // Handle section navigation after route changes.
  useEffect(() => {
    if (location.pathname !== '/' || !location.hash) return;

    const sectionId = decodeURIComponent(location.hash.slice(1));

    let attempts = 0;
    let animationFrameId;

    const scrollToSection = () => {
      const section = document.getElementById(sectionId);

      if (section) {
        section.scrollIntoView({
          behavior: 'smooth',
          block: 'start',
        });

        return;
      }

      attempts += 1;

      if (attempts < 10) {
        animationFrameId =
          window.requestAnimationFrame(scrollToSection);
      }
    };

    animationFrameId =
      window.requestAnimationFrame(scrollToSection);

    return () => {
      window.cancelAnimationFrame(animationFrameId);
    };
  }, [location.pathname, location.hash]);


  // Hide navigation while scrolling down and show while scrolling up.
  useEffect(() => {
    let lastScrollY = window.scrollY;

    const handleScroll = () => {
      const currentScrollY = window.scrollY;
      const scrollDifference = currentScrollY - lastScrollY;

      if (menuOpen || searchOpen || accountMenuOpen) {
        setIsNavVisible(true);
        lastScrollY = currentScrollY;
        return;
      }

      if (currentScrollY <= 80) {
        setIsNavVisible(true);
      } else if (scrollDifference > 8) {
        setIsNavVisible(false);
      } else if (scrollDifference < -8) {
        setIsNavVisible(true);
      }

      lastScrollY = currentScrollY;
    };

    window.addEventListener('scroll', handleScroll, {
      passive: true,
    });

    return () => {
      window.removeEventListener('scroll', handleScroll);
    };
  }, [menuOpen, searchOpen, accountMenuOpen]);


  // Close account dropdown when clicking outside.
  useEffect(() => {
    if (!accountMenuOpen) return;

    const handleOutsideClick = (event) => {
      const clickedTabletAccount =
        tabletAccountMenuRef.current?.contains(event.target);

      const clickedDesktopAccount =
        desktopAccountMenuRef.current?.contains(event.target);
      const clickedMobileAccount =
        mobileAccountMenuRef.current?.contains(event.target);

      if (!clickedTabletAccount && !clickedDesktopAccount && !clickedMobileAccount) {
        setAccountMenuOpen(false);
      }
    };

    const handleEscape = (event) => {
      if (event.key === 'Escape') {
        setAccountMenuOpen(false);
      }
    };

    document.addEventListener('pointerdown', handleOutsideClick);
    document.addEventListener('keydown', handleEscape);

    return () => {
      document.removeEventListener('pointerdown', handleOutsideClick);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [accountMenuOpen]);


  useEffect(() => {
    if (!menuOpen) return undefined;
    const previousOverflow = document.body.style.overflow;
    const previousPaddingRight = document.body.style.paddingRight;
    const scrollbarWidth = window.innerWidth - document.documentElement.clientWidth;
    document.body.style.overflow = 'hidden';
    if (scrollbarWidth > 0) document.body.style.paddingRight = `${scrollbarWidth}px`;
    return () => {
      document.body.style.overflow = previousOverflow;
      document.body.style.paddingRight = previousPaddingRight;
    };
  }, [menuOpen]);

  // Close the apps menu when clicking outside or pressing Escape.
  useEffect(() => {
    if (!appsMenuOpen) return undefined;

    const handleOutsideClick = (event) => {
      const insideAppsMenu = tabletAppsMenuRef.current?.contains(event.target) || desktopAppsMenuRef.current?.contains(event.target) || mobileAppsMenuRef.current?.contains(event.target);
      if (!insideAppsMenu && !event.target.closest('[data-apps-menu-trigger]')) setAppsMenuOpen(false);
    };
    const handleEscape = (event) => {
      if (event.key === 'Escape') setAppsMenuOpen(false);
    };
    document.addEventListener('pointerdown', handleOutsideClick);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('pointerdown', handleOutsideClick);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [appsMenuOpen]);

  // Close mobile menu when clicking outside.
  useEffect(() => {
    if (!menuOpen) return;

    const handleOutsideClick = (event) => {
      const clickedMenu =
        mobileMenuRef.current?.contains(event.target);

      if (!clickedMenu) {
        setMenuOpen(false);
      }
    };

    const handleEscape = (event) => {
      if (event.key === 'Escape') {
        setMenuOpen(false);
      }
    };

    document.addEventListener('pointerdown', handleOutsideClick);
    document.addEventListener('keydown', handleEscape);

    return () => {
      document.removeEventListener('pointerdown', handleOutsideClick);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [menuOpen]);


  const handleLogout = async () => {
    setLoggingOut(true);

    try {
      await logout();
    } catch {
      // AuthContext clears the local session even if the request fails.
    } finally {
      closeMenu();
      setAccountMenuOpen(false);
      setAppsMenuOpen(false);
      navigate('/', { replace: true });
      setLoggingOut(false);
    }
  };


  const displayName = user?.name || 'My Account';


  // Shared action link styles.
  const actionLinkClass =
    'flex flex-col items-center gap-1 rounded-lg px-3 py-2 text-brand-dark transition-all duration-200 hover:bg-brand-surface hover:text-brand-orange';

  // Compact tablet action styles.
  const compactActionClass =
    'relative flex size-10 shrink-0 items-center justify-center rounded-lg text-brand-dark transition-all duration-200 hover:bg-brand-surface hover:text-brand-orange';

  // Account dropdown styles.
  const accountDropdownClass =
    'absolute right-0 top-full z-[70] mt-2 max-h-[calc(100dvh-7rem)] w-64 overflow-y-auto overscroll-contain rounded-xl border border-brand-border bg-white shadow-xl';

  const accountDropdownLinkClass =
    'flex w-full items-center gap-3 border-t border-brand-border px-4 py-3 text-sm font-medium text-brand-dark transition hover:bg-brand-surface hover:text-brand-orange';

  // Desktop secondary navigation.
  const secondaryNavClass = (isActive) =>
    `rounded-lg px-3 py-2 transition-all duration-200 ${
      isActive
        ? 'bg-brand-orange/10 font-semibold text-brand-orange'
        : 'text-brand-dark hover:bg-brand-surface hover:text-brand-orange'
    }`;

  // Mobile drawer link styles.
  const mobileDrawerLinkClass = (isActive) =>
    `flex items-center gap-3 rounded-lg border-b border-brand-border px-3 py-4 text-sm font-medium transition-all duration-200 ${
      isActive
        ? 'bg-brand-orange/10 text-brand-orange'
        : 'text-brand-dark hover:bg-brand-surface hover:text-brand-orange'
    }`;


  // Shared account dropdown.
  const renderAccountDropdown = () => (
    <div className={accountDropdownClass}>
      <div className="border-b border-brand-border px-4 py-4">
        <div className="flex items-center gap-3">
          <ProfileAvatar
            user={user}
            size="size-11"
            textSize="text-sm"
          />

          <div className="min-w-0">
            <button type="button" onClick={() => { setAccountMenuOpen(false); navigate('/account?section=profile'); }} className="text-left">
              <p className="truncate text-sm font-semibold text-brand-dark">{displayName}</p>
              <p className="truncate text-xs text-brand-muted">View profile</p>
            </button>
          </div>
        </div>

        <p className="mt-3 text-xs font-medium text-brand-muted">
          {user?.roles?.join(', ')}
        </p>
      </div>

      <Link to="/account?section=profile" onClick={() => setAccountMenuOpen(false)} className={accountDropdownLinkClass}>
        <UserRound size={18} />
        Profile
      </Link>

      <Link
        to="/account"
        onClick={() => setAccountMenuOpen(false)}
        className="flex items-center gap-3 px-4 py-3 text-sm font-medium text-brand-dark transition hover:bg-brand-surface hover:text-brand-orange"
      >
        <Settings size={18} />
        Settings &amp; privacy
      </Link>

      <button
        type="button"
        onClick={handleLogout}
        disabled={loggingOut}
        className="flex w-full items-center gap-3 border-t border-brand-border px-4 py-3 text-sm font-medium text-red-600 transition hover:bg-red-50 disabled:opacity-50"
      >
        <LogOut size={18} />
        {loggingOut ? 'Signing out...' : 'Logout'}
      </button>
    </div>
  );


  const menuItems = [
    { label: 'Categories', description: 'Browse product categories', icon: Grid2X2, action: () => navigateToSection('categories') },
    { label: 'Marketplace', description: 'Discover products', icon: Store, to: '/marketplace' },
    { label: 'Brands', description: 'Explore popular brands', icon: Tag, action: () => navigateToSection('brands') },
    { label: 'Our Services', description: 'Explore our services', icon: Gift, action: () => navigateToSection('services') },
    { label: 'Wishlist', description: 'Your saved products', icon: Heart, to: '/wishlist' },
    { label: 'Cart', description: 'Your shopping cart', icon: ShoppingBag, to: '/cart' },
    ...(isCustomer ? [
      { label: 'My Orders', description: 'Track and manage your orders', icon: ShoppingBag, to: '/account/orders' },
      { label: 'My Voucher', description: 'View your available vouchers', icon: Gift, to: '/account/vouchers' },
    ] : []),
    ...(isTechnician ? [{ label: 'Assigned investigations', description: 'Manage assigned cases', icon: Wrench, to: '/technician/refund-investigations' }] : []),
  ];
  const filteredMenuItems = menuItems.filter((item) => `${item.label} ${item.description}`.toLowerCase().includes(menuSearch.toLowerCase()));
  const renderAppsMenu = (menuRef, searchId) => (
    <div
      ref={menuRef}
      className="absolute right-0 top-full z-1210 mt-2 max-h-[calc(100dvh-6rem)] w-[min(360px,calc(100vw-24px))] overflow-hidden rounded-2xl border border-[#dddfe2] bg-white p-4 shadow-[0_8px_28px_rgba(0,0,0,0.18)]"
    >
      <div className="mb-3 flex items-center justify-between">
        <h2 className="text-xl font-bold text-[#1c1e21]">
          Menu
        </h2>

        <button
          type="button"
          aria-label="Close menu"
          onClick={() => setAppsMenuOpen(false)}
          className="rounded-full p-2 text-[#606770] hover:bg-[#f0f2f5]"
        >
          <X size={19} />
        </button>
      </div>

      <label
        htmlFor={searchId}
        className="mb-3 flex items-center gap-2 rounded-full bg-[#f0f2f5] px-3"
      >
        <Search size={17} className="text-[#65676b]" />

        <input
          id={searchId}
          name="appsMenuSearch"
          type="search"
          value={menuSearch}
          onChange={(event) => setMenuSearch(event.target.value)}
          placeholder="Search menu"
          autoComplete="off"
          className="h-10 min-w-0 flex-1 bg-transparent text-sm text-[#1c1e21] outline-none placeholder:text-[#65676b]"
        />
      </label>

      <div className="grid max-h-[min(62vh,520px)] grid-cols-2 gap-2 overflow-y-auto overscroll-contain pr-1">
        {filteredMenuItems.map((item) => {
          const Icon = item.icon;

          const content = (
            <>
              <span className="flex size-10 items-center justify-center rounded-xl bg-[#e7f3ff] text-[#0866ff]">
                <Icon size={21} />
              </span>

              <span className="min-w-0">
                <span className="block text-sm font-semibold text-[#1c1e21]">
                  {item.label}
                </span>

                <span className="mt-0.5 block text-xs leading-4 text-[#65676b]">
                  {item.description}
                </span>
              </span>
            </>
          );

          return item.to ? (
            <Link
              key={item.label}
              to={item.to}
              onClick={() => {
                setAppsMenuOpen(false);
                setMenuSearch('');
              }}
              className="flex min-h-21.5 items-center gap-3 rounded-xl p-2 text-left hover:bg-[#f0f2f5]"
            >
              {content}
            </Link>
          ) : (
            <button
              key={item.label}
              type="button"
              onClick={() => {
                setAppsMenuOpen(false);
                setMenuSearch('');
                item.action();
              }}
              className="flex min-h-21.5 items-center gap-3 rounded-xl p-2 text-left hover:bg-[#f0f2f5]"
            >
              {content}
            </button>
          );
        })}
      </div>

      {!filteredMenuItems.length && (
        <p className="py-8 text-center text-sm text-[#65676b]">
          No menu items found.
        </p>
      )}
    </div>
  );


  const queryClient = useQueryClient();

  useEffect(() => {
    if (!accessToken) return undefined;

    let stopped = false;
    let socket = null;
    let connectTimer = null;
    let reconnectTimer = null;
    let attempts = 0;

    const connect = () => {
      if (stopped) return;

      const protocol =
        window.location.protocol === 'https:' ? 'wss:' : 'ws:';

      const endpoint =
        `${protocol}//${window.location.host}/ws/notifications`;

      const currentSocket = new WebSocket(endpoint);
      socket = currentSocket;

      currentSocket.onopen = () => {
        if (stopped || socket !== currentSocket) {
          currentSocket.close();
          return;
        }

        attempts = 0;

        currentSocket.send(
          `CONNECT\naccept-version:1.2\nhost:${window.location.host}\nAuthorization:Bearer ${accessToken}\n\n\u0000`
        );
      };

      currentSocket.onmessage = (event) => {
        if (stopped || socket !== currentSocket) return;

        const frame = String(event.data || '');

        if (frame.startsWith('CONNECTED')) {
          currentSocket.send(
            'SUBSCRIBE\nid:account-notifications\ndestination:/user/queue/notifications\nack:auto\n\n\u0000'
          );
        } else if (frame.startsWith('ERROR')) {
          currentSocket.close();
        } else if (frame.startsWith('MESSAGE')) {
          queryClient.invalidateQueries({
            queryKey: ['notification-count'],
          });

          queryClient.invalidateQueries({
            queryKey: ['notifications'],
          });
        }
      };

      currentSocket.onclose = () => {
        if (socket === currentSocket) {
          socket = null;
        }

        if (stopped) return;

        attempts += 1;

        const delay = Math.min(
          30000,
          1000 * (2 ** Math.min(attempts, 5))
        );

        reconnectTimer = window.setTimeout(connect, delay);
      };


      currentSocket.onerror = () => {};
    };

    connectTimer = window.setTimeout(connect, 0);

    return () => {
      stopped = true;

      window.clearTimeout(connectTimer);
      window.clearTimeout(reconnectTimer);

      if (socket) {
        socket.onclose = null;
        // Closing a socket that is still connecting logs "closed before the connection is established"
        // (React StrictMode double-mount). A connecting socket is closed by its own onopen guard instead.
        if (socket.readyState === WebSocket.OPEN) socket.close();
        socket = null;
      }
    };
  }, [accessToken, queryClient]);


  return (
    <>
      {/* Main Header */}
      <header
        className={`sticky top-0 z-1200 border-b border-brand-border bg-white transition-transform duration-300 ease-in-out ${
          isNavVisible ? 'translate-y-0' : '-translate-y-full'
        }`}
      >
        <div className="mx-auto flex h-19 max-w-360 items-center gap-3 px-4 sm:gap-4 sm:px-6 lg:gap-6 lg:px-10">

          {/* Brand Logo */}
          <Link
            to="/"
            aria-label="Go to homepage"
            className="flex h-14 w-46 shrink-0 items-center justify-center"
          >
            <img
              src="/logo3.png"
              alt="ELNIKOLA"
              width="184"
              height="56"
              fetchPriority="high"
              className="h-14 w-46 object-contain"
            />
          </Link>


          {/* Desktop and Tablet Search */}
          <form
            action="/products"
            role="search"
            className="hidden min-w-0 flex-1 items-center rounded-lg border border-brand-border bg-brand-surface px-3 transition-all duration-200 focus-within:border-brand-orange md:flex lg:px-4"
          >
            <Search
              size={19}
              className="shrink-0 text-brand-muted"
            />

            <input
              id="desktop-product-search"
              name="keyword"
              type="search"
              placeholder="Search laptops, smartphones, accessories..."
              autoComplete="off"
              className="h-11 min-w-0 w-full bg-transparent px-3 text-sm outline-none placeholder:text-brand-muted"
            />

            <button
              type="submit"
              className="hidden shrink-0 rounded-md bg-brand-orange px-5 py-2 text-sm font-semibold text-white transition hover:bg-brand-orange-dark lg:block"
            >
              Search
            </button>
          </form>


          {/* Tablet Actions: 768px - 1023px */}
          <div className="ml-auto hidden shrink-0 items-center gap-1 md:flex lg:hidden">

            <Link
              to="/wishlist"
              onClick={handleShoppingNavigation}
              aria-label="Wishlist"
              aria-current={isWishlistActive ? 'page' : undefined}
              className={compactActionClass}
            >
              <Heart
                size={21}
                className={isWishlistActive ? 'text-brand-orange' : ''}
              />

              {wishlistCount > 0 && (
                <span className="absolute -right-0.5 -top-0.5 flex min-w-4 items-center justify-center rounded-full bg-brand-orange px-1 text-[10px] font-bold leading-4 text-white">
                  {wishlistCount > 99 ? '99+' : wishlistCount}
                </span>
              )}
            </Link>

            <Link
              to="/cart"
              onClick={handleShoppingNavigation}
              aria-label="Shopping cart"
              aria-current={isCartActive ? 'page' : undefined}
              className={compactActionClass}
            >
              <ShoppingBag
                size={21}
                className={isCartActive ? 'text-brand-orange' : ''}
              />

              {cartCount > 0 && (
                <span className="absolute -right-0.5 -top-0.5 flex min-w-4 items-center justify-center rounded-full bg-brand-orange px-1 text-[10px] font-bold leading-4 text-white">
                  {cartCount > 99 ? '99+' : cartCount}
                </span>
              )}
            </Link>


            {/* Tablet Notification Dropdown */}
            {isAuthenticated && <NotificationBell />}


            <div className="relative">
              <button
                data-apps-menu-trigger
                type="button"
                aria-label="Open menu"
                aria-expanded={appsMenuOpen}
                onClick={() => {
                  setAppsMenuOpen((value) => !value);
                  setAccountMenuOpen(false);
                }}
                className={`flex min-h-12 flex-col items-center justify-center gap-0.5 rounded-lg px-2 text-brand-dark transition-all duration-200 hover:bg-brand-surface ${
                  appsMenuOpen ? 'bg-brand-surface' : ''
                }`}
              >
                <Grid3X3 size={22} strokeWidth={2.6} />
                <span className="text-[10px] font-medium">Menu</span>
              </button>
              {appsMenuOpen &&
                 renderAppsMenu(tabletAppsMenuRef, 'tablet-apps-menu-search')}
            </div>

            {isAuthenticated ? (
              <div
                ref={tabletAccountMenuRef}
                className="relative z-1210"
              >
                <button
                  type="button"
                  onClick={() => setAccountMenuOpen(value => !value)}
                  aria-label="Open profile menu"
                  aria-expanded={accountMenuOpen}
                  className={`${compactActionClass} ${
                    isAccountActive || accountMenuOpen
                      ? 'bg-brand-orange/10 text-brand-orange'
                      : ''
                  }`}
                >
                  <ProfileAvatar
                    user={user}
                    size="size-8"
                    textSize="text-xs"
                  />
                </button>

                {accountMenuOpen && renderAccountDropdown()}
              </div>
            ) : (
              <Link
                to="/login"
                aria-label="Sign in"
                className={compactActionClass}
              >
                <UserRound size={21} />
              </Link>
            )}
          </div>


          {/* Desktop Actions: 1024px and above */}
          <div className="ml-auto hidden shrink-0 items-center gap-5 lg:flex xl:gap-7">

            {/* Wishlist */}
            <Link
              to="/wishlist"
              onClick={handleShoppingNavigation}
              className={actionLinkClass}
              aria-current={isWishlistActive ? 'page' : undefined}
            >
              <span className="relative">
                <Heart
                  size={21}
                  strokeWidth={1.8}
                  className={isWishlistActive ? 'text-brand-orange' : ''}
                />

                {wishlistCount > 0 && (
                  <span className="absolute -right-2.5 -top-2 flex min-w-4.5 items-center justify-center rounded-full bg-brand-orange px-1 text-[10px] font-bold leading-4 text-white">
                    {wishlistCount > 99 ? '99+' : wishlistCount}
                  </span>
                )}
              </span>

              <span className="text-xs font-medium">Wishlist</span>
            </Link>


            {/* Cart */}
            <Link
              to="/cart"
              onClick={handleShoppingNavigation}
              className={actionLinkClass}
              aria-current={isCartActive ? 'page' : undefined}
            >
              <span className="relative">
                <ShoppingBag
                  size={21}
                  strokeWidth={1.8}
                  className={isCartActive ? 'text-brand-orange' : ''}
                />

                {cartCount > 0 && (
                  <span className="absolute -right-2.5 -top-2 flex min-w-4.5 items-center justify-center rounded-full bg-brand-orange px-1 text-[10px] font-bold leading-4 text-white">
                    {cartCount > 99 ? '99+' : cartCount}
                  </span>
                )}
              </span>

              <span className="text-xs font-medium">Cart</span>
            </Link>


            {/* Desktop Notification Dropdown */}
            {isAuthenticated && (
              <NotificationBell variant="desktop" />
            )}


            {/* Desktop Apps Menu */}
            <div className="relative">
              <button
                data-apps-menu-trigger
                type="button"
                aria-label="Open menu"
                aria-expanded={appsMenuOpen}
                onClick={() => {
                  setAppsMenuOpen((value) => !value);
                  setAccountMenuOpen(false);
                }}
                className={`flex flex-col items-center gap-1 rounded-lg px-3 py-2 text-brand-dark transition-all duration-200 hover:bg-brand-surface ${
                  appsMenuOpen ? 'bg-brand-surface' : ''
                }`}
              >
                <Grid3X3 size={23} strokeWidth={2.6} />
                <span className="text-[10px] font-medium">Menu</span>
              </button>
              {appsMenuOpen &&
                  renderAppsMenu(desktopAppsMenuRef, 'desktop-apps-menu-search')}
            </div>

            {/* Desktop Account */}
            {isAuthenticated ? (
              <div
                ref={desktopAccountMenuRef}
                className="relative z-1210"
              >
                <button
                  type="button"
                  onClick={() => setAccountMenuOpen(value => !value)}
                  aria-label="Open profile menu"
                  aria-expanded={accountMenuOpen}
                  aria-current={isAccountActive ? 'page' : undefined}
                  className={`flex items-center justify-center rounded-full p-1 transition-all duration-200 ${
                    isAccountActive || accountMenuOpen
                      ? 'ring-2 ring-brand-orange'
                      : 'hover:ring-2 hover:ring-brand-border'
                  }`}
                >
                  <ProfileAvatar user={user} size="size-9" />
                </button>

                {accountMenuOpen && renderAccountDropdown()}
              </div>
            ) : (
              <Link
                to="/login"
                className="flex items-center gap-2 rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
              >
                <UserRound size={18} />
                Sign in
              </Link>
            )}
          </div>


          {/* Mobile Header */}
          <div className="ml-auto flex shrink-0 items-center gap-2 md:hidden">

            {/* Mobile Search Toggle */}
            <button
              type="button"
              aria-label="Search"
              aria-expanded={searchOpen}
              onClick={() => {
                setSearchOpen((previous) => !previous);
                setMenuOpen(false);
              }}
              className="rounded-lg p-2 text-brand-dark transition hover:bg-brand-surface hover:text-brand-orange"
            >
              {searchOpen ? <X size={22} /> : <Search size={22} />}
            </button>

            {/* Mobile Apps Menu */}
            <div className="relative">
              <button data-apps-menu-trigger type="button" aria-label="Open menu" aria-expanded={appsMenuOpen} onClick={() => { setAppsMenuOpen((value) => !value); setAccountMenuOpen(false); setMenuOpen(false); }} className={`rounded-lg p-2 transition ${appsMenuOpen ? 'bg-[#e7f3ff] text-[#0866ff]' : 'text-brand-dark hover:bg-brand-surface'}`}><Grid3X3 size={22} strokeWidth={2.6}/></button>
              {appsMenuOpen &&
                  renderAppsMenu(mobileAppsMenuRef, 'mobile-apps-menu-search')}
            </div>

            {/* Mobile top-right profile, matching the desktop account menu */}
            {isAuthenticated ? (
              <div ref={mobileAccountMenuRef} className="relative z-1210">
                <button
                  type="button"
                  onClick={() => { setAccountMenuOpen((value) => !value); setAppsMenuOpen(false); setMenuOpen(false); }}
                  aria-label="Open profile menu"
                  aria-expanded={accountMenuOpen}
                  className={`flex items-center justify-center rounded-full p-1 transition ${accountMenuOpen ? 'ring-2 ring-brand-orange' : 'hover:ring-2 hover:ring-brand-border'}`}
                >
                  <ProfileAvatar user={user} size="size-7" textSize="text-[10px]" />
                </button>
                {accountMenuOpen && renderAccountDropdown()}
              </div>
            ) : (
              <Link to="/login" aria-label="Sign in" className="rounded-lg p-2 text-brand-dark hover:bg-brand-surface">
                <UserRound size={22} />
              </Link>
            )}


          </div>
        </div>


        {/* Mobile Search */}
        {searchOpen && (
          <form
            action="/products"
            role="search"
            className="border-t border-brand-border px-4 py-3 md:hidden"
          >
            <div className="flex items-center rounded-lg border border-brand-border bg-brand-surface px-3 focus-within:border-brand-orange">
              <Search size={18} className="shrink-0 text-brand-muted" />

              <input
                id="mobile-product-search"
                name="keyword"
                type="search"
                autoFocus
                autoComplete="off"
                placeholder="Search products..."
                className="h-11 min-w-0 w-full bg-transparent px-3 text-sm outline-none"
              />

              <button
                type="submit"
                aria-label="Submit search"
                className="shrink-0 rounded-md bg-brand-orange p-2 text-white transition hover:bg-brand-orange-dark"
              >
                <Search size={17} />
              </button>
            </div>
          </form>
        )}



        {/* Mobile Drawer */}
        {menuOpen && (
          <div className="fixed inset-0 z-60 md:hidden">
            <button
              type="button"
              aria-label="Close menu"
              onClick={closeMenu}
              className="absolute inset-0 bg-black/35"
            />

            <aside
              ref={mobileMenuRef}
              className="absolute right-0 top-0 flex h-dvh w-[min(88vw,380px)] flex-col border-l border-brand-border bg-white shadow-2xl"
            >
              <div className="flex shrink-0 items-center justify-between border-b border-brand-border px-5 py-4">
                <div className="flex items-center gap-3">
                  <img
                    src="/logo3.png"
                    alt="ELNIKOLA"
                    className="h-9 w-32 object-contain object-left"
                  />

                  <span className="text-sm font-semibold text-brand-dark">
                    Menu
                  </span>
                </div>

                <button
                  type="button"
                  onClick={closeMenu}
                  aria-label="Close menu"
                  className="flex size-9 items-center justify-center rounded-full bg-brand-surface text-brand-dark transition hover:bg-brand-border"
                >
                  <X size={21} />
                </button>
              </div>


              <div className="min-h-0 flex-1 overflow-y-auto overscroll-y-contain px-5 py-4 pb-12">
                <div className="mb-4 border-b border-brand-border pb-4">
                  {isAuthenticated ? (
                    <div>
                      <div className="flex items-center gap-3">
                        <button type="button" onClick={() => { closeMenu(); navigate('/account?section=profile'); }} aria-label="Open profile">
                          <ProfileAvatar user={user} size="size-11" textSize="text-sm"/>
                        </button>

                        <div className="min-w-0">
                          <button type="button" onClick={() => { closeMenu(); navigate('/account?section=profile'); }} className="truncate text-left font-semibold text-brand-dark">
                            {displayName}
                          </button>
                        </div>
                      </div>

                      <p className="mt-2 text-xs text-brand-muted">
                        {user?.roles?.join(', ')}
                      </p>
                    </div>
                  ) : (
                    <>
                      <p className="font-bold text-brand-dark">
                        Welcome
                      </p>

                      <p className="mt-1 text-sm text-brand-muted">
                        Sign in to manage your shopping.
                      </p>
                    </>
                  )}
                </div>


                <div className="flex flex-col gap-1">
                  <Link
                    to="/"
                    onClick={closeMenu}
                    className={mobileDrawerLinkClass(isHomeActive)}
                  >
                    <House size={19} />
                    Home
                  </Link>

                  <button type="button" onClick={() => navigateToSection('categories')} className={mobileDrawerLinkClass(isCategoriesActive)}>
                    <Grid2X2 size={19} />
                    Categories
                  </button>

                  <button
                    type="button"
                    onClick={() => { handleShoppingNavigation(); navigate('/marketplace'); }}
                    className={mobileDrawerLinkClass(isDiscoverActive)}
                  >
                    <Store size={19} />
                    Marketplace
                  </button>

                  <Link
                    to="/wishlist"
                    onClick={handleShoppingNavigation}
                    className={mobileDrawerLinkClass(isWishlistActive)}
                  >
                    <Heart size={19} />
                    Wishlist

                    {wishlistCount > 0 && (
                      <span className="ml-auto rounded-full bg-brand-orange px-2 py-0.5 text-xs font-bold text-white">
                        {wishlistCount > 99 ? '99+' : wishlistCount}
                      </span>
                    )}
                  </Link>

                  <Link
                    to="/cart"
                    onClick={handleShoppingNavigation}
                    className={mobileDrawerLinkClass(isCartActive)}
                  >
                    <ShoppingBag size={19} />
                    Shopping Cart

                    {cartCount > 0 && (
                      <span className="ml-auto rounded-full bg-brand-orange px-2 py-0.5 text-xs font-bold text-white">
                        {cartCount > 99 ? '99+' : cartCount}
                      </span>
                    )}
                  </Link>

                  {isAuthenticated && (
                    <button
                      type="button"
                      onClick={() => {
                        closeMenu();
                        navigate('/account', {
                          replace: location.pathname === '/account',
                        });
                      }}
                      className={mobileDrawerLinkClass(isAccountActive)}
                    >
                      <UserRound size={19} />
                      Settings & privacy
                    </button>
                  )}

                  {isTechnician && (
                    <Link
                      to="/technician/refund-investigations"
                      onClick={closeMenu}
                      className={mobileDrawerLinkClass(
                        location.pathname.startsWith(
                          '/technician/refund-investigations'
                        )
                      )}
                    >
                      <Wrench size={19} />
                      Assigned investigations
                    </Link>
                  )}

                  <button
                    type="button"
                    onClick={() => navigateToSection('brands')}
                    className={mobileDrawerLinkClass(false)}
                  >
                    <Grid2X2 size={19} />
                    Brands
                  </button>

                  <button
                    type="button"
                    onClick={() => navigateToSection('services')}
                    className={mobileDrawerLinkClass(false)}
                  >
                    <Gift size={19} />
                    Our Services
                  </button>
                </div>
              </div>


              <div className="shrink-0 border-t border-brand-border bg-white p-4 pb-[calc(1rem+env(safe-area-inset-bottom))]">
                {isAuthenticated ? (
                  <button
                    type="button"
                    onClick={handleLogout}
                    disabled={loggingOut}
                    className="flex w-full items-center justify-center gap-2 rounded-lg border border-red-200 px-4 py-3 text-sm font-semibold text-red-600 hover:bg-red-50 disabled:opacity-50"
                  >
                    <LogOut size={18} />
                    {loggingOut ? 'Signing out...' : 'Log out'}
                  </button>
                ) : (
                  <Link
                    to="/login"
                    onClick={closeMenu}
                    className="flex w-full items-center justify-center gap-2 rounded-lg bg-brand-orange px-4 py-3 text-sm font-semibold text-white hover:bg-brand-orange-dark"
                  >
                    <UserRound size={18} />
                    Sign in / Log in
                  </Link>
                )}
              </div>
            </aside>
          </div>
        )}
      </header>


      {/* Mobile Bottom Navigation */}
      <nav
        className={`fixed inset-x-0 bottom-0 z-40 border-t border-brand-border bg-white/95 pb-[env(safe-area-inset-bottom)] backdrop-blur transition-transform duration-300 ease-in-out md:hidden ${
          isNavVisible ? 'translate-y-0' : 'translate-y-full'
        }`}
      >
        <div className="grid grid-cols-5">

          {/* Home */}
          <Link
            to="/"
            aria-current={isHomeActive ? 'page' : undefined}
            className={`flex min-h-15.5 flex-col items-center justify-center gap-1 ${
              isHomeActive
                ? 'bg-brand-orange/5 text-brand-orange'
                : 'text-brand-muted'
            }`}
          >
            <House size={21} />
            <span className="text-[10px] font-medium">Home</span>
          </Link>


          {/* Cart */}
          <Link
            to="/cart"
            onClick={handleShoppingNavigation}
            aria-current={isCartActive ? 'page' : undefined}
            className={`relative flex min-h-15.5 flex-col items-center justify-center gap-1 ${
              isCartActive
                ? 'bg-brand-orange/5 text-brand-orange'
                : 'text-brand-muted'
            }`}
          >
            <span className="relative">
              <ShoppingBag size={21} />

              {cartCount > 0 && (
                <span className="absolute -right-2 -top-2 rounded-full bg-brand-orange px-1 text-[9px] font-bold text-white">
                  {cartCount > 99 ? '99+' : cartCount}
                </span>
              )}
            </span>

            <span className="text-[10px] font-medium">Cart</span>
          </Link>


          {/* Marketplace */}
          <button
            type="button"
            onClick={() => { handleShoppingNavigation(); navigate('/marketplace'); }}
            className={`flex min-h-15.5 flex-col items-center justify-center gap-1 ${
              isDiscoverActive
                ? 'bg-brand-orange/5 text-brand-orange'
                : 'text-brand-muted'
            }`}
          >
            <Store size={21} />
            <span className="text-[10px] font-medium">Marketplace</span>
          </button>


          {/* Notifications Dropdown */}
          {isAuthenticated ? (
            <NotificationBell variant="mobile" />
          ) : (
            <Link
              to="/login"
              aria-label="Sign in to view notifications"
              className="flex min-h-15.5 flex-col items-center justify-center gap-1 text-brand-muted"
            >
              <Bell size={21} />
              <span className="text-[10px] font-medium">Notifications</span>
            </Link>
          )}


          {/* Mobile Profile */}
          {isAuthenticated ? <button type="button" onClick={() => navigate('/account?section=profile')} aria-label="Profile" className="flex min-h-15.5 flex-col items-center justify-center gap-1 text-brand-muted">
            <ProfileAvatar user={user} size="size-6" textSize="text-[9px]"/>
            <span className="text-[10px] font-medium">Profile</span>
          </button> : <Link to="/login" aria-label="Profile" className="flex min-h-15.5 flex-col items-center justify-center gap-1 text-brand-muted"><UserRound size={21}/><span className="text-[10px] font-medium">Profile</span></Link>}

        </div>
      </nav>
    </>
  );
}

export default Navbar;
