import { useEffect, useState } from "react";
import AuthApp from "./AuthApp";
import CompleteProfileScreen from "./CompleteProfileScreen";
import Dashboard from "./Dashboard";
import TrainerDashboard from "./TrainerDashboard";
import WatchVideoScreen from "./WatchVideoScreen";
import IosInstallSheet from "./components/IosInstallSheet";
import { canShowIosInstallGuide } from "./utils/iosPwa";
import {
  clearAllOfflineData,
  flushOfflineQueue,
  loadSnapshot,
  saveSnapshot,
  SNAPSHOT_KEYS,
} from "./utils/offlineStore";

const THEME_KEY = "aniketfitness_theme";

export interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: "accepted" | "dismissed"; platform: string }>;
}

function isClientPath(pathname: string): boolean {
  return pathname === "/dashboard" || pathname.startsWith("/client/");
}

function isTrainerPath(pathname: string): boolean {
  return pathname.startsWith("/trainer/") || pathname.startsWith("/admin/");
}

function isProtectedPath(pathname: string): boolean {
  return isClientPath(pathname) || isTrainerPath(pathname);
}

export default function App() {
  const initialSession = (() => {
    const cached = loadSnapshot<{
      authenticated?: boolean;
      role?: string;
      needsOnboarding?: boolean;
      fullName?: string;
      email?: string;
    }>(SNAPSHOT_KEYS.SESSION);
    return cached?.authenticated ? cached : null;
  })();

  const [dark, setDark] = useState<boolean>(() => {
    try {
      return window.localStorage.getItem(THEME_KEY) === "dark";
    } catch {
      return false;
    }
  });

  const [authenticated, setAuthenticated] = useState(() =>
    initialSession
      ? true
      : isProtectedPath(window.location.pathname) || window.location.pathname === "/complete-profile"
  );
  const [role, setRole] = useState<string>(() =>
    initialSession?.role
      ? initialSession.role.toUpperCase()
      : isTrainerPath(window.location.pathname)
      ? "TRAINER"
      : "CLIENT"
  );
  const [needsOnboarding, setNeedsOnboarding] = useState(() =>
    initialSession
      ? Boolean(initialSession.needsOnboarding) && (initialSession.role || "").toUpperCase() === "CLIENT"
      : window.location.pathname === "/complete-profile"
  );
  const [onboardingInfo, setOnboardingInfo] = useState<{ fullName: string; email: string }>({
    fullName: initialSession?.fullName || "",
    email: initialSession?.email || "",
  });
  const [checkingSession, setCheckingSession] = useState(() => !initialSession);
  const [installPrompt, setInstallPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [iosGuideAvailable, setIosGuideAvailable] = useState<boolean>(() => canShowIosInstallGuide());
  const [showIosInstall, setShowIosInstall] = useState(false);

  const toggleDark = () => {
    setDark((prev) => {
      const next = !prev;
      try {
        window.localStorage.setItem(THEME_KEY, next ? "dark" : "light");
      } catch {
        // Ignore storage error
      }
      return next;
    });
  };

  useEffect(() => {
    document.documentElement.style.colorScheme = dark ? "dark" : "light";
    const bg = dark ? "#111315" : "#f3f5f8";
    document.documentElement.style.backgroundColor = dark ? "#07080a" : "#f3f5f8";
    document.body.style.backgroundColor = dark ? "#07080a" : "#f3f5f8";
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.setAttribute("content", bg);
    }
  }, [dark]);

  useEffect(() => {
    const onBeforeInstall = (e: Event) => {
      e.preventDefault();
      setInstallPrompt(e as BeforeInstallPromptEvent);
    };
    const onInstalled = () => {
      setInstallPrompt(null);
      setIosGuideAvailable(false);
      setShowIosInstall(false);
    };
    window.addEventListener("beforeinstallprompt", onBeforeInstall);
    window.addEventListener("appinstalled", onInstalled);
    return () => {
      window.removeEventListener("beforeinstallprompt", onBeforeInstall);
      window.removeEventListener("appinstalled", onInstalled);
    };
  }, []);

  const canInstallApp = Boolean(installPrompt) || iosGuideAvailable;

  const triggerInstall = async (): Promise<boolean> => {
    if (!installPrompt) {
      if (iosGuideAvailable) {
        setShowIosInstall(true);
      }
      return false;
    }
    await installPrompt.prompt();
    const choice = await installPrompt.userChoice;
    if (choice.outcome === "accepted") {
      setInstallPrompt(null);
      return true;
    }
    return false;
  };

  useEffect(() => {
    let active = true;
    fetch("/api/client/session", { credentials: "same-origin" })
      .then((res) => (res.ok ? res.json() : { authenticated: false }))
      .then((json: {
        authenticated?: boolean;
        role?: string;
        needsOnboarding?: boolean;
        fullName?: string;
        email?: string;
      }) => {
        if (!active) return;
        const isAuth = Boolean(json.authenticated);
        const userRole = (json.role || "CLIENT").toUpperCase();
        const isStaff = userRole === "TRAINER" || userRole === "ADMIN";
        const onboarding = Boolean(json.needsOnboarding) && !isStaff;
        if (isAuth) {
          saveSnapshot(SNAPSHOT_KEYS.SESSION, {
            authenticated: true,
            role: userRole,
            needsOnboarding: onboarding,
            fullName: json.fullName || "",
            email: json.email || "",
          });
          setRole(userRole);
          setNeedsOnboarding(onboarding);
          if (onboarding) {
            setOnboardingInfo({ fullName: json.fullName || "", email: json.email || "" });
            if (window.location.pathname !== "/complete-profile") {
              window.history.replaceState(null, "", "/complete-profile");
            }
          } else if (isStaff && !isTrainerPath(window.location.pathname)) {
            window.history.replaceState(null, "", "/trainer/dashboard");
          } else if (!isStaff && !isClientPath(window.location.pathname)) {
            window.history.replaceState(null, "", "/client/dashboard");
          }
          void flushOfflineQueue();
        } else {
          void clearAllOfflineData();
          if (isProtectedPath(window.location.pathname) || window.location.pathname === "/complete-profile") {
            setNeedsOnboarding(false);
            window.history.replaceState(null, "", "/login");
          }
        }
        setAuthenticated(isAuth);
      })
      .catch(() => {
        if (!active) return;
        const cached = loadSnapshot<{
          authenticated?: boolean;
          role?: string;
          needsOnboarding?: boolean;
          fullName?: string;
          email?: string;
        }>(SNAPSHOT_KEYS.SESSION);
        if (cached?.authenticated) {
          const cachedRole = (cached.role || "CLIENT").toUpperCase();
          setRole(cachedRole);
          setNeedsOnboarding(Boolean(cached.needsOnboarding));
          if (cached.needsOnboarding) {
            setOnboardingInfo({ fullName: cached.fullName || "", email: cached.email || "" });
          }
          setAuthenticated(true);
        }
      })
      .finally(() => {
        if (active) setCheckingSession(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const finishAuthentication = (redirect: string, userRole?: string) => {
    const resolvedRole = (
      userRole || (isTrainerPath(redirect) ? "TRAINER" : "CLIENT")
    ).toUpperCase();
    saveSnapshot(SNAPSHOT_KEYS.SESSION, {
      authenticated: true,
      role: resolvedRole,
      needsOnboarding: false,
      fullName: "",
      email: "",
    });
    setRole(resolvedRole);
    window.history.replaceState(
      null,
      "",
      redirect || (resolvedRole === "CLIENT" ? "/client/dashboard" : "/trainer/dashboard")
    );
    setAuthenticated(true);
  };

  const handleUnauthenticated = () => {
    void clearAllOfflineData();
    window.history.replaceState(null, "", "/login");
    setAuthenticated(false);
    setNeedsOnboarding(false);
    setRole("");
  };

  if (checkingSession && (isProtectedPath(window.location.pathname) || window.location.pathname === "/complete-profile")) {
    return (
      <div className={dark ? "app dark" : "app light"}>
        <main className="phone-shell dashboard-loading">
          <div className="loading-spinner" />
          <p>Checking session...</p>
        </main>
      </div>
    );
  }

  const isStaff = role === "TRAINER" || role === "ADMIN";
  const watchMatch = window.location.pathname.match(/^\/client\/watch\/([0-9a-fA-F-]+)$/);

  return (
    <>
      {authenticated ? (
        needsOnboarding ? (
          <div className="route-stage route-stage--onboarding">
            <CompleteProfileScreen
              dark={dark}
              onToggleDark={toggleDark}
              fullName={onboardingInfo.fullName}
              email={onboardingInfo.email}
              onCompleted={(redirect) => {
                setNeedsOnboarding(false);
                window.history.replaceState(null, "", redirect || "/client/dashboard");
              }}
            />
          </div>
        ) : watchMatch ? (
          <div className="route-stage route-stage--dashboard">
            <WatchVideoScreen shareId={watchMatch[1]} dark={dark} onToggleDark={toggleDark} />
          </div>
        ) : isStaff ? (
          <div className="route-stage route-stage--dashboard">
            <TrainerDashboard
              dark={dark}
              onToggleDark={toggleDark}
              onLogout={handleUnauthenticated}
              canInstall={canInstallApp}
              onInstall={triggerInstall}
            />
          </div>
        ) : (
          <div className="route-stage route-stage--dashboard">
            <Dashboard
              dark={dark}
              onToggleDark={toggleDark}
              onLogout={handleUnauthenticated}
              canInstall={canInstallApp}
              onInstall={triggerInstall}
            />
          </div>
        )
      ) : (
        <AuthApp
          dark={dark}
          onToggleDark={toggleDark}
          onAuthenticated={finishAuthentication}
          canInstall={canInstallApp}
          onInstall={triggerInstall}
        />
      )}
      <div className={dark ? "app dark" : "app light"}>
        <IosInstallSheet open={showIosInstall} onClose={() => setShowIosInstall(false)} />
      </div>
    </>
  );
}
