import { useFeedback } from '../../components/feedback/FeedbackProvider';
import { getApiErrorMessage } from '../../utils/apiErrorMessage';

import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { Bell, Check, Laptop, Link2, Palette, ShieldCheck, Trash2, UserRound, Search, ChevronRight, Settings, MapPin, Mail, Phone, CalendarDays, House, Pencil, LoaderCircle, Ban, UserX } from 'lucide-react';
import axiosClient from '../../api/axiosClient';
import { createAddress, getAddresses, setDefaultAddress, updateAddress } from '../../api/addressApi';
import { useAuth } from '../../context/useAuth';
import { getNotificationPreferences, updateNotificationPreferences } from '../../api/notificationApi';
import { getBlockedMarketplaceUsers, unblockMarketplaceUser } from '../../api/marketplaceApi';
import GoogleAccountLinkButton from '../../components/auth/GoogleAccountLinkButton';
import GithubAccountLinkButton from '../../components/auth/GithubAccountLinkButton';
import AppleAccountLinkButton from '../../components/auth/AppleAccountLinkButton';

const sections = [
  { id: 'account', label: 'Account', icon: UserRound },
  { id: 'security', label: 'Security', icon: ShieldCheck },
  { id: 'privacy', label: 'Privacy', icon: Ban },
  { id: 'devices', label: 'Devices', icon: Laptop },
  { id: 'connections', label: 'Connections', icon: Link2 },
  { id: 'notifications', label: 'Notifications', icon: Bell },
  { id: 'appearance', label: 'Appearance', icon: Palette },
  { id: 'danger', label: 'Danger zone', icon: Trash2 },
];

function getError(error) {
  if (error instanceof Error && !error.response && !error.request) {
    return error.message;
  }

  return getApiErrorMessage(error);
}

function Field({ label, ...props }) {
  return (
    <label className="block text-sm font-medium text-brand-dark">
      {label}
      <input
        {...props}
        id={props.id || props.name}
        name={props.name}
        className="mt-1.5 w-full rounded-lg border border-brand-border bg-brand-background px-3 py-2.5 text-sm text-brand-text outline-none focus:border-brand-orange"
      />
    </label>
  );
}

function decodeBase64Url(value) {
  const normalized = value.replace(/-/g, '+').replace(/_/g, '/');
  const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=');
  const binary = window.atob(padded);

  return Uint8Array.from(binary, (character) => character.charCodeAt(0));
}

function encodeBase64Url(buffer) {
  const bytes = new Uint8Array(buffer);
  let binary = '';

  bytes.forEach((byte) => {
    binary += String.fromCharCode(byte);
  });

  return window.btoa(binary)
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/g, '');
}

export default function AccountPage() {
  const { toast, confirm, prompt } = useFeedback();
  const queryClient = useQueryClient();
  const { user, loading, refreshUser, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const requestedSection = new URLSearchParams(location.search).get('section');

  const [active, setActive] = useState(
    requestedSection === 'profile' ||
    requestedSection === 'security' ||
    requestedSection === 'privacy' ||
    requestedSection === 'devices' ||
    requestedSection === 'connections' ||
    requestedSection === 'notifications' ||
    requestedSection === 'appearance' ||
    requestedSection === 'danger'
      ? requestedSection
      : null
  );

  const [settingsSearch, setSettingsSearch] = useState('');
  const [settingsSearchFocused, setSettingsSearchFocused] = useState(false);
  const [mobileListOpen, setMobileListOpen] = useState(true);
  const [accountExpanded, setAccountExpanded] = useState(true);

  const [passwordEditOpen, setPasswordEditOpen] = useState(false);
  const [totpSetupOpen, setTotpSetupOpen] = useState(false);
  const [otpVerificationOpen, setOtpVerificationOpen] = useState(false);
  const [passkeyManagementOpen, setPasskeyManagementOpen] = useState(false);

  const [editingField, setEditingField] = useState(null);
  const [emailChangeOpen, setEmailChangeOpen] = useState(false);
  const [aboutSection, setAboutSection] = useState('overview');
  const [addressEditorOpen, setAddressEditorOpen] = useState(false);
  const [addressForm, setAddressForm] = useState({
    fullName: '', phone: '', addressLine: '', area: '', city: '', district: '',
    division: '', postalCode: '', country: 'Bangladesh', isDefault: true
  });

  const [photoUploading, setPhotoUploading] = useState(false);
  const photoInputRef = useRef(null);

  const addressesQuery = useQuery({
    queryKey: ['addresses'],
    queryFn: getAddresses,
    enabled: Boolean(user?.id) && active === 'profile',
  });
  const savedAddresses = Array.isArray(addressesQuery.data) ? addressesQuery.data : [];
  const blockedUsersQuery = useQuery({
    queryKey: ['marketplace-blocked-users'],
    queryFn: getBlockedMarketplaceUsers,
    enabled: Boolean(user?.id) && active === 'privacy',
  });
  const blockedUsers = Array.isArray(blockedUsersQuery.data) ? blockedUsersQuery.data : [];
  const defaultAddress = savedAddresses.find((address) => address.isDefault) || null;

  useEffect(() => {
    const section = new URLSearchParams(location.search).get('section');

    if (section === 'profile' || sections.some((item) => item.id === section)) {
      setActive(section);
      setMobileListOpen(false);
    } else if (!section) {
      setActive(null);
      setMobileListOpen(true);
    }
  }, [location.search]);

  const [busy, setBusy] = useState(false);

  const [profile, setProfile] = useState({
    username: user?.username ?? '',
    avatarUrl: user?.avatarUrl ?? '',
    name: user?.name ?? '',
    phone: user?.phone ?? ''
  });

  const [password, setPassword] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: ''
  });

  const [emailForm, setEmailForm] = useState({
    newEmail: '',
    currentPassword: ''
  });

  const [emailOtp, setEmailOtp] = useState('');

  const [totp, setTotp] = useState(null);
  const [totpCode, setTotpCode] = useState('');
  const [totpPassword, setTotpPassword] = useState('');
  const [totpSetupPassword, setTotpSetupPassword] = useState('');

  const [otpSetup, setOtpSetup] = useState({
    channel: 'EMAIL',
    password: '',
    code: ''
  });

  const [sessions, setSessions] = useState([]);
  const [passkeys, setPasskeys] = useState([]);
  const [pendingPasskeyOptions, setPendingPasskeyOptions] = useState(null);

  const [providers, setProviders] = useState([]);
  const [googleLinkPassword, setGoogleLinkPassword] = useState('');
  const [connectionEditProvider, setConnectionEditProvider] = useState(null);

  const [theme, setTheme] = useState(user?.themePreference || 'SYSTEM');
  const [preferences, setPreferences] = useState(null);

  const [deactivationPassword, setDeactivationPassword] = useState('');
  const [deletionRequestPassword, setDeletionRequestPassword] = useState('');
  const [deactivationOpen, setDeactivationOpen] = useState(false);
  const [deletionRequestOpen, setDeletionRequestOpen] = useState(false);

  const notify = useCallback((message, isError = false) => {
    if (!message) return;
    toast(message, { type: isError ? 'error' : 'success' });
  }, [toast]);

  const refreshAccountData = useCallback(async () => {
    const [
      sessionResult,
      connectionResult,
      preferenceResult,
      passkeyResult
    ] = await Promise.all([
      axiosClient.get('/account/sessions'),
      axiosClient.get('/account/connections'),
      getNotificationPreferences(),
      axiosClient.get('/account/passkeys'),
    ]);

    setSessions(sessionResult.data ?? []);
    setPasskeys(passkeyResult.data ?? []);
    setProviders(connectionResult.data?.linked ?? []);
    setPreferences(preferenceResult);
  }, []);

  useEffect(() => {
    if (!user?.id) return undefined;

    let activeEffect = true;

    Promise.all([refreshAccountData()]).catch((err) => {
      if (activeEffect) notify(getError(err), true);
    });

    return () => {
      activeEffect = false;
    };
  }, [user?.id, refreshAccountData, notify]);

  useEffect(() => {
    setProfile({
      username: user?.username ?? '',
      avatarUrl: user?.avatarUrl ?? '',
      name: user?.name ?? '',
      phone: user?.phone ?? ''
    });

    setTheme(user?.themePreference || 'SYSTEM');
  }, [
    user?.username,
    user?.avatarUrl,
    user?.themePreference,
    user?.name,
    user?.phone
  ]);

  useEffect(() => {
    const root = document.documentElement;
    const prefersDark = window.matchMedia?.('(prefers-color-scheme: dark)').matches;

    root.classList.toggle(
      'dark',
      theme === 'DARK' || (theme === 'SYSTEM' && prefersDark)
    );

    root.dataset.theme = theme.toLowerCase();
  }, [theme]);

  const submit = async (action) => {
    setBusy(true);
    notify('');

    try {
      await action();
      return true;
    } catch (err) {
      notify(getError(err), true);
      return false;
    } finally {
      setBusy(false);
    }
  };

  const saveProfile = () => submit(async () => {
    await axiosClient.put('/account/profile', profile);
    await refreshUser();
    notify('Profile updated.');
  });

  const uploadProfilePhoto = async (event) => {
    const file = event.target.files?.[0];

    if (!file) return;

    if (
      !['image/jpeg', 'image/png', 'image/webp', 'image/avif'].includes(file.type) ||
      file.size > 5 * 1024 * 1024
    ) {
      notify('Choose a JPG, PNG, WEBP or AVIF image up to 5 MB.', true);
      event.target.value = '';
      return;
    }

    setPhotoUploading(true);
    notify('');

    try {
      const formData = new FormData();
      formData.append('file', file);

      const { data } = await axiosClient.post(
        '/account/profile-photo',
        formData,
        {
          headers: { 'Content-Type': 'multipart/form-data' }
        }
      );

      setProfile((current) => ({
        ...current,
        avatarUrl: data.url
      }));

      await refreshUser();
      notify('Profile photo updated.');
    } catch (err) {
      notify(getError(err), true);
    } finally {
      setPhotoUploading(false);
      event.target.value = '';
    }
  };

  const changePassword = () => submit(async () => {
    if (password.newPassword.length < 12 || password.newPassword.length > 72) {
      throw new Error('Password must be 12–72 characters (BCrypt byte limit applies).');
    }

    if (password.newPassword !== password.confirmPassword) {
      throw new Error('New passwords do not match.');
    }

    await axiosClient.put('/users/change-password', {
      currentPassword: password.currentPassword,
      newPassword: password.newPassword
    });

    setPassword({
      currentPassword: '',
      newPassword: '',
      confirmPassword: ''
    });

    await logout();
    navigate('/login', { replace: true });
  });

  // Email change API logic kept unchanged.
  const requestEmailChange = () => submit(async () => {
    await axiosClient.post('/account/email-change', emailForm);
    notify('A verification code was sent to your new email address.');
  });

  const verifyEmailChange = () => submit(async () => {
    await axiosClient.post('/account/email-change/verify', {
      code: emailOtp
    });

    setEmailOtp('');
    setEmailForm({
      newEmail: '',
      currentPassword: ''
    });

    await logout();
    navigate('/login', { replace: true });
  });

  const startTotp = () => submit(async () => {
    const { data } = await axiosClient.post(
      '/account/two-factor/totp/setup',
      {
        currentPassword: totpSetupPassword
      }
    );

    setTotp(data);
    setTotpCode('');
    setTotpSetupPassword('');
  });

  const confirmTotp = () => submit(async () => {
    await axiosClient.post('/account/two-factor/totp/confirm', {
      code: totpCode
    });

    setTotp(null);
    setTotpCode('');

    await refreshUser();
    notify('Authenticator-based two-factor authentication enabled.');
  });

  const disableTotp = () => submit(async () => {
    await axiosClient.delete('/account/two-factor/totp', {
      data: {
        currentPassword: totpPassword,
        code: totpCode
      }
    });

    setTotpCode('');
    setTotpPassword('');

    await refreshUser();
    notify('Authenticator-based two-factor authentication disabled.');
  });

  const requestOtpSetup = () => submit(async () => {
    await axiosClient.post('/account/two-factor/otp/request', {
      channel: otpSetup.channel,
      currentPassword: otpSetup.password
    });

    notify(`Verification code sent using ${otpSetup.channel.toLowerCase()}.`);
  });

  const confirmOtpSetup = () => submit(async () => {
    await axiosClient.post('/account/two-factor/otp/confirm', {
      channel: otpSetup.channel,
      code: otpSetup.code
    });

    setOtpSetup((v) => ({
      ...v,
      password: '',
      code: ''
    }));

    await refreshUser();
    notify(`${otpSetup.channel} sign-in verification enabled.`);
  });

  const disableOtp = (channel) => submit(async () => {
    const currentPassword = await prompt({
      title: 'Disable sign-in verification',
      message: 'Confirm your current password to continue.',
      label: 'Current password',
      inputType: 'password',
      confirmLabel: 'Continue',
      required: true,
    });

    if (!currentPassword) return;

    await axiosClient.delete(`/account/two-factor/otp/${channel}`, {
      data: { currentPassword }
    });

    await refreshUser();
    notify(`${channel} sign-in verification disabled.`);
  });

  const registerPasskey = () => submit(async () => {
    if (!window.PublicKeyCredential || !navigator.credentials?.create) {
      throw new Error('This browser does not support passkeys.');
    }

    const currentPassword = await prompt({
      title: 'Register a passkey',
      message: 'Confirm your current password to continue.',
      label: 'Current password',
      inputType: 'password',
      confirmLabel: 'Continue',
      required: true,
    });

    if (!currentPassword) return;

    const { data: options } = await axiosClient.post(
      '/account/passkeys/registration/options',
      { currentPassword }
    );

    setPendingPasskeyOptions(options);
    notify('Passkey setup is ready. Continue to create the passkey on this device.');
  });

  const completePasskeyRegistration = () => submit(async () => {
    if (!pendingPasskeyOptions) return;

    const options = pendingPasskeyOptions;

    const publicKey = {
      ...options,
      challenge: decodeBase64Url(options.challenge),
      user: {
        ...options.user,
        id: decodeBase64Url(options.user.id)
      },
      excludeCredentials: (options.excludeCredentials ?? []).map((item) => ({
        ...item,
        id: decodeBase64Url(item.id)
      }))
    };

    const credential = await navigator.credentials.create({ publicKey });

    if (!credential) {
      throw new Error('Passkey registration was cancelled.');
    }

    const label = (await prompt({
      title: 'Name your passkey',
      message: 'Choose a name to recognize this device later.',
      label: 'Passkey name',
      defaultValue: 'This device',
      confirmLabel: 'Save name',
    }))?.trim() || 'Passkey';

    await axiosClient.post('/account/passkeys/registration/verify', {
      credentialId: encodeBase64Url(credential.rawId),
      clientDataJson: encodeBase64Url(credential.response.clientDataJSON),
      attestationObject: encodeBase64Url(credential.response.attestationObject),
      label
    });

    setPendingPasskeyOptions(null);

    await refreshAccountData();
    notify('Passkey registered successfully.');
  });

  const removePasskey = (id) => submit(async () => {
    const currentPassword = await prompt({
      title: 'Remove passkey',
      message: 'Confirm your current password to remove this passkey.',
      label: 'Current password',
      inputType: 'password',
      confirmLabel: 'Remove passkey',
      destructive: true,
      required: true,
    });

    if (!currentPassword) return;

    await axiosClient.delete(`/account/passkeys/${id}`, {
      data: { currentPassword }
    });

    await refreshAccountData();
    notify('Passkey removed.');
  });

  const revokeSession = (id) => submit(async () => {
    await axiosClient.delete(`/account/sessions/${id}`);
    await refreshAccountData();
    notify('Session revoked.');
  });

  const revokeOthers = () => submit(async () => {
    const { data } = await axiosClient.post('/account/sessions/revoke-others');

    await refreshAccountData();
    notify(`${data.revoked} other session(s) signed out.`);
  });

  const saveTheme = (value) => submit(async () => {
    await axiosClient.put('/account/appearance', {
      theme: value
    });

    setTheme(value);
    await refreshUser();
    notify('Appearance preference saved.');
  });

  const savePreferences = () => submit(async () => {
    const updated = await updateNotificationPreferences(preferences);
    setPreferences(updated);
    notify('Notification preferences saved.');
  });

  const deactivate = () => submit(async () => {
    await axiosClient.post('/account/deactivation', {
      currentPassword: deactivationPassword
    });

    await logout();
    navigate('/login', { replace: true });
  });

  const requestDeletion = () => submit(async () => {
    await axiosClient.post('/account/deletion-request', {
      currentPassword: deletionRequestPassword
    });

    await logout();
    navigate('/login', { replace: true });
  });

  const roleLabel = useMemo(
    () => user?.roles?.join(', ') || '—',
    [user?.roles]
  );

  if (loading || !user?.id) {
    return (
      <div className="mx-auto max-w-6xl px-4 py-16 text-sm text-brand-muted">
        Loading account…
      </div>
    );
  }

  return (
    <main className="min-h-[calc(100vh-7rem)] bg-[#f0f2f5] px-0 py-0 text-[#1c1e21]">
      <div className="mx-auto max-w-360 px-0 sm:px-4 lg:px-6">
        <div
          className={`px-5 pb-5 pt-7 sm:px-6 lg:pt-9 ${
            active === 'profile' ? 'hidden lg:block' : ''
          }`}
        >
          <h1 className="text-2xl font-bold tracking-tight text-[#1c1e21] sm:text-3xl">
            Settings &amp; privacy
          </h1>
        </div>

        <div className="grid gap-4 lg:min-h-[calc(100vh-13rem)] lg:grid-cols-[340px_minmax(0,1fr)]">
          <aside
            className={`border-y border-[#dddfe2] bg-white px-4 py-4 sm:rounded-2xl sm:border sm:p-4 lg:sticky lg:top-24 lg:h-[calc(100dvh-6rem)] lg:self-start lg:overflow-hidden ${
              !mobileListOpen ? 'hidden lg:block' : ''
            }`}
          >
            <div className="flex flex-col lg:h-full lg:min-h-0">
              <div className="mb-5 flex shrink-0 items-center gap-2 rounded-full bg-[#f0f2f5] px-3">
                <Search size={18} className="shrink-0 text-[#65676b]" />

                <input
                  type="text"
                  role="searchbox"
                  name="settings-query"
                  value={settingsSearch}
                  onChange={(event) => setSettingsSearch(event.target.value)}
                  onFocus={() => setSettingsSearchFocused(true)}
                  placeholder="Search settings"
                  autoComplete="off"
                  autoCorrect="off"
                  autoCapitalize="none"
                  spellCheck={false}
                  readOnly={!settingsSearchFocused}
                  data-lpignore="true"
                  data-1p-ignore="true"
                  data-form-type="other"
                  className="h-11 min-w-0 flex-1 bg-transparent text-sm outline-none"
                />
              </div>

              <div className="lg:min-h-0 lg:flex-1 lg:overflow-y-auto lg:overscroll-contain lg:pr-1">
                <section>
                  <h2 className="mb-2 px-2 text-base font-bold">
                    Your account
                  </h2>

                  <button
                    type="button"
                    onClick={() => setAccountExpanded((v) => !v)}
                    className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold ${
                      active === 'account'
                        ? 'bg-[#e7f3ff] text-[#0866ff]'
                        : 'hover:bg-[#f0f2f5]'
                    }`}
                  >
                    <UserRound size={21} />
                    <span className="flex-1">Account</span>
                    <ChevronRight
                      size={17}
                      className={`transition-transform ${
                        accountExpanded ? 'rotate-90' : ''
                      }`}
                    />
                  </button>

                  {accountExpanded && (
                    <div className="ml-5 mt-1 space-y-1 border-l-2 border-[#e4e6eb] pl-3">
                      {[
                        { id: 'profile', label: 'Profile information' },
                        { id: 'security', label: 'Password and security' },
                        { id: 'devices', label: 'Devices and sessions' },
                        { id: 'connections', label: 'Connected accounts' }
                      ]
                        .filter((x) =>
                          x.label.toLowerCase().includes(settingsSearch.toLowerCase())
                        )
                        .map((x) => (
                          <button
                            key={x.id}
                            type="button"
                            onClick={() => {
                              setActive(x.id);
                              setMobileListOpen(false);
                            }}
                            className={`w-full rounded-lg px-3 py-2.5 text-left text-sm font-medium ${
                              active === x.id
                                ? 'bg-[#e7f3ff] text-[#0866ff]'
                                : 'text-[#606770] hover:bg-[#f0f2f5]'
                            }`}
                          >
                            {x.label}
                          </button>
                        ))}
                    </div>
                  )}
                </section>


              <section className="mt-5">
                <h2 className="mb-2 px-2 text-base font-bold">Privacy</h2>
                <button
                  type="button"
                  onClick={() => { setActive('privacy'); setMobileListOpen(false); }}
                  className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold ${active === 'privacy' ? 'bg-[#e7f3ff] text-[#0866ff]' : 'hover:bg-[#f0f2f5]'}`}
                >
                  <Ban size={21} />
                  <span className="flex-1">Blocked users</span>
                  <ChevronRight size={17} />
                </button>
              </section>

              <section className="mt-5">
                <h2 className="mb-3 px-2 text-base font-bold">
                  Preferences
                </h2>

                <div className="space-y-2">
                  {sections
                    .filter((x) =>
                      ['notifications', 'appearance'].includes(x.id)
                    )
                    .map(({ id, label, icon: Icon }) => (
                      <button
                        key={id}
                        type="button"
                        onClick={() => {
                          setActive(id);
                          setMobileListOpen(false);
                        }}
                        className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold ${
                          active === id
                            ? 'bg-[#e7f3ff] text-[#0866ff]'
                            : 'hover:bg-[#f0f2f5]'
                        }`}
                      >
                        <Icon size={21} />
                        {label}
                      </button>
                    ))}
                </div>
              </section>


                <section className="mt-5">
                  <h2 className="mb-2 px-2 text-base font-bold">
                    Account actions
                  </h2>

                  {sections
                    .filter((x) => x.id === 'danger')
                    .map(({ id, label, icon: Icon }) => (
                      <button
                        key={id}
                        type="button"
                        onClick={() => {
                          setActive(id);
                          setMobileListOpen(false);
                        }}
                        className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold ${
                          active === id
                            ? 'bg-[#e7f3ff] text-[#0866ff]'
                            : 'hover:bg-[#f0f2f5]'
                        }`}
                      >
                        <Icon size={21} />
                        {label}
                      </button>
                    ))}
                </section>
              </div>
            </div>
          </aside>

          <section
            className={`min-w-0 bg-transparent px-4 pb-8 sm:px-0 lg:pt-4 ${
              mobileListOpen && active ? 'hidden lg:block' : 'block'
            }`}
          >

            {!user.localPasswordSet && (
              <div className="mb-4 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
                Some account security actions require a local password.{' '}
                <Link to="/forgot-password" className="font-semibold underline">
                  Set or recover your password
                </Link>{' '}
                before continuing.
              </div>
            )}

            {!active && (
              <div className="hidden min-h-[min(65vh,620px)] items-center justify-center px-4 py-10 md:flex">
                <div className="w-full max-w-lg rounded-2xl border border-[#dddfe2] bg-white px-6 py-10 text-center shadow-sm sm:px-10">
                  <span className="mx-auto flex size-14 items-center justify-center rounded-2xl bg-[#e7f3ff] text-[#0866ff]">
                    <Settings size={27} />
                  </span>

                  <h2 className="mt-5 text-xl font-bold text-[#1c1e21]">
                    Choose a setting to get started
                  </h2>

                  <p className="mt-2 text-sm leading-6 text-[#65676b]">
                    Select an option from the Settings &amp; privacy menu to view and
                    manage your account preferences here.
                  </p>
                </div>
              </div>
            )}

            {/* PROFILE / ABOUT */}
            {active === 'profile' && (
              <div className="space-y-4">
                <div className="overflow-hidden rounded-2xl border border-[#dddfe2] bg-white">
                  <div className="relative flex min-h-40 items-center gap-4 bg-linear-to-r from-[#e7f0ff] via-[#edf4ff] to-[#dbeafe] px-5 py-7 sm:min-h-48 sm:px-8">
                    {profile.avatarUrl ? (
                      <img src={profile.avatarUrl} alt="Profile" className="size-20 shrink-0 rounded-full border-4 border-white object-cover shadow-sm sm:size-24" />
                    ) : (
                      <span className="flex size-20 shrink-0 items-center justify-center rounded-full border-4 border-white bg-[#dbeafe] text-[#64748b] shadow-sm sm:size-24">
                        <UserRound size={38} />
                      </span>
                    )}
                    <div className="min-w-0">
                      <h2 className="wrap-break-word text-2xl font-bold text-[#1c1e21] sm:text-3xl">{profile.name || user.name || 'Your profile'}</h2>
                      <p className="mt-1 text-sm text-[#52627a]">{profile.username ? `@${profile.username}` : 'Your account profile'}</p>
                    </div>
                    <input ref={photoInputRef} type="file" id="profile-photo" name="profile-photo" accept="image/jpeg,image/png,image/webp,image/avif" onChange={uploadProfilePhoto} className="hidden" />
                    <button type="button" disabled={photoUploading} onClick={() => photoInputRef.current?.click()} className="absolute bottom-3 right-3 inline-flex items-center gap-2 rounded-lg border border-white bg-white/90 px-3 py-2 text-xs font-semibold text-[#0866ff] shadow-sm disabled:opacity-50">
                      {photoUploading ? <LoaderCircle size={15} className="animate-spin" /> : <Pencil size={15} />}
                      {photoUploading ? 'Uploading…' : 'Edit photo'}
                    </button>
                  </div>
                  <div className="flex gap-6 border-t border-[#e4e6eb] px-5 sm:px-8">
                    <span className="border-b-[3px] border-[#0866ff] px-1 py-3 text-sm font-bold text-[#0866ff]">About</span>
                  </div>
                </div>

                <div className="grid gap-4 md:grid-cols-[230px_minmax(0,1fr)]">
                  <aside className="h-fit rounded-2xl border border-[#dddfe2] bg-white p-3">
                    <h3 className="px-3 py-2 text-lg font-bold text-[#1c1e21]">About</h3>
                    {[
                      { id: 'overview', label: 'Overview', icon: UserRound },
                      { id: 'contact', label: 'Contact information', icon: Mail },
                      { id: 'basic', label: 'Basic information', icon: CalendarDays },
                      { id: 'address', label: 'Default address', icon: MapPin },
                    ].map(({ id, label, icon: Icon }) => (
                      <button key={id} type="button" onClick={() => setAboutSection(id)} className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-semibold transition ${aboutSection === id ? 'bg-[#e7f3ff] text-[#0866ff]' : 'text-[#303846] hover:bg-[#f0f2f5]'}`}>
                        <Icon size={19} />
                        <span>{label}</span>
                      </button>
                    ))}
                  </aside>

                  <section className="min-w-0 rounded-2xl border border-[#dddfe2] bg-white p-4 sm:p-6">
                    {aboutSection === 'overview' && (
                      <div className="space-y-5">
                        <h3 className="text-xl font-bold text-[#1c1e21]">Overview</h3>
                        <div className="divide-y divide-[#e4e6eb]">
                          <div className="flex items-center gap-4 py-4 first:pt-1">
                            <Mail size={21} className="shrink-0 text-[#344054]" />
                            <span className="text-sm text-[#606770]">Email</span>
                            <strong className="ml-auto max-w-[65%] break-all text-right text-sm font-semibold">{user.email || '—'}</strong>
                          </div>
                          <div className="flex items-center gap-4 py-4">
                            <Phone size={21} className="shrink-0 text-[#344054]" />
                            <span className="text-sm text-[#606770]">Phone</span>
                            <strong className="ml-auto text-right text-sm font-semibold">{profile.phone || '—'}</strong>
                          </div>
                          <div className="flex items-center gap-4 py-4">
                            <CalendarDays size={21} className="shrink-0 text-[#344054]" />
                            <span className="text-sm text-[#606770]">Member since</span>
                            <strong className="ml-auto text-right text-sm font-semibold">{user.createdAt ? new Date(user.createdAt).toLocaleDateString('en-GB', { month: 'long', year: 'numeric' }) : '—'}</strong>
                          </div>
                        </div>
                        <div className="rounded-xl border border-[#e4e6eb] p-4">
                          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                            <h4 className="font-bold">Default address</h4>
                            {defaultAddress && <span className="rounded-full bg-[#dcfce7] px-3 py-1 text-xs font-semibold text-[#15803d]">Default</span>}
                          </div>
                          {defaultAddress ? (
                            <div className="flex gap-3">
                              <House size={21} className="mt-1 shrink-0 text-[#344054]" />
                              <div className="min-w-0 text-sm">
                                <p className="font-semibold">{defaultAddress.fullName}</p>
                                <p className="mt-1 wrap-break-word text-[#606770]">{[defaultAddress.addressLine, defaultAddress.area, defaultAddress.city, defaultAddress.district, defaultAddress.division, defaultAddress.postalCode, defaultAddress.country].filter(Boolean).join(', ')}</p>
                                <p className="mt-2 text-[#606770]">{defaultAddress.phone}</p>
                                <button type="button" onClick={() => { setAboutSection('address'); setAddressForm({ ...defaultAddress, isDefault: true }); setAddressEditorOpen(true); }} className="mt-3 inline-flex items-center gap-2 rounded-lg border border-[#d0d7e2] px-3 py-2 font-semibold text-[#0866ff] hover:bg-[#f7faff]">
                                  <Pencil size={15} /> Edit default address
                                </button>
                              </div>
                            </div>
                          ) : (
                            <p className="text-sm text-[#65676b]">No default address added yet.</p>
                          )}
                        </div>
                      </div>
                    )}

                    {aboutSection === 'contact' && (
                      <div className="space-y-4">
                        <h3 className="text-xl font-bold">Contact information</h3>
                        <div className="divide-y divide-[#e4e6eb] rounded-xl border border-[#e4e6eb]">
                          <div className="space-y-4 p-4">
                            <div className="flex flex-wrap items-center justify-between gap-3">
                              <div><p className="text-xs text-[#65676b]">Email address</p><p className="mt-1 break-all text-sm font-semibold">{user.email || '—'}</p></div>
                              <button type="button" onClick={() => { setEmailChangeOpen((open) => !open); setEmailForm({ newEmail: '', currentPassword: '' }); setEmailOtp(''); }} className="text-sm font-semibold text-[#0866ff]">{emailChangeOpen ? 'Cancel' : 'Edit'}</button>
                            </div>
                            {emailChangeOpen && (
                              <div className="rounded-xl border border-[#dddfe2] bg-[#f7f8fa] p-4">
                                <h4 className="font-semibold">Change email address</h4>
                                <p className="mt-1 text-sm text-[#65676b]">A verification code will be sent to your new email address.</p>
                                <div className="mt-3 grid gap-3 sm:grid-cols-2">
                                  <Field label="New email address" type="email" name="email-change-new-email" value={emailForm.newEmail} onChange={(event) => setEmailForm((value) => ({ ...value, newEmail: event.target.value }))} autoComplete="off" />
                                  <Field label="Current password" type="password" name="email-change-verification-password" value={emailForm.currentPassword} onChange={(event) => setEmailForm((value) => ({ ...value, currentPassword: event.target.value }))} autoComplete="new-password" readOnly onFocus={(event) => event.currentTarget.removeAttribute('readonly')} />
                                </div>
                                <button type="button" disabled={busy} onClick={requestEmailChange} className="mt-3 rounded-lg bg-[#0866ff] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Send verification code</button>
                                <div className="mt-3 flex flex-wrap gap-2">
                                  <input id="email-verification-code" name="email-verification-code" aria-label="Email verification code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} value={emailOtp} onChange={(event) => setEmailOtp(event.target.value.replace(/\D/g, '').slice(0, 6))} placeholder="6-digit code" className="w-36 rounded-lg border border-[#ccd0d5] px-3 py-2 text-sm" />
                                  <button type="button" disabled={busy || emailOtp.length !== 6} onClick={verifyEmailChange} className="rounded-lg bg-[#0866ff] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Verify new email</button>
                                </div>
                              </div>
                            )}
                          </div>
                          <div className="flex flex-wrap items-center justify-between gap-3 p-4">
                            <div><p className="text-xs text-[#65676b]">Phone number</p>{editingField === 'phone' ? <input id="profile-phone" name="phone" autoFocus type="tel" maxLength={20} value={profile.phone} onChange={(event) => setProfile((value) => ({ ...value, phone: event.target.value }))} className="mt-1 w-full max-w-sm rounded-lg border border-[#ccd0d5] px-3 py-2 text-sm" /> : <p className="mt-1 text-sm font-semibold">{profile.phone || '—'}</p>}</div>
                            {editingField === 'phone' ? <div className="flex gap-2"><button type="button" disabled={busy} onClick={async () => { if (await saveProfile()) setEditingField(null); }} className="rounded-lg bg-[#0866ff] px-3 py-2 text-xs font-semibold text-white">Save</button><button type="button" onClick={() => { setEditingField(null); setProfile((value) => ({ ...value, phone: user.phone || '' })); }} className="rounded-lg border px-3 py-2 text-xs font-semibold">Cancel</button></div> : <button type="button" onClick={() => setEditingField('phone')} className="text-sm font-semibold text-[#0866ff]">Edit</button>}
                          </div>
                        </div>
                      </div>
                    )}

                    {aboutSection === 'basic' && (
                      <div className="space-y-4">
                        <h3 className="text-xl font-bold">Basic information</h3>
                        <div className="divide-y divide-[#e4e6eb] rounded-xl border border-[#e4e6eb]">
                          {[
                            { key: 'name', label: 'Full name', maxLength: 100 },
                            { key: 'username', label: 'Username', maxLength: 40 },
                          ].map((item) => (
                            <div key={item.key} className="flex flex-wrap items-center justify-between gap-3 p-4">
                              <div className="min-w-0 flex-1"><p className="text-xs text-[#65676b]">{item.label}</p>{editingField === item.key ? <input id={`profile-${item.key}`} name={item.key} autoFocus maxLength={item.maxLength} value={profile[item.key] || ''} onChange={(event) => setProfile((value) => ({ ...value, [item.key]: event.target.value }))} className="mt-1 w-full max-w-md rounded-lg border border-[#ccd0d5] px-3 py-2 text-sm" /> : <p className="mt-1 break-all text-sm font-semibold">{profile[item.key] || '—'}</p>}</div>
                              {editingField === item.key ? <div className="flex gap-2"><button type="button" disabled={busy} onClick={async () => { if (await saveProfile()) setEditingField(null); }} className="rounded-lg bg-[#0866ff] px-3 py-2 text-xs font-semibold text-white">Save</button><button type="button" onClick={() => { setEditingField(null); setProfile((value) => ({ ...value, [item.key]: user[item.key] || '' })); }} className="rounded-lg border px-3 py-2 text-xs font-semibold">Cancel</button></div> : <button type="button" onClick={() => setEditingField(item.key)} className="text-sm font-semibold text-[#0866ff]">Edit</button>}
                            </div>
                          ))}
                        </div>
                        <div className="grid gap-3 rounded-xl border border-[#e4e6eb] p-4 text-sm sm:grid-cols-2">
                          <p><span className="text-[#65676b]">Account created:</span> {user.createdAt ? new Date(user.createdAt).toLocaleDateString('en-GB') : '—'}</p>
                          <p><span className="text-[#65676b]">Account status:</span> {user.accountStatus || '—'}</p>
                          <p><span className="text-[#65676b]">Role:</span> {roleLabel}</p>
                          <p><span className="text-[#65676b]">Email verified:</span> {user.emailVerifiedAt ? 'Yes' : 'No'}</p>
                        </div>
                      </div>
                    )}

                    {aboutSection === 'address' && (
                      <div className="space-y-4">
                        <div className="flex flex-wrap items-center justify-between gap-3">
                          <h3 className="text-xl font-bold">Default address</h3>
                          {defaultAddress && !addressEditorOpen && <span className="rounded-full bg-[#dcfce7] px-3 py-1 text-xs font-semibold text-[#15803d]">Default</span>}
                        </div>
                        {addressesQuery.isLoading ? <p className="text-sm text-[#65676b]">Loading address…</p> : addressesQuery.isError ? <div className="rounded-xl bg-red-50 p-4 text-sm text-red-700">Could not load your saved address. <button type="button" onClick={() => addressesQuery.refetch()} className="font-semibold underline">Try again</button></div> : defaultAddress && !addressEditorOpen ? (
                          <div className="rounded-xl border border-[#e4e6eb] p-4">
                            <div className="flex gap-3"><MapPin size={22} className="mt-1 shrink-0 text-[#344054]" /><div className="min-w-0 text-sm"><p className="font-semibold">{defaultAddress.fullName}</p><p className="mt-1 wrap-break-word text-[#606770]">{[defaultAddress.addressLine, defaultAddress.area, defaultAddress.city, defaultAddress.district, defaultAddress.division, defaultAddress.postalCode, defaultAddress.country].filter(Boolean).join(', ')}</p><p className="mt-2 text-[#606770]">{defaultAddress.phone}</p></div></div>
                            <button type="button" onClick={() => { setAddressForm({ ...defaultAddress, isDefault: true }); setAddressEditorOpen(true); }} className="mt-4 inline-flex items-center gap-2 rounded-lg border border-[#d0d7e2] px-4 py-2 text-sm font-semibold text-[#0866ff] hover:bg-[#f7faff]"><Pencil size={15} /> Edit default address</button>
                          </div>
                        ) : !addressEditorOpen ? (
                          <div className="rounded-xl border border-dashed border-[#cbd5e1] p-6 text-center"><MapPin size={28} className="mx-auto text-[#94a3b8]" /><p className="mt-2 font-semibold">No default address added</p><p className="mt-1 text-sm text-[#65676b]">Add an address to use it automatically at checkout.</p><button type="button" onClick={() => { setAddressForm({ fullName: profile.name || user.name || '', phone: profile.phone || user.phone || '', addressLine: '', area: '', city: '', district: '', division: '', postalCode: '', country: 'Bangladesh', isDefault: true }); setAddressEditorOpen(true); }} className="mt-4 rounded-lg bg-[#0866ff] px-4 py-2.5 text-sm font-semibold text-white">Add default address</button></div>
                        ) : null}

                        {addressEditorOpen && (
                          <form onSubmit={async (event) => {
                            event.preventDefault();
                            const saved = await submit(async () => {
                              const payload = { ...addressForm, isDefault: true };
                              if (defaultAddress?.id) {
                                await updateAddress({ id: defaultAddress.id, address: payload });
                                await setDefaultAddress(defaultAddress.id);
                              } else {
                                const created = await createAddress(payload);
                                if (created?.id) await setDefaultAddress(created.id);
                              }
                              await queryClient.invalidateQueries({ queryKey: ['addresses'] });
                              await queryClient.refetchQueries({ queryKey: ['addresses'], type: 'active' });
                              notify('Default address saved.');
                            });
                            if (saved) setAddressEditorOpen(false);
                          }} className="space-y-3 rounded-xl border border-[#e4e6eb] bg-[#f8fafc] p-4">
                            <div className="grid gap-3 sm:grid-cols-2">
                              {[
                                ['fullName', 'Full name'], ['phone', 'Phone number'], ['addressLine', 'Address'], ['area', 'Area / Locality'], ['city', 'City'], ['district', 'District'], ['division', 'Division'], ['postalCode', 'Postal code'], ['country', 'Country'],
                              ].map(([key, label]) => <label key={key} className="block text-sm font-medium text-[#344054]">{label}<input id={`address-${key}`} name={`address-${key}`} required={['fullName', 'phone', 'addressLine', 'city', 'district', 'division', 'country'].includes(key)} value={addressForm[key] || ''} onChange={(event) => setAddressForm((value) => ({ ...value, [key]: event.target.value }))} maxLength={key === 'phone' ? 20 : 160} className="mt-1.5 w-full rounded-lg border border-[#cbd5e1] bg-white px-3 py-2.5 text-sm outline-none focus:border-[#0866ff]" /></label>)}
                            </div>
                            <p className="text-xs text-[#64748b]">This address will be saved as your default delivery address.</p>
                            <div className="flex flex-wrap gap-2"><button type="submit" disabled={busy} className="inline-flex items-center gap-2 rounded-lg bg-[#0866ff] px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50">{busy && <LoaderCircle size={15} className="animate-spin" />} Save default address</button><button type="button" disabled={busy} onClick={() => setAddressEditorOpen(false)} className="rounded-lg border border-[#cbd5e1] px-4 py-2.5 text-sm font-semibold text-[#344054]">Cancel</button></div>
                          </form>
                        )}
                      </div>
                    )}
                  </section>
                </div>
              </div>
            )}

            {/* SECURITY */}
            {active === 'security' && (
              <div className="space-y-2">
                <header className="mb-2 border-b border-brand-border pb-5">
                  <div className="flex items-center gap-3">
                    <span className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-orange-50 text-brand-orange">
                      <ShieldCheck size={23} />
                    </span>
                    <div>
                      <h2 className="text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
                        Password and security
                      </h2>
                      <p className="mt-1 text-sm text-brand-muted">
                        Manage your password and the security methods that help protect your account.
                      </p>
                    </div>
                  </div>
                </header>

                {!user.localPasswordSet && (
                  <p className="rounded-lg bg-amber-50 p-3 text-sm text-amber-800">
                    This account currently uses Google sign-in only. Use{' '}
                    <Link to="/forgot-password" className="font-semibold underline">
                      Forgot password
                    </Link>{' '}
                    to set a local password before enabling authenticator security
                    or disconnecting Google.
                  </p>
                )}

                <div className="rounded-xl border border-brand-border bg-white p-4 shadow-sm sm:p-5">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div className="min-w-0">
                      <h3 className="text-base font-semibold text-brand-dark">
                        Change password
                      </h3>
                      <p className="mt-1 text-sm text-brand-muted">
                        Update your account password.
                      </p>
                    </div>

                    <button
                      type="button"
                      onClick={() => setPasswordEditOpen((v) => !v)}
                      className="inline-flex shrink-0 items-center justify-center rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface"
                    >
                      {passwordEditOpen ? 'Close password form' : 'Change password'}
                    </button>
                  </div>

                  {passwordEditOpen && (
                    <div className="mt-3">
                      <div className="grid gap-3 sm:grid-cols-2">
                        <Field
                          label="Current password"
                          type="password"
                          value={password.currentPassword}
                          onChange={(e) =>
                            setPassword((v) => ({
                              ...v,
                              currentPassword: e.target.value
                            }))
                          }
                          autoComplete="current-password"
                        />

                        <Field
                          label="New password"
                          type="password"
                          value={password.newPassword}
                          onChange={(e) =>
                            setPassword((v) => ({
                              ...v,
                              newPassword: e.target.value
                            }))
                          }
                          autoComplete="new-password"
                        />

                        <Field
                          label="Confirm new password"
                          type="password"
                          value={password.confirmPassword}
                          onChange={(e) =>
                            setPassword((v) => ({
                              ...v,
                              confirmPassword: e.target.value
                            }))
                          }
                          autoComplete="new-password"
                        />
                      </div>

                      <div className="mt-3 flex gap-2">
                        <button
                          type="button"
                          disabled={busy}
                          onClick={async () => {
                            const ok = await changePassword();

                            if (ok) setPasswordEditOpen(false);
                          }}
                          className="rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
                        >
                          Update password
                        </button>

                        <button
                          type="button"
                          onClick={() => {
                            setPasswordEditOpen(false);
                            setPassword({
                              currentPassword: '',
                              newPassword: '',
                              confirmPassword: ''
                            });
                          }}
                          className="rounded-lg border border-brand-border px-4 py-2 text-sm font-semibold"
                        >
                          Cancel
                        </button>
                      </div>
                    </div>
                  )}
                </div>

                <div className="rounded-2xl border border-brand-border bg-white p-5 shadow-sm">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                      <h3 className="font-semibold text-brand-dark">
                        Authenticator App (Two-Factor Authentication)
                      </h3>
                      <p className="mt-1 text-sm text-brand-muted">
                        Use an authenticator app to add an extra layer of security to your account. You'll need a 6-digit verification code when signing in.
                      </p>
                    </div>

                    <span
                      className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                        user.totpEnabled
                          ? 'bg-green-50 text-green-700'
                          : 'bg-brand-surface text-brand-muted'
                      }`}
                    >
                      {user.totpEnabled ? 'Enabled' : 'Disabled'}
                    </span>
                  </div>

                  {!totp && !user.totpEnabled && (
                    <button
                      type="button"
                      onClick={() => setTotpSetupOpen((v) => !v)}
                      className="mt-3 inline-flex items-center justify-center rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface"
                    >
                      {user.totpEnabled ? 'Manage authenticator' : 'Set up authenticator'}
                    </button>
                  )}

                  {totpSetupOpen && !user.totpEnabled && !totp && (
                    <div className="mt-3 flex flex-wrap gap-2">
                      <input
                        id="totp-setup-password"
                        name="totp-setup-password"
                        type="password"
                        value={totpSetupPassword}
                        onChange={(e) => setTotpSetupPassword(e.target.value)}
                        placeholder="Confirm current password"
                        autoComplete="current-password"
                        className="w-full max-w-xs rounded-lg border border-brand-border px-3 py-2 text-sm"
                      />

                      <button
                        type="button"
                        disabled={busy || !totpSetupPassword}
                        onClick={startTotp}
                        className="rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white"
                      >
                        Continue setup
                      </button>

                      <button
                        type="button"
                        onClick={() => {
                          setTotpSetupOpen(false);
                          setTotpSetupPassword('');
                        }}
                        className="rounded-lg border border-brand-border px-4 py-2 text-sm"
                      >
                        Cancel
                      </button>
                    </div>
                  )}

                  {totp && (
                    <div className="mt-4 rounded-lg bg-brand-surface p-4">
                      <p className="text-sm font-medium">
                        Add this account manually to your authenticator app:
                      </p>

                      <code className="mt-2 block break-all rounded bg-white p-3 text-sm">
                        {totp.secret}
                      </code>

                      <a
                        href={totp.otpauthUri}
                        className="mt-2 inline-block break-all text-xs text-brand-orange"
                      >
                        Open authenticator setup link
                      </a>

                      <div className="mt-3 flex gap-2">
                        <input
                          id="authenticator-code"
                          name="authenticator-code"
                          aria-label="Authenticator code"
                          inputMode="numeric"
                          maxLength={6}
                          value={totpCode}
                          onChange={(e) =>
                            setTotpCode(
                              e.target.value.replace(/\D/g, '').slice(0, 6)
                            )
                          }
                          placeholder="6-digit code"
                          className="w-36 rounded-lg border border-brand-border px-3 py-2 text-sm"
                        />

                        <button
                          type="button"
                          disabled={busy || totpCode.length !== 6}
                          onClick={confirmTotp}
                          className="rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
                        >
                          Confirm
                        </button>

                        <button
                          type="button"
                          onClick={() => {
                            setTotp(null);
                            setTotpSetupOpen(false);
                          }}
                          className="rounded-lg border border-brand-border px-3 py-2 text-sm"
                        >
                          Cancel
                        </button>
                      </div>
                    </div>
                  )}

                  {user.totpEnabled && (
                    <div className="mt-3">
                      <button
                        type="button"
                        onClick={() => setTotpSetupOpen((v) => !v)}
                        className="text-sm font-semibold text-brand-orange"
                      >
                        {totpSetupOpen ? 'Cancel' : 'Change / Disable'}
                      </button>

                      {totpSetupOpen && (
                        <div className="mt-3 grid gap-3 sm:grid-cols-3">
                          <Field
                            label="Current password"
                            type="password"
                            value={totpPassword}
                            onChange={(e) => setTotpPassword(e.target.value)}
                          />

                          <Field
                            label="Authenticator code"
                            inputMode="numeric"
                            value={totpCode}
                            onChange={(e) =>
                              setTotpCode(
                                e.target.value.replace(/\D/g, '').slice(0, 6)
                              )
                            }
                          />

                          <button
                            type="button"
                            disabled={busy || totpCode.length !== 6 || !totpPassword}
                            onClick={disableTotp}
                            className="self-end rounded-lg border border-red-200 px-4 py-2.5 text-sm font-semibold text-red-700"
                          >
                            Disable 2FA
                          </button>
                        </div>
                      )}
                    </div>
                  )}
                </div>

                <div className="rounded-2xl border border-brand-border bg-white p-5 shadow-sm">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div className="min-w-0">
                      <h3 className="text-base font-semibold text-brand-dark">
                        Email and SMS sign-in verification
                      </h3>
                      <p className="mt-1 text-sm text-brand-muted">
                        Use a one-time code sent to your verified email address or
                        phone number. SMS delivery requires Twilio credentials on
                        the server.
                      </p>
                    </div>

                    <button
                      type="button"
                      onClick={() => setOtpVerificationOpen((v) => !v)}
                      className="inline-flex shrink-0 items-center justify-center rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface"
                    >
                      {otpVerificationOpen ? 'Close verification settings' : 'Manage verification'}
                    </button>
                  </div>

                  {otpVerificationOpen && (
                    <div className="mt-3">
                      <div className="flex flex-wrap items-center gap-2">
                        <select
                          id="otp-verification-channel"
                          name="otp-verification-channel"
                          aria-label="Verification channel"
                          value={otpSetup.channel}
                          onChange={(e) =>
                            setOtpSetup((v) => ({
                              ...v,
                              channel: e.target.value
                            }))
                          }
                          className="rounded-lg border border-brand-border bg-brand-background px-3 py-2 text-sm"
                        >
                          <option value="EMAIL">Email OTP</option>
                          <option value="SMS">SMS OTP</option>
                        </select>

                        <input
                          id="otp-setup-password"
                          name="otp-setup-password"
                          aria-label="Current password for OTP setup"
                          type="password"
                          autoComplete="current-password"
                          value={otpSetup.password}
                          onChange={(e) =>
                            setOtpSetup((v) => ({
                              ...v,
                              password: e.target.value
                            }))
                          }
                          placeholder="Current password"
                          className="min-w-0 flex-1 rounded-lg border border-brand-border px-3 py-2 text-sm"
                        />

                        <button
                          type="button"
                          disabled={busy || !otpSetup.password}
                          onClick={requestOtpSetup}
                          className="rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold"
                        >
                          Send code
                        </button>
                      </div>

                      <div className="mt-3 flex flex-wrap gap-2">
                        <input
                          id="otp-setup-code"
                          name="otp-setup-code"
                          aria-label="Email or SMS setup code"
                          inputMode="numeric"
                          autoComplete="one-time-code"
                          maxLength={6}
                          value={otpSetup.code}
                          onChange={(e) =>
                            setOtpSetup((v) => ({
                              ...v,
                              code: e.target.value.replace(/\D/g, '').slice(0, 6)
                            }))
                          }
                          placeholder="6-digit code"
                          className="w-36 rounded-lg border border-brand-border px-3 py-2 text-sm"
                        />

                        <button
                          type="button"
                          disabled={busy || otpSetup.code.length !== 6}
                          onClick={confirmOtpSetup}
                          className="rounded-lg bg-brand-orange px-3 py-2 text-sm font-semibold text-white"
                        >
                          Verify and enable
                        </button>
                      </div>

                      <div className="mt-3 flex flex-wrap gap-2 text-xs">
                        {user.emailOtpEnabled && (
                          <span className="rounded-full bg-green-50 px-2 py-1 text-green-800">
                            Email OTP enabled{' '}
                            <button
                              type="button"
                              onClick={() => disableOtp('EMAIL')}
                              className="ml-1 underline"
                            >
                              Disable
                            </button>
                          </span>
                        )}

                        {user.smsOtpEnabled && (
                          <span className="rounded-full bg-green-50 px-2 py-1 text-green-800">
                            SMS OTP enabled{' '}
                            <button
                              type="button"
                              onClick={() => disableOtp('SMS')}
                              className="ml-1 underline"
                            >
                              Disable
                            </button>
                          </span>
                        )}
                      </div>
                    </div>
                  )}
                </div>

                <div className="rounded-2xl border border-brand-border bg-white p-5 shadow-sm">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div className="min-w-0">
                      <h3 className="text-base font-semibold text-brand-dark">
                        Passkeys (WebAuthn)
                      </h3>
                      <p className="mt-1 text-sm text-brand-muted">
                        Register a device passkey for passwordless sign-in. Use HTTPS
                        in production.
                      </p>
                      <p className="mt-2 text-sm text-brand-muted">
                        {passkeys.length
                          ? `${passkeys.length} passkey(s) registered.`
                          : 'No passkeys registered.'}
                      </p>
                    </div>

                    <button
                      type="button"
                      onClick={() => setPasskeyManagementOpen((v) => !v)}
                      className="inline-flex shrink-0 items-center justify-center rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface"
                    >
                      {passkeyManagementOpen ? 'Close passkey settings' : 'Manage passkeys'}
                    </button>
                  </div>

                  {passkeyManagementOpen && (
                    <div className="mt-3">
                      <div className="flex flex-wrap gap-2">
                        {pendingPasskeyOptions ? (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={completePasskeyRegistration}
                            className="rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
                          >
                            Continue passkey setup
                          </button>
                        ) : (
                          <button
                            type="button"
                            disabled={busy || !window.PublicKeyCredential}
                            onClick={registerPasskey}
                            className="rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
                          >
                            Add passkey
                          </button>
                        )}
                      </div>

                      <div className="mt-4 space-y-2">
                        {passkeys.map((passkey) => (
                          <div
                            key={passkey.id}
                            className="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-brand-surface p-3"
                          >
                            <div>
                              <p className="text-sm font-semibold text-brand-dark">
                                {passkey.label}
                              </p>

                              <p className="text-xs text-brand-muted">
                                Added{' '}
                                {passkey.createdAt
                                  ? new Date(passkey.createdAt).toLocaleDateString()
                                  : '—'}{' '}
                                · {passkey.algorithm}
                              </p>
                            </div>

                            <button
                              type="button"
                              disabled={busy}
                              onClick={() => removePasskey(passkey.id)}
                              className="text-xs font-semibold text-red-700 underline"
                            >
                              Remove
                            </button>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* PRIVACY / BLOCKED USERS */}
            {active === 'privacy' && (
              <div className="space-y-4">
                <header className="border-b border-[#e4e6eb] pb-5">
                  <div className="flex items-center gap-3">
                    <span className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-[#e7f3ff] text-[#0866ff]"><Ban size={23} /></span>
                    <div>
                      <h2 className="text-2xl font-bold tracking-tight text-[#1c1e21]">Blocked users</h2>
                      <p className="mt-1 text-sm text-[#65676b]">Manage people you have blocked on the marketplace. Deleting a chat does not remove someone from this list.</p>
                    </div>
                  </div>
                </header>

                <div className="overflow-hidden rounded-2xl border border-[#dddfe2] bg-white">
                  {blockedUsersQuery.isLoading ? (
                    <div className="flex items-center justify-center gap-2 p-10 text-sm text-[#65676b]"><LoaderCircle size={18} className="animate-spin" /> Loading blocked users…</div>
                  ) : blockedUsersQuery.isError ? (
                    <div className="p-6 text-sm text-red-600">Could not load blocked users. <button type="button" onClick={() => blockedUsersQuery.refetch()} className="font-semibold underline">Try again</button></div>
                  ) : blockedUsers.length === 0 ? (
                    <div className="p-10 text-center">
                      <UserX size={34} className="mx-auto text-[#98a2b3]" />
                      <h3 className="mt-3 font-semibold text-[#1c1e21]">No blocked users</h3>
                      <p className="mt-1 text-sm text-[#65676b]">People you block will appear here. You can unblock them anytime.</p>
                    </div>
                  ) : (
                    <ul className="divide-y divide-[#e4e6eb]">
                      {blockedUsers.map((blockedUser) => (
                        <li key={blockedUser.id} className="flex items-center gap-3 p-4 sm:px-5">
                          {blockedUser.avatar_url ? <img src={blockedUser.avatar_url} alt="" className="size-11 rounded-full object-cover" /> : <span className="flex size-11 items-center justify-center rounded-full bg-[#f0f2f5] text-[#667085]"><UserRound size={21} /></span>}
                          <div className="min-w-0 flex-1">
                            <p className="truncate text-sm font-semibold text-[#1c1e21]">{blockedUser.name || 'Marketplace user'}</p>
                            {blockedUser.username && <p className="truncate text-xs text-[#65676b]">@{blockedUser.username}</p>}
                          </div>
                          <button
                            type="button"
                            disabled={busy}
                            onClick={async () => {
                              const confirmed = await confirm({ title: 'Unblock this user?', message: `${blockedUser.name || 'This user'} will be able to contact you again if you accept new messages.`, confirmLabel: 'Unblock' });
                              if (!confirmed) return;
                              await submit(async () => {
                                await unblockMarketplaceUser(blockedUser.id);
                                await queryClient.invalidateQueries({ queryKey: ['marketplace-blocked-users'] });
                                await queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] });
                                notify('User unblocked.');
                              });
                            }}
                            className="shrink-0 rounded-lg border border-[#0866ff] px-3 py-2 text-xs font-semibold text-[#0866ff] hover:bg-[#e7f3ff] disabled:opacity-50"
                          >Unblock</button>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </div>
            )}

            {/* DEVICES */}
            {active === 'devices' && (
              <div>
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="text-xl font-bold text-brand-dark">
                      Devices and sessions
                    </h2>
                    <p className="mt-1 text-sm text-brand-muted">
                      Active refresh-token sessions associated with your account.
                    </p>
                  </div>

                  <button
                    type="button"
                    disabled={busy}
                    onClick={revokeOthers}
                    className="rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold"
                  >
                    Sign out other devices
                  </button>
                </div>

                <div className="mt-5 space-y-3">
                  {sessions.length ? (
                    sessions.map((session) => (
                      <article
                        key={session.id}
                        className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-brand-border p-4"
                      >
                        <div className="flex items-start gap-3">
                          <Laptop className="mt-1 text-brand-muted" size={20} />

                          <div>
                            <p className="text-sm font-semibold text-brand-dark">
                              {session.deviceLabel ||
                                session.userAgent ||
                                'Device details unavailable'}

                              {session.current && (
                                <span className="ml-2 rounded-full bg-green-50 px-2 py-0.5 text-xs text-green-700">
                                  This device
                                </span>
                              )}
                            </p>

                            <p className="mt-1 text-xs text-brand-muted">
                              Last active:{' '}
                              {session.lastUsedAt
                                ? new Date(session.lastUsedAt).toLocaleString()
                                : '—'}{' '}
                              · Expires:{' '}
                              {session.expiresAt
                                ? new Date(session.expiresAt).toLocaleDateString()
                                : '—'}
                            </p>

                            {session.ipAddress && (
                              <p className="mt-1 text-xs text-brand-muted">
                                IP: {session.ipAddress}
                              </p>
                            )}
                          </div>
                        </div>

                        {!session.current && (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => revokeSession(session.id)}
                            className="rounded-lg px-3 py-2 text-xs font-semibold text-red-700 hover:bg-red-50"
                          >
                            Revoke
                          </button>
                        )}
                      </article>
                    ))
                  ) : (
                    <p className="rounded-lg bg-brand-surface p-6 text-sm text-brand-muted">
                      No active sessions found.
                    </p>
                  )}
                </div>
              </div>
            )}

            {/* CONNECTIONS */}
            {active === 'connections' && (
              <div>
                <h2 className="text-xl font-bold text-brand-dark">
                  Connected accounts
                </h2>

                <p className="mt-1 text-sm text-brand-muted">
                  Manage external sign-in providers.
                </p>

                <div className="mt-5 space-y-3">
                  {['GOOGLE', 'GITHUB', 'APPLE'].map((provider) => {
                    const connected = providers.includes(provider);
                    const providerName =
                      provider.charAt(0) + provider.slice(1).toLowerCase();
                    const editOpen = connectionEditProvider === provider;

                    const handleLinked = () => {
                      setGoogleLinkPassword('');
                      setConnectionEditProvider(null);

                      refreshAccountData().catch((err) =>
                        notify(getError(err), true)
                      );

                      if (provider === 'GITHUB') {
                        notify('GitHub account linked.');
                      }
                    };

                    return (
                      <article
                        key={provider}
                        className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-brand-border p-4"
                      >
                        <div>
                          <p className="font-semibold text-brand-dark">
                            {providerName}
                          </p>

                          <p className="mt-1 text-xs text-brand-muted">
                            {connected
                              ? 'Connected to this account'
                              : 'Not connected'}
                          </p>
                        </div>

                        {connected ? (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() =>
                              submit(async () => {
                                const currentPassword = await prompt({
                                  title: `Disconnect ${provider}?`,
                                  message: 'Confirm your current password to disconnect this account.',
                                  label: 'Current password',
                                  inputType: 'password',
                                  confirmLabel: 'Disconnect',
                                  destructive: true,
                                  required: true,
                                });

                                if (!currentPassword) return;

                                await axiosClient.delete(
                                  `/account/connections/${provider}`,
                                  {
                                    data: { currentPassword }
                                  }
                                );

                                await refreshAccountData();
                                notify('Provider disconnected.');
                              })
                            }
                            className="rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold"
                          >
                            Disconnect
                          </button>
                        ) : !user.localPasswordSet ? (
                          <p className="max-w-xs text-xs text-brand-muted">
                            Set a local password through{' '}
                            <Link
                              to="/forgot-password"
                              className="font-semibold text-brand-orange underline"
                            >
                              password recovery
                            </Link>{' '}
                            before linking providers.
                          </p>
                        ) : (
                          <div className="w-full max-w-xs">
                            {!editOpen ? (
                              <button
                                type="button"
                                onClick={() => {
                                  setConnectionEditProvider(provider);
                                  setGoogleLinkPassword('');
                                }}
                                className="rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold"
                              >
                                Connect {providerName}
                              </button>
                            ) : (
                              <div className="space-y-2">
                                <input
                                  type="password"
                                  name={`${provider.toLowerCase()}-link-password`}
                                  value={googleLinkPassword}
                                  onChange={(e) =>
                                    setGoogleLinkPassword(e.target.value)
                                  }
                                  placeholder="Current account password"
                                  autoComplete="new-password"
                                  data-lpignore="true"
                                  data-1p-ignore="true"
                                  className="w-full rounded-lg border border-brand-border px-3 py-2 text-sm"
                                />

                                {provider === 'GOOGLE' ? (
                                  <GoogleAccountLinkButton
                                    currentPassword={googleLinkPassword}
                                    onLinked={handleLinked}
                                  />
                                ) : provider === 'GITHUB' ? (
                                  <GithubAccountLinkButton
                                    currentPassword={googleLinkPassword}
                                    onLinked={handleLinked}
                                  />
                                ) : (
                                  <AppleAccountLinkButton
                                    currentPassword={googleLinkPassword}
                                    onLinked={handleLinked}
                                  />
                                )}

                                <button
                                  type="button"
                                  onClick={() => {
                                    setConnectionEditProvider(null);
                                    setGoogleLinkPassword('');
                                  }}
                                  className="ml-2 rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold"
                                >
                                  Cancel
                                </button>
                              </div>
                            )}
                          </div>
                        )}
                      </article>
                    );
                  })}
                </div>

                <p className="mt-4 text-xs text-brand-muted">
                  A password is required before disconnecting a provider to prevent
                  account lockout.
                </p>
              </div>
            )}

            {/* NOTIFICATIONS */}
            {active === 'notifications' && (
              <div className="space-y-4">
                <header className="mb-2 border-b border-brand-border pb-3">
                  <div className="flex items-center gap-3">
                    <span className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-orange-50 text-brand-orange">
                      <Bell size={22} />
                    </span>
                    <div>
                      <h2 className="text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
                        Notifications
                      </h2>
                      <p className="mt-1 text-sm text-brand-muted">
                        Choose which updates you receive and how you get them.
                      </p>
                    </div>
                  </div>
                </header>

                {preferences && (
                  <div className="space-y-2">
                    {[
                      [
                        'inAppEnabled',
                        'In-app notifications',
                        'Show notifications in the bell and notification center.'
                      ],
                      [
                        'emailEnabled',
                        'Email notifications',
                        'Send selected notifications to your account email.'
                      ],
                      [
                        'orderUpdates',
                        'Order updates',
                        'Order creation and status changes.'
                      ],
                      [
                        'paymentUpdates',
                        'Payment and refund updates',
                        'Payment results, failures and refunds.'
                      ],
                      [
                        'shippingUpdates',
                        'Shipping updates',
                        'Shipment tracking and delivery progress.'
                      ],
                      [
                        'discussionUpdates',
                        'Discussion replies',
                        'Replies to your product discussion comments.'
                      ],
                      [
                        'promotions',
                        'Promotions',
                        'Offers and promotional announcements.'
                      ],
                      [
                        'productPublications',
                        'New product publications',
                        'New products added to the store.'
                      ],
                      [
                        'systemAlerts',
                        'System and security alerts',
                        'Important service and account notices.'
                      ]
                    ].map(([key, label, description]) => (
                      <label
                        key={key}
                        className="flex cursor-pointer items-center justify-between gap-4 rounded-xl border border-brand-border bg-white px-4 py-3.5 transition hover:border-brand-orange/40 hover:bg-brand-surface/40"
                      >
                        <span>
                          <span className="block text-sm font-semibold text-brand-dark">
                            {label}
                          </span>
                          <span className="mt-1 block text-xs text-brand-muted">
                            {description}
                          </span>
                        </span>

                        <span className="relative inline-flex h-6 w-11 shrink-0 items-center">
                          <input
                            id={`notification-${key}`}
                            name={`notification-${key}`}
                            type="checkbox"
                            checked={Boolean(preferences[key])}
                            onChange={(e) =>
                              setPreferences((v) => ({
                                ...v,
                                [key]: e.target.checked
                              }))
                            }
                            className="peer sr-only"
                          />
                          <span className="absolute inset-0 rounded-full bg-gray-300 transition-colors peer-checked:bg-brand-orange peer-focus-visible:ring-2 peer-focus-visible:ring-brand-orange peer-focus-visible:ring-offset-2" />
                          <span className="absolute left-0.5 size-5 rounded-full bg-white shadow-sm transition-transform peer-checked:translate-x-5" />
                        </span>
                      </label>
                    ))}

                    <button
                      type="button"
                      disabled={busy}
                      onClick={savePreferences}
                      className="inline-flex items-center justify-center rounded-lg bg-brand-orange px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:brightness-95 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      Save preferences
                    </button>
                  </div>
                )}
              </div>
            )}

            {/* APPEARANCE */}
            {active === 'appearance' && (
              <div>
                <h2 className="text-xl font-bold text-brand-dark">
                  Appearance
                </h2>

                <p className="mt-1 text-sm text-brand-muted">
                  Choose how the store looks on this device.
                </p>

                <div className="mt-5 grid gap-3 sm:grid-cols-3">
                  {['LIGHT', 'DARK', 'SYSTEM'].map((value) => (
                    <button
                      key={value}
                      type="button"
                      disabled={busy}
                      onClick={() => saveTheme(value)}
                      className={`rounded-xl border p-4 text-left ${
                        theme === value
                          ? 'border-brand-orange bg-brand-orange/5'
                          : 'border-brand-border hover:bg-brand-surface'
                      }`}
                    >
                      <Palette size={20} className="text-brand-orange" />

                      <span className="mt-3 block text-sm font-semibold text-brand-dark">
                        {value.charAt(0) + value.slice(1).toLowerCase()}
                      </span>

                      <span className="mt-1 block text-xs text-brand-muted">
                        {value === 'SYSTEM'
                          ? 'Follow your device setting'
                          : `Use ${value.toLowerCase()} colors`}
                      </span>

                      {theme === value && (
                        <span className="mt-2 inline-flex items-center gap-1 text-xs font-semibold text-brand-orange">
                          <Check size={14} />
                          Selected
                        </span>
                      )}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {/* DANGER ZONE */}
            {active === 'danger' && (
              <div>
                <h2 className="text-xl font-bold text-red-700">
                  Danger zone
                </h2>

                <p className="mt-1 text-sm text-brand-muted">
                  Deactivate your account and revoke active sign-in sessions.
                </p>

                {/* Deactivate account */}
                <div className="mt-5 rounded-xl border border-red-200 bg-red-50/50 p-4">
                  <h3 className="font-semibold text-brand-dark">
                    Deactivate account
                  </h3>

                  <p className="mt-2 text-sm text-brand-muted">
                    Your account will be disabled immediately and active sessions
                    revoked. Existing order, payment, refund and audit records are
                    retained for operational and legal requirements. This action
                    cannot currently be self-reversed.
                  </p>

                  {!deactivationOpen ? (
                    <button
                      type="button"
                      onClick={() => {
                        setDeactivationOpen(true);
                        setDeletionRequestOpen(false);
                      }}
                      className="mt-4 rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white"
                    >
                      Deactivate account
                    </button>
                  ) : (
                    <div className="mt-4 flex flex-col gap-3 sm:flex-row">
                      <input
                        type="password"
                        name="deactivation-current-password"
                        value={deactivationPassword}
                        onChange={(e) =>
                          setDeactivationPassword(e.target.value)
                        }
                        placeholder="Confirm current password"
                        autoComplete="new-password"
                        data-lpignore="true"
                        data-1p-ignore="true"
                        className="min-w-0 flex-1 rounded-lg border border-red-200 bg-white px-3 py-2 text-sm"
                      />

                      <button
                        type="button"
                        disabled={busy || !deactivationPassword}
                        onClick={() => {
                          confirm({
                            title: 'Deactivate your account?',
                            message: 'You will be signed out. You may need to contact support to restore access.',
                            confirmLabel: 'Deactivate account',
                            destructive: true,
                          }).then((confirmed) => {
                            if (confirmed) deactivate();
                          });
                        }}
                        className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
                      >
                        Confirm deactivation
                      </button>

                      <button
                        type="button"
                        onClick={() => {
                          setDeactivationOpen(false);
                          setDeactivationPassword('');
                        }}
                        className="rounded-lg border border-brand-border px-4 py-2 text-sm font-semibold"
                      >
                        Cancel
                      </button>
                    </div>
                  )}
                </div>

                {/* Request account deletion */}
                <div className="mt-5 rounded-xl border border-red-200 p-4">
                  <h3 className="font-semibold text-brand-dark">
                    Request account deletion
                  </h3>

                  <p className="mt-2 text-sm text-brand-muted">
                    This submits a deletion request for administrator review. The
                    account is disabled immediately. Order, payment, refund and
                    audit records are not automatically erased; records required
                    for legal and operational purposes remain retained.
                  </p>

                  {!deletionRequestOpen ? (
                    <button
                      type="button"
                      onClick={() => {
                        setDeletionRequestOpen(true);
                        setDeactivationOpen(false);
                      }}
                      className="mt-4 rounded-lg border border-red-300 px-4 py-2 text-sm font-semibold text-red-700"
                    >
                      Request account deletion
                    </button>
                  ) : (
                    <div className="mt-4 flex flex-col gap-3 sm:flex-row">
                      <input
                        type="password"
                        name="deletion-request-current-password"
                        value={deletionRequestPassword}
                        onChange={(e) =>
                          setDeletionRequestPassword(e.target.value)
                        }
                        placeholder="Confirm current password"
                        autoComplete="new-password"
                        data-lpignore="true"
                        data-1p-ignore="true"
                        className="min-w-0 flex-1 rounded-lg border border-red-200 bg-white px-3 py-2 text-sm"
                      />

                      <button
                        type="button"
                        disabled={busy || !deletionRequestPassword}
                        onClick={() => {
                          confirm({
                            title: 'Request account deletion?',
                            message: 'Your account will be disabled and you will be signed out. The request will be reviewed before deletion is completed.',
                            confirmLabel: 'Submit request',
                            destructive: true,
                          }).then((confirmed) => {
                            if (confirmed) requestDeletion();
                          });
                        }}
                        className="rounded-lg border border-red-300 px-4 py-2 text-sm font-semibold text-red-700 disabled:opacity-50"
                      >
                        Confirm deletion request
                      </button>

                      <button
                        type="button"
                        onClick={() => {
                          setDeletionRequestOpen(false);
                          setDeletionRequestPassword('');
                        }}
                        className="rounded-lg border border-brand-border px-4 py-2 text-sm font-semibold"
                      >
                        Cancel
                      </button>
                    </div>
                  )}
                </div>
              </div>
            )}
          </section>
        </div>
      </div>
    </main>
  );
}
