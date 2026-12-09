
import { useEffect, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/useAuth';
import { createPortal } from 'react-dom';
import { CalendarDays, UserRound } from 'lucide-react';
import { getPublicUserProfileByUsername } from '../../api/publicProfileApi';

function getInitials(name = 'User') {
  return name.trim().charAt(0).toUpperCase() || 'U';
}

function UserAvatar({ name, avatarUrl, size = 'size-9' }) {
  const [imageFailed, setImageFailed] = useState(false);

  useEffect(() => {
    setImageFailed(false);
  }, [avatarUrl]);

  return (
    <span className={`${size} flex shrink-0 items-center justify-center overflow-hidden rounded-full bg-brand-surface text-sm font-bold uppercase text-brand-dark`}>
      {avatarUrl && !imageFailed ? (
        <img
          src={avatarUrl}
          alt=""
          className="h-full w-full object-cover"
          onError={() => setImageFailed(true)}
        />
      ) : (
        getInitials(name)
      )}
    </span>
  );
}

function UserProfileLink({
  userId,
  username,
  name = 'User',
  avatarUrl,
  showAvatar = true,
  showName = true,
  className = '',
}) {
  const [open, setOpen] = useState(false);
  const navigate = useNavigate();
  const { user: currentUser } = useAuth();
  const [cardPosition, setCardPosition] = useState({
    left: 16,
    top: 80,
  });

  const timerRef = useRef(null);
  const wrapperRef = useRef(null);

  const profileQuery = useQuery({
    queryKey: [
      'public-user-profile-by-username',
      String(username || '').toLowerCase(),
    ],
    queryFn: async () =>
      (await getPublicUserProfileByUsername(username)).data,
    enabled: open && Boolean(username),
    staleTime: 5 * 60 * 1000,
    retry: false,
  });

  const profile = profileQuery.data;

  const isOwnProfile =
    (currentUser?.id != null &&
      userId != null &&
      String(currentUser.id) === String(userId)) ||
    (currentUser?.username &&
      username &&
      currentUser.username.toLowerCase() === username.toLowerCase());

  const profilePath = isOwnProfile
    ? '/account?section=profile'
    : username
      ? `/users/${encodeURIComponent(username)}`
      : null;

  const updateCardPosition = () => {
    const rect = wrapperRef.current?.getBoundingClientRect();

    if (!rect) return;

    const cardWidth = 288;
    const cardHeight = 250;

    const left = Math.max(
      16,
      Math.min(rect.left, window.innerWidth - cardWidth - 16),
    );

    const top =
      rect.bottom + cardHeight + 16 > window.innerHeight
        ? Math.max(16, rect.top - cardHeight - 8)
        : rect.bottom + 8;

    setCardPosition({ left, top });
  };

  const openPreview = () => {
    if (!username) return;

    if (timerRef.current) {
      window.clearTimeout(timerRef.current);
    }

    timerRef.current = window.setTimeout(() => {
      updateCardPosition();
      setOpen(true);
    }, 350);
  };

  const closePreview = () => {
    if (timerRef.current) {
      window.clearTimeout(timerRef.current);
    }

    timerRef.current = window.setTimeout(() => {
      setOpen(false);
    }, 180);
  };

  useEffect(() => {
    return () => {
      if (timerRef.current) {
        window.clearTimeout(timerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (!open) return undefined;

    const reposition = () => updateCardPosition();

    window.addEventListener('scroll', reposition, true);
    window.addEventListener('resize', reposition);

    return () => {
      window.removeEventListener('scroll', reposition, true);
      window.removeEventListener('resize', reposition);
    };
  }, [open]);

  const handleOpen = (event) => {
    if (!profilePath) {
      event.preventDefault();
      return;
    }

    if (isOwnProfile) {
      event.preventDefault();
      navigate('/account?section=profile');
    }
  };

  const content = (
    <>
      {showAvatar && (
        <UserAvatar
          name={name}
          avatarUrl={avatarUrl}
        />
      )}

      {showName && (
        <span className="truncate">
          {name}
        </span>
      )}
    </>
  );

  if (!profilePath) {
    return (
      <span className={`inline-flex max-w-full items-center gap-2 ${className}`}>
        {content}
      </span>
    );
  }

  return (
    <span
      ref={wrapperRef}
      className="relative inline-flex max-w-full items-center"
      onMouseEnter={openPreview}
      onMouseLeave={closePreview}
      onFocus={openPreview}
      onBlur={(event) => {
        if (!wrapperRef.current?.contains(event.relatedTarget)) {
          closePreview();
        }
      }}
    >
      <Link
        to={profilePath}
        onClick={handleOpen}
        className={`inline-flex min-w-0 items-center gap-2 rounded-md text-left outline-none transition hover:text-brand-orange focus-visible:ring-2 focus-visible:ring-brand-orange ${className}`}
        aria-label={`View ${name}'s profile`}
      >
        {content}
      </Link>

      {open &&
        createPortal(
          <div
            style={{
              position: 'fixed',
              left: cardPosition.left,
              top: cardPosition.top,
              width: 288,
              zIndex: 1000,
            }}
            className="max-w-[calc(100vw-2rem)] overflow-hidden rounded-2xl border border-brand-border bg-white text-brand-dark shadow-2xl"
            onMouseEnter={() => {
              if (timerRef.current) {
                window.clearTimeout(timerRef.current);
              }
              setOpen(true);
            }}
            onMouseLeave={closePreview}
          >
            <div className="h-20 bg-linear-to-r from-orange-400 via-orange-500 to-amber-300" />

            <div className="px-4 pb-4">
              <div className="-mt-9 flex items-end">
                <UserAvatar
                  name={profile?.name || name}
                  avatarUrl={profile?.avatarUrl || avatarUrl}
                  size="size-18"
                />
              </div>

              {profileQuery.isLoading ? (
                <div className="mt-3 h-4 w-36 animate-pulse rounded bg-brand-surface" />
              ) : (
                <>
                  <h3 className="mt-3 truncate text-base font-bold">
                    {profile?.name || name}
                  </h3>

                  <p className="text-sm text-brand-muted">
                    @{profile?.username || username}
                  </p>

                  {profile?.joinedAt && (
                    <p className="mt-3 flex items-center gap-2 text-xs text-brand-muted">
                      <CalendarDays size={14} />
                      Joined{' '}
                      {new Date(profile.joinedAt).toLocaleDateString(
                        'en-BD',
                        {
                          month: 'long',
                          year: 'numeric',
                        },
                      )}
                    </p>
                  )}
                </>
              )}

              <Link
                to={profilePath}
                onClick={handleOpen}
                className="mt-4 flex w-full items-center justify-center rounded-xl bg-brand-orange px-4 py-2.5 text-sm font-bold text-white hover:bg-brand-orange-dark"
              >
                <UserRound size={15} className="mr-2" />
                View profile
              </Link>
            </div>
          </div>,
          document.body,
        )}
    </span>
  );
}

export default UserProfileLink;
