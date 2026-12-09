import {
  useCallback,

  useEffect,
  useMemo,
  useState,
} from "react";

import axiosClient from "../api/axiosClient";
import AuthContext from "./AuthContextInstance";




function decodeBase64Url(value) {
  const normalized = value.replace(/-/g, '+').replace(/_/g, '/');
  const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=');
  const binary = atob(padded);
  return Uint8Array.from(binary, (character) => character.charCodeAt(0));
}
function encodeBase64Url(buffer) {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  bytes.forEach((byte) => { binary += String.fromCharCode(byte); });
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

function decodeAccessToken(token) {
  try {
    const payload = token.split(".")[1];

    if (!payload) return null;

    const normalized = payload
      .replace(/-/g, "+")
      .replace(/_/g, "/");

    const decoded = atob(normalized);

    const bytes = Uint8Array.from(
      decoded,
      (character) => character.charCodeAt(0),
    );

    return JSON.parse(new TextDecoder().decode(bytes));
  } catch {
    return null;
  }
}

function getUserFromToken(token) {
  const payload = decodeAccessToken(token);

  if (!payload) return null;

  return {
    email: payload.sub || "",
    roles: Array.isArray(payload.roles) ? payload.roles : [],
  };
}

function saveAuthentication(data) {
  if (!data?.accessToken || !data?.refreshToken) {
    throw new Error("Authentication response is invalid.");
  }

  localStorage.setItem("accessToken", data.accessToken);
  localStorage.setItem("refreshToken", data.refreshToken);

  return getUserFromToken(data.accessToken);
}

function clearAuthentication() {
  localStorage.removeItem("accessToken");
  localStorage.removeItem("refreshToken");
}

export function AuthProvider({ children }) {
  const [accessToken, setAccessToken] = useState(
    () => localStorage.getItem("accessToken"),
  );

  const [user, setUser] = useState(() => {
    const token = localStorage.getItem("accessToken");

    return token ? getUserFromToken(token) : null;
  });

  const [loading, setLoading] = useState(
    () => Boolean(localStorage.getItem("accessToken")),
  );

  // Normal email/password login.
  const login = useCallback(async (credentials) => {
    const { data } = await axiosClient.post(
      "/auth/login",
      credentials,
    );

    const authenticatedUser = saveAuthentication(data);

    setAccessToken(data.accessToken);
    setUser(authenticatedUser);

    return {
      ...data,
      user: authenticatedUser,
    };
  }, []);

  // Google authentication.
  const loginWithGoogle = useCallback(async (idToken, totpCode = null, secondFactorMethod = null, secondFactorCode = null) => {
    const { data } = await axiosClient.post(
      "/auth/google",
      { idToken, totpCode, secondFactorMethod, secondFactorCode },
    );

    const authenticatedUser = saveAuthentication(data);

    setAccessToken(data.accessToken);
    setUser(authenticatedUser);

    return {
      ...data,
      user: authenticatedUser,
    };
  }, []);

  const beginPasskeyLogin = useCallback(async (email) => {
    if (!navigator.credentials?.get) throw new Error('This browser does not support passkeys.');
    const normalizedEmail = email.trim().toLowerCase();
    const { data } = await axiosClient.post('/auth/passkeys/options', { email: normalizedEmail });
    return { email: normalizedEmail, options: data };
  }, []);

  const completePasskeyLogin = useCallback(async (email, options) => {
    const publicKey = { ...options, challenge: decodeBase64Url(options.challenge), allowCredentials: (options.allowCredentials ?? []).map((item) => ({ ...item, id: decodeBase64Url(item.id) })) };
    const assertion = await navigator.credentials.get({ publicKey });
    if (!assertion) throw new Error('Passkey sign-in was cancelled.');
    const { data } = await axiosClient.post('/auth/passkeys/verify', {
      email, credentialId: encodeBase64Url(assertion.rawId),
      clientDataJson: encodeBase64Url(assertion.response.clientDataJSON),
      authenticatorData: encodeBase64Url(assertion.response.authenticatorData),
      signature: encodeBase64Url(assertion.response.signature),
    });
    const authenticatedUser = saveAuthentication(data);
    setAccessToken(data.accessToken); setUser(authenticatedUser);
    return { ...data, user: authenticatedUser };
  }, [saveAuthentication]);

  // Logout current session.
  const logout = useCallback(async () => {
    const refreshToken = localStorage.getItem("refreshToken");

    try {
      if (refreshToken) {
        await axiosClient.post("/auth/logout", {
          refreshToken,
        });
      }
    } finally {
      clearAuthentication();

      setAccessToken(null);
      setUser(null);
      setLoading(false);
    }
  }, []);

  // Fetch latest authenticated user profile.
  const refreshUser = useCallback(async () => {
    const { data } = await axiosClient.get("/users/me");

    setUser(data);

    return data;
  }, []);

  // Load user profile whenever access token changes.
  useEffect(() => {
    let active = true;

    if (!accessToken) return undefined;

    axiosClient
      .get("/users/me")
      .then(({ data }) => {
        if (active) {
          setUser(data);
        }
      })
      .catch(() => {
        if (active) {
          const currentToken = localStorage.getItem("accessToken");

          if (currentToken === accessToken) {
            setUser(getUserFromToken(accessToken));
          }
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [accessToken]);

  // Apply the persisted account appearance preference globally.
  useEffect(() => {
    const preference = user?.themePreference || 'SYSTEM';
    const media = window.matchMedia?.('(prefers-color-scheme: dark)');
    const apply = () => {
      const dark = preference === 'DARK' || (preference === 'SYSTEM' && Boolean(media?.matches));
      document.documentElement.classList.toggle('dark', dark);
      document.documentElement.dataset.theme = preference.toLowerCase();
    };
    apply();
    if (preference !== 'SYSTEM' || !media) return undefined;
    media.addEventListener?.('change', apply);
    return () => media.removeEventListener?.('change', apply);
  }, [user?.themePreference]);

  // Keep React state synchronized when the Axios interceptor rotates tokens.
  useEffect(() => {
    const handleTokenRefreshed = (event) => {
      const nextToken = event.detail?.accessToken;
      if (!nextToken) return;
      setAccessToken(nextToken);
      setUser(getUserFromToken(nextToken));
    };

    window.addEventListener('auth:token-refreshed', handleTokenRefreshed);
    return () => window.removeEventListener('auth:token-refreshed', handleTokenRefreshed);
  }, []);

  // Handle expired sessions.
  useEffect(() => {
    const handleSessionExpired = () => {
      clearAuthentication();

      setAccessToken(null);
      setUser(null);
      setLoading(false);
    };

    window.addEventListener(
      "auth:session-expired",
      handleSessionExpired,
    );

    return () => {
      window.removeEventListener(
        "auth:session-expired",
        handleSessionExpired,
      );
    };
  }, []);

  // Synchronize authentication across browser tabs.
  useEffect(() => {
    const syncSession = () => {
      const token = localStorage.getItem("accessToken");

      setAccessToken(token);
      setUser(token ? getUserFromToken(token) : null);
      setLoading(Boolean(token));
    };

    window.addEventListener("storage", syncSession);

    return () => {
      window.removeEventListener("storage", syncSession);
    };
  }, []);

  // Check user roles.
  const hasRole = useCallback(
    (requiredRoles) => {
      if (!user) return false;

      const roles = Array.isArray(requiredRoles)
        ? requiredRoles
        : [requiredRoles];

      return roles.some((role) =>
        user.roles?.includes(role),
      );
    },
    [user],
  );

  const value = useMemo(
    () => ({
      user,
      accessToken,
      loading,
      isAuthenticated: Boolean(accessToken),

      login,
      loginWithGoogle,
      beginPasskeyLogin,
      completePasskeyLogin,
      logout,

      hasRole,
      refreshUser,
    }),
    [
      user,
      accessToken,
      loading,
      login,
      loginWithGoogle,
      beginPasskeyLogin,
      completePasskeyLogin,
      logout,
      hasRole,
      refreshUser,
    ],
  );

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}
