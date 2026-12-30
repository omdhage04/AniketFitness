import { FormEvent, KeyboardEvent, ReactNode, useEffect, useRef, useState } from "react";
import gymHero from "./assets/gym-hero.jpg";
import BrandLogo from "./BrandLogo";
import { calculateAgeFromDob, saveExtendedProfile } from "./utils/profileStorage";
import "./auth.css";

type Screen = "index" | "login" | "signup" | "verify" | "welcome";
type IconName =
  | "arrow"
  | "back"
  | "bolt"
  | "check"
  | "google"
  | "lock"
  | "sun"
  | "moon"
  | "mail"
  | "user"
  | "calendar"
  | "phone"
  | "home"
  | "pin";
type SignupData = {
  displayName: string;
  email: string;
  age: string;
  dob: string;
  gender: string;
  contactNumber: string;
  whatsappNumber: string;
  houseNo: string;
  buildingName: string;
  street: string;
  area: string;
  city: string;
  healthCondition: string;
  healthNote: string;
};
type AuthResult = {
  redirect: string;
  role?: string;
};

async function authRequest(path: string, values: Record<string, string>) {
  const csrfResponse = await fetch("/auth/csrf-token", { credentials: "same-origin" });
  const csrf = (await csrfResponse.json()) as { token?: string };
  if (!csrfResponse.ok || !csrf.token) {
    throw new Error("Could not start a secure sign-in session. Please try again.");
  }
  const response = await fetch(path, {
    method: "POST",
    credentials: "same-origin",
    headers: {
      "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
      "X-CSRF-TOKEN": csrf.token,
    },
    body: new URLSearchParams(values),
  });
  const result = (await response.json().catch(() => ({}))) as {
    message?: string;
    redirect?: string;
    role?: string;
  };
  if (!response.ok) {
    throw new Error(result.message || "We could not complete that request.");
  }
  return result;
}

function Icon({ name, size = 18 }: { name: IconName; size?: number }) {
  const common = {
    width: size,
    height: size,
    viewBox: "0 0 24 24",
    fill: "none",
    xmlns: "http://www.w3.org/2000/svg",
    "aria-hidden": true,
  };

  if (name === "google") {
    return (
      <svg {...common}>
        <path
          fill="#4285F4"
          d="M21.6 12.2c0-.7-.1-1.5-.2-2.2H12v4h5.4a4.7 4.7 0 0 1-2 3v2.7h3.4c2-1.8 2.8-4.5 2.8-7.5Z"
        />
        <path
          fill="#34A853"
          d="M12 22c2.7 0 5-.9 6.8-2.3L15.4 17c-.9.6-2.1 1-3.4 1a6 6 0 0 1-5.6-4.1H3v2.7A10 10 0 0 0 12 22Z"
        />
        <path
          fill="#FBBC05"
          d="M6.4 13.9A6 6 0 0 1 6 12c0-.7.1-1.3.4-1.9V7.4H3A10 10 0 0 0 2 12c0 1.7.4 3.2 1 4.6l3.4-2.7Z"
        />
        <path
          fill="#EA4335"
          d="M12 6c1.5 0 2.8.5 3.9 1.5l2.9-2.8A9.7 9.7 0 0 0 12 2a10 10 0 0 0-9 5.4l3.4 2.7A6 6 0 0 1 12 6Z"
        />
      </svg>
    );
  }

  const paths: Record<Exclude<IconName, "google">, ReactNode> = {
    arrow: <path d="M5 12h14M13 6l6 6-6 6" />,
    back: <path d="m15 18-6-6 6-6" />,
    bolt: <path d="M13 2 4.5 13H11l-1 9 8.5-12H12l1-8Z" />,
    check: <path d="m6 12 4 4 8-8" />,
    lock: (
      <>
        <rect x="5" y="10" width="14" height="10" rx="3" />
        <path d="M8 10V7a4 4 0 0 1 8 0v3" />
      </>
    ),
    sun: (
      <>
        <circle cx="12" cy="12" r="3.5" />
        <path d="M12 2v2M12 20v2M4.93 4.93l1.42 1.42M17.65 17.65l1.42 1.42M2 12h2M20 12h2M4.93 19.07l1.42-1.42M17.65 6.35l1.42-1.42" />
      </>
    ),
    moon: <path d="M20.2 15.1A8.5 8.5 0 0 1 8.9 3.8a8.5 8.5 0 1 0 11.3 11.3Z" />,
    mail: (
      <>
        <rect x="3" y="5" width="18" height="14" rx="3" />
        <path d="m4 7 8 6 8-6" />
      </>
    ),
    user: (
      <>
        <circle cx="12" cy="8" r="4" />
        <path d="M4 21a8 8 0 0 1 16 0" />
      </>
    ),
    calendar: (
      <>
        <rect x="3" y="5" width="18" height="16" rx="3" />
        <path d="M16 3v4M8 3v4M3 10h18" />
      </>
    ),
    phone: (
      <path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6A19.79 19.79 0 0 1 2.12 4.18 2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72c.12.9.33 1.78.63 2.62a2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.46-1.2a2 2 0 0 1 2.11-.45c.84.3 1.72.51 2.62.63A2 2 0 0 1 22 16.92Z" />
    ),
    home: (
      <>
        <path d="m3 10.5 9-7 9 7" />
        <path d="M5 9.5V20a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9.5" />
      </>
    ),
    pin: (
      <>
        <path d="M12 21s7-5.6 7-11a7 7 0 1 0-14 0c0 5.4 7 11 7 11Z" />
        <circle cx="12" cy="10" r="2.5" />
      </>
    ),
  };

  return (
    <svg {...common} stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
      {paths[name]}
    </svg>
  );
}

function ThemeToggleButton({ dark, onToggle }: { dark: boolean; onToggle: () => void }) {
  return (
    <button
      type="button"
      className="icon-button"
      onClick={onToggle}
      aria-label={dark ? "Switch to light mode" : "Switch to dark mode"}
    >
      <Icon name={dark ? "sun" : "moon"} size={17} />
    </button>
  );
}

function BackButton({ onClick }: { onClick: () => void }) {
  return (
    <button type="button" className="icon-button" onClick={onClick} aria-label="Go back">
      <Icon name="back" size={18} />
    </button>
  );
}

function HomeScreen({
  navigate,
  dark,
  onToggleDark,
  canInstall,
  onInstall,
}: {
  navigate: (path: string) => void;
  dark: boolean;
  onToggleDark: () => void;
  canInstall: boolean;
  onInstall: () => Promise<boolean>;
}) {
  return (
    <div className="screen split-auth-screen home-screen">
      <div className="auth-hero-banner auth-hero-banner--tall">
        <div className="hero-orb hero-orb--1" aria-hidden="true" />
        <div className="hero-orb hero-orb--2" aria-hidden="true" />
        <header className="topbar topbar--hero">
          <button type="button" className="brand-link brand-link--hero" onClick={() => navigate("/")} aria-label="Aniket Fitness home">
            <BrandLogo showName />
          </button>
          <div className="topbar-actions">
            <ThemeToggleButton dark={dark} onToggle={onToggleDark} />
            <button type="button" className="header-login header-login--hero" onClick={() => navigate("/login")}>
              Log in
            </button>
          </div>
        </header>

        <div className="hero-showcase">
          <figure className="hero-photo hero-photo--framed">
            <img src={gymHero} alt="A modern strength training gym" />
            <figcaption>
              <span>PERSONAL FITNESS · SIMPLIFIED</span>
              <strong>Move better. Live stronger.</strong>
            </figcaption>
          </figure>
          <div className="hero-float-badge" aria-hidden="true">
            <span className="hero-float-dot" />
            <div>
              <strong>92%</strong>
              <small>Goal Focus</small>
            </div>
          </div>
        </div>
      </div>

      <section className="auth-sheet auth-sheet--home">
        <h1 className="sheet-title">Let’s Get You Set Up for Strength</h1>
        <p className="sheet-subtitle">
          Thoughtful training plans built around your goals, health, and everyday routine.
        </p>

        <div className="home-actions">
          <button type="button" className="primary-button full-width pill-cta" onClick={() => navigate("/signup")}>
            Get Started <Icon name="arrow" size={16} />
          </button>
          <button type="button" className="secondary-button pill-cta" onClick={() => navigate("/login")}>
            I already have an account
          </button>
          {canInstall && (
            <button type="button" className="install-app-btn" onClick={() => onInstall()}>
              <Icon name="bolt" size={15} /> Install AniketFitness App
            </button>
          )}
        </div>

        <div className="trust-row">
          <div>
            <strong>01</strong>
            <span>Personal plans</span>
          </div>
          <div>
            <strong>02</strong>
            <span>Health-aware</span>
          </div>
          <div>
            <strong>03</strong>
            <span>Coach-guided</span>
          </div>
        </div>
      </section>
    </div>
  );
}

function LoginScreen({
  navigate,
  email,
  setEmail,
  dark,
  onToggleDark,
}: {
  navigate: (path: string) => void;
  email: string;
  setEmail: (value: string) => void;
  dark: boolean;
  onToggleDark: () => void;
}) {
  const [inputEmail, setInputEmail] = useState(email);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(() => {
    const params = new URLSearchParams(window.location.search);
    const err = params.get("error");
    if (err === "oauth") return "Google sign-in could not be completed. Please try again.";
    if (err === "inactive") return "This account is inactive. Please contact support.";
    if (err === "auth") return "Please sign in to continue.";
    return "";
  });
  const [notice, setNotice] = useState(() => {
    const params = new URLSearchParams(window.location.search);
    return params.has("logout") ? "You have been signed out." : "";
  });

  async function continueWithEmail(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    const trimmed = inputEmail.trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmed)) {
      setError("Enter a valid email address");
      return;
    }
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await authRequest("/auth/login/send-otp", { email: trimmed });
      setEmail(trimmed);
      navigate(`/verify?mode=login&email=${encodeURIComponent(trimmed)}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "We could not send your verification code.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="screen split-auth-screen form-screen">
      <div className="auth-hero-banner">
        <div className="hero-orb hero-orb--1" aria-hidden="true" />
        <div className="hero-orb hero-orb--2" aria-hidden="true" />
        <header className="form-header form-header--hero">
          <BackButton onClick={() => navigate("/")} />
          <button type="button" className="brand-link brand-link--hero" onClick={() => navigate("/")} aria-label="Aniket Fitness home">
            <BrandLogo showName compact />
          </button>
          <div className="form-header-right">
            <ThemeToggleButton dark={dark} onToggle={onToggleDark} />
          </div>
        </header>

        <div className="hero-copy-block">
          <h2>
            Log in to stay on <span>top</span> of your workouts &amp; goals.
          </h2>
          <div className="hero-mini-card" aria-hidden="true">
            <div className="hero-mini-card__bar" />
            <div className="hero-mini-card__row">
              <span className="hero-mini-card__dot" />
              <span className="hero-mini-card__line" />
            </div>
            <div className="hero-mini-card__row">
              <span className="hero-mini-card__dot" />
              <span className="hero-mini-card__line short" />
            </div>
          </div>
        </div>
      </div>

      <section className="auth-sheet">
        <div className="sheet-heading">
          <h1>Login</h1>
          <p className="sheet-switch">
            Don’t have an account?{" "}
            <button type="button" onClick={() => navigate("/signup")}>
              Sign up
            </button>
          </p>
        </div>

        <form className="login-form" onSubmit={continueWithEmail} noValidate>
          <label className="sr-only" htmlFor="login-email">
            Email address
          </label>
          <div className={`input-wrap input-wrap--pill ${error ? "has-error" : ""}`}>
            <span className="input-leading-icon" aria-hidden="true">
              <Icon name="mail" size={18} />
            </span>
            <input
              id="login-email"
              type="email"
              inputMode="email"
              autoComplete="email"
              placeholder="Enter your email address"
              value={inputEmail}
              onChange={(e) => {
                setInputEmail(e.target.value);
                setError("");
                setNotice("");
              }}
            />
          </div>
          {error && (
            <p className="error-text" role="alert">
              {error}{" "}
              {error.toLowerCase().includes("sign up") && (
                <button type="button" className="inline-link" onClick={() => navigate("/signup")}>
                  Create account →
                </button>
              )}
            </p>
          )}
          {notice && (
            <p className="status-text" role="status">
              {notice}
            </p>
          )}
          <button className="primary-button full-width pill-cta" type="submit" disabled={busy}>
            {busy ? (
              <>
                <span className="btn-spinner" aria-hidden="true" /> Sending code…
              </>
            ) : (
              <>
                Login with OTP <Icon name="arrow" size={16} />
              </>
            )}
          </button>
        </form>

        <div className="divider">
          <span>Or Continue With</span>
        </div>

        <a className="google-button pill-cta" href="/oauth2/authorization/google">
          <Icon name="google" size={19} /> Continue with Google
        </a>
      </section>
    </div>
  );
}

function SignupScreen({
  navigate,
  setEmail,
  setSignupData,
  dark,
  onToggleDark,
}: {
  navigate: (path: string) => void;
  setEmail: (value: string) => void;
  setSignupData: (data: SignupData) => void;
  dark: boolean;
  onToggleDark: () => void;
}) {
  const [health, setHealth] = useState("None");
  const [gender, setGender] = useState("Male");
  const [dob, setDob] = useState("");
  const [age, setAge] = useState("");
  const [contactNumber, setContactNumber] = useState("");
  const [whatsappNumber, setWhatsappNumber] = useState("");
  const [sameAsContact, setSameAsContact] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(() => {
    const err = new URLSearchParams(window.location.search).get("error");
    if (err === "oauth") return "Google sign-in could not be completed. Please try again.";
    if (err === "inactive") return "This account is inactive. Please contact support.";
    return "";
  });

  function handleDobChange(value: string) {
    setDob(value);
    const computed = calculateAgeFromDob(value);
    if (computed) {
      setAge(computed);
    }
    setError("");
  }

  function handleContactChange(value: string) {
    setContactNumber(value);
    if (sameAsContact) {
      setWhatsappNumber(value);
    }
    setError("");
  }

  function handleSameAsContactChange(checked: boolean) {
    setSameAsContact(checked);
    if (checked) {
      setWhatsappNumber(contactNumber);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const data = new FormData(event.currentTarget);
    const displayName = String(data.get("name") ?? "").trim();
    const dobValue = dob.trim();
    const ageValue = age.trim();
    const contactValue = contactNumber.trim();
    const whatsappValue = (sameAsContact ? contactNumber : whatsappNumber).trim();
    const emailValue = String(data.get("email") ?? "").trim();
    const houseNo = String(data.get("house-no") ?? "").trim();
    const buildingName = String(data.get("building-name") ?? "").trim();
    const street = String(data.get("street") ?? "").trim();
    const area = String(data.get("area") ?? "").trim();
    const city = String(data.get("city") ?? "").trim();
    const healthNote = String(data.get("health-note") ?? "").trim();

    if (displayName.length < 2) {
      setError("Enter your full name");
      return;
    }
    if (!dobValue) {
      setError("Select your date of birth");
      return;
    }
    const ageNum = Number(ageValue);
    if (!ageValue || Number.isNaN(ageNum) || ageNum < 10 || ageNum > 120) {
      setError("Enter a valid age between 10 and 120");
      return;
    }
    const contactDigits = contactValue.replace(/\D/g, "");
    if (contactDigits.length < 10) {
      setError("Enter a valid 10-digit contact number");
      return;
    }
    const whatsappDigits = whatsappValue.replace(/\D/g, "");
    if (whatsappDigits.length < 10) {
      setError("Enter a valid 10-digit WhatsApp number");
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailValue)) {
      setError("Enter a valid email address");
      return;
    }
    if (!houseNo || !street || !area || !city) {
      setError("Please fill in your residential address details");
      return;
    }

    setBusy(true);
    setError("");
    const payload: SignupData = {
      displayName,
      email: emailValue,
      age: ageValue,
      dob: dobValue,
      gender,
      contactNumber: contactValue,
      whatsappNumber: whatsappValue,
      houseNo,
      buildingName,
      street,
      area,
      city,
      healthCondition: health,
      healthNote,
    };

    try {
      await authRequest("/auth/signup/send-otp", payload);
      saveExtendedProfile(emailValue, {
        dob: dobValue,
        gender,
        contactNumber: contactValue,
        whatsappNumber: whatsappValue,
        houseNo,
        buildingName,
        street,
        area,
        city,
      });
      setEmail(emailValue);
      setSignupData(payload);
      navigate(`/verify?mode=signup&email=${encodeURIComponent(emailValue)}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not send verification code.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="screen split-auth-screen form-screen signup-screen">
      <div className="auth-hero-banner auth-hero-banner--compact">
        <div className="hero-orb hero-orb--1" aria-hidden="true" />
        <div className="hero-orb hero-orb--2" aria-hidden="true" />
        <header className="form-header form-header--hero">
          <BackButton onClick={() => navigate("/")} />
          <button type="button" className="brand-link brand-link--hero" onClick={() => navigate("/")} aria-label="Aniket Fitness home">
            <BrandLogo showName compact />
          </button>
          <div className="form-header-right">
            <span className="progress-count progress-count--hero">
              01 <i /> 02
            </span>
            <ThemeToggleButton dark={dark} onToggle={onToggleDark} />
          </div>
        </header>

        <div className="hero-copy-block">
          <h2>
            Create Your Account and <span>Elevate</span> Your Fitness
          </h2>
          <div className="hero-mini-card" aria-hidden="true">
            <div className="hero-mini-card__bar" />
            <div className="hero-mini-card__row">
              <span className="hero-mini-card__dot" />
              <span className="hero-mini-card__line" />
            </div>
            <div className="hero-mini-card__row">
              <span className="hero-mini-card__dot" />
              <span className="hero-mini-card__line short" />
            </div>
          </div>
        </div>
      </div>

      <section className="auth-sheet">
        <div className="sheet-heading">
          <h1>Sign up</h1>
          <p className="sheet-switch">
            Already have an account?{" "}
            <button type="button" onClick={() => navigate("/login")}>
              Login
            </button>
          </p>
        </div>

        <form className="signup-form" onSubmit={submit}>
          <div className="form-section">
            <div className="form-section__header">
              <span className="form-section__title">Personal Information</span>
            </div>

            <div className="form-field">
              <label className="field-label" htmlFor="name">
                Full Name
              </label>
              <div className="input-wrap input-wrap--pill">
                <span className="input-leading-icon" aria-hidden="true">
                  <Icon name="user" size={17} />
                </span>
                <input
                  id="name"
                  name="name"
                  placeholder="Enter your full name"
                  autoComplete="name"
                  onChange={() => setError("")}
                  required
                />
              </div>
            </div>

            <div className="two-fields two-fields--balanced">
              <div className="form-field">
                <label className="field-label" htmlFor="dob">
                  Date of Birth
                </label>
                <div className="input-wrap input-wrap--pill">
                  <span className="input-leading-icon" aria-hidden="true">
                    <Icon name="calendar" size={17} />
                  </span>
                  <input
                    id="dob"
                    name="dob"
                    type="date"
                    max={new Date().toISOString().split("T")[0]}
                    value={dob}
                    onChange={(e) => handleDobChange(e.target.value)}
                    required
                  />
                </div>
              </div>

              <div className="form-field age-field">
                <label className="field-label" htmlFor="age">
                  Age
                </label>
                <div className="input-wrap input-wrap--pill">
                  <input
                    id="age"
                    name="age"
                    type="number"
                    inputMode="numeric"
                    min="10"
                    max="120"
                    placeholder="Age"
                    value={age}
                    onChange={(e) => {
                      setAge(e.target.value);
                      setError("");
                    }}
                    required
                  />
                </div>
              </div>
            </div>

            <fieldset className="form-field">
              <legend className="field-label">Gender</legend>
              <div className="gender-options">
                {["Male", "Female", "Other"].map((item) => (
                  <button
                    className={gender === item ? "selected" : ""}
                    type="button"
                    key={item}
                    aria-pressed={gender === item}
                    onClick={() => setGender(item)}
                  >
                    {gender === item && <Icon name="check" size={14} />}
                    {item}
                  </button>
                ))}
              </div>
            </fieldset>

            <div className="form-field">
              <label className="field-label" htmlFor="contact-number">
                Contact Number
              </label>
              <div className="input-wrap input-wrap--pill">
                <span className="input-leading-icon" aria-hidden="true">
                  <Icon name="phone" size={17} />
                </span>
                <input
                  id="contact-number"
                  name="contact-number"
                  type="tel"
                  inputMode="tel"
                  placeholder="10-digit mobile number"
                  autoComplete="tel"
                  value={contactNumber}
                  onChange={(e) => handleContactChange(e.target.value)}
                  required
                />
              </div>
            </div>

            <div className="form-field">
              <div className="field-label-row">
                <label className="field-label" htmlFor="whatsapp-number">
                  WhatsApp Number
                </label>
                <label className="same-as-toggle">
                  <input
                    type="checkbox"
                    checked={sameAsContact}
                    onChange={(e) => handleSameAsContactChange(e.target.checked)}
                  />
                  <span>Same as contact</span>
                </label>
              </div>
              <div className="input-wrap input-wrap--pill">
                <span className="input-leading-icon" aria-hidden="true">
                  <Icon name="phone" size={17} />
                </span>
                <input
                  id="whatsapp-number"
                  name="whatsapp-number"
                  type="tel"
                  inputMode="tel"
                  placeholder="10-digit WhatsApp number"
                  value={sameAsContact ? contactNumber : whatsappNumber}
                  readOnly={sameAsContact}
                  onChange={(e) => {
                    setWhatsappNumber(e.target.value);
                    setError("");
                  }}
                  required
                />
              </div>
            </div>

            <div className="form-field">
              <label className="field-label" htmlFor="signup-email">
                Email ID
              </label>
              <div className={`input-wrap input-wrap--pill ${error ? "has-error" : ""}`}>
                <span className="input-leading-icon" aria-hidden="true">
                  <Icon name="mail" size={17} />
                </span>
                <input
                  id="signup-email"
                  name="email"
                  type="email"
                  inputMode="email"
                  placeholder="Enter your email address"
                  autoComplete="email"
                  onChange={() => setError("")}
                  required
                />
              </div>
            </div>
          </div>

          <div className="form-section">
            <div className="form-section__header">
              <span className="form-section__title">Residential Address</span>
            </div>

            <div className="two-fields two-fields--equal">
              <div className="form-field">
                <label className="field-label" htmlFor="house-no">
                  House / Flat No.
                </label>
                <div className="input-wrap input-wrap--pill">
                  <span className="input-leading-icon" aria-hidden="true">
                    <Icon name="home" size={17} />
                  </span>
                  <input
                    id="house-no"
                    name="house-no"
                    placeholder="e.g. A-204"
                    onChange={() => setError("")}
                    required
                  />
                </div>
              </div>

              <div className="form-field">
                <label className="field-label" htmlFor="building-name">
                  Building / Apartment
                </label>
                <div className="input-wrap input-wrap--pill">
                  <input
                    id="building-name"
                    name="building-name"
                    placeholder="Building name"
                    onChange={() => setError("")}
                  />
                </div>
              </div>
            </div>

            <div className="form-field">
              <label className="field-label" htmlFor="street">
                Street
              </label>
              <div className="input-wrap input-wrap--pill">
                <input
                  id="street"
                  name="street"
                  placeholder="Street / Road name"
                  autoComplete="street-address"
                  onChange={() => setError("")}
                  required
                />
              </div>
            </div>

            <div className="two-fields two-fields--equal">
              <div className="form-field">
                <label className="field-label" htmlFor="area">
                  Area / Locality
                </label>
                <div className="input-wrap input-wrap--pill">
                  <input
                    id="area"
                    name="area"
                    placeholder="Area / Locality"
                    onChange={() => setError("")}
                    required
                  />
                </div>
              </div>

              <div className="form-field">
                <label className="field-label" htmlFor="city">
                  City
                </label>
                <div className="input-wrap input-wrap--pill">
                  <span className="input-leading-icon" aria-hidden="true">
                    <Icon name="pin" size={17} />
                  </span>
                  <input
                    id="city"
                    name="city"
                    placeholder="City"
                    autoComplete="address-level2"
                    onChange={() => setError("")}
                    required
                  />
                </div>
              </div>
            </div>
          </div>

          <fieldset>
            <legend className="field-label">Any health conditions?</legend>
            <p className="field-help">This helps us recommend safer workouts.</p>
            <div className="health-options">
              {["None", "Injury", "Medical", "Other"].map((item) => (
                <button
                  className={health === item ? "selected" : ""}
                  type="button"
                  key={item}
                  onClick={() => setHealth(item)}
                >
                  {health === item && <Icon name="check" size={14} />}
                  {item}
                </button>
              ))}
            </div>
            {health !== "None" && (
              <textarea
                className="plain-input health-note"
                name="health-note"
                placeholder="Share anything your trainer should know..."
                rows={2}
              />
            )}
          </fieldset>

          {error && (
            <p className="error-text" role="alert">
              {error}
            </p>
          )}

          <label className="consent">
            <input type="checkbox" required />
            <span>
              I confirm these details are correct and agree to the{" "}
              <a href="#terms" onClick={(e) => e.preventDefault()}>
                terms
              </a>
              .
            </span>
          </label>

          <button className="primary-button full-width pill-cta" type="submit" disabled={busy}>
            {busy ? (
              <>
                <span className="btn-spinner" aria-hidden="true" /> Sending code…
              </>
            ) : (
              <>
                Send verification code <Icon name="arrow" size={16} />
              </>
            )}
          </button>
        </form>

        <div className="divider">
          <span>Or Continue With</span>
        </div>

        <a className="google-button pill-cta" href="/oauth2/authorization/google">
          <Icon name="google" size={20} /> Continue with Google
        </a>
      </section>
    </div>
  );
}

function OtpScreen({
  navigate,
  email,
  signupData,
  onVerified,
  dark,
  onToggleDark,
}: {
  navigate: (path: string) => void;
  email: string;
  signupData: SignupData | null;
  onVerified: (result: AuthResult, isNew: boolean) => void;
  dark: boolean;
  onToggleDark: () => void;
}) {
  const params = new URLSearchParams(window.location.search);
  const mode = params.get("mode") === "signup" ? "signup" : "login";
  const resolvedEmail = params.get("email") || email;

  const [digits, setDigits] = useState(["", "", "", "", "", ""]);
  const [error, setError] = useState("");
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const [resending, setResending] = useState(false);
  const inputs = useRef<Array<HTMLInputElement | null>>([]);

  function changeDigit(index: number, value: string) {
    const clean = value.replace(/\D/g, "");
    if (clean.length > 1) {
      const next = [...digits];
      for (let i = 0; i < 6 && index + i < 6; i++) {
        next[index + i] = clean[i];
      }
      setDigits(next);
      setError("");
      setStatus("");
      const focusIdx = Math.min(5, index + clean.length);
      inputs.current[focusIdx]?.focus();
      return;
    }
    const digit = clean.slice(-1);
    const next = [...digits];
    next[index] = digit;
    setDigits(next);
    setError("");
    setStatus("");
    if (digit && index < 5) inputs.current[index + 1]?.focus();
  }

  function keyDown(index: number, event: KeyboardEvent<HTMLInputElement>) {
    if (event.key === "Backspace" && !digits[index] && index > 0) {
      inputs.current[index - 1]?.focus();
    }
  }

  async function verify(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    if (digits.some((digit) => !digit)) {
      setError("Enter the complete 6-digit code");
      return;
    }
    if (!resolvedEmail) {
      setError("Missing email address. Please go back and try again.");
      return;
    }
    setBusy(true);
    setError("");
    setStatus("");
    try {
      const res = await authRequest(`/auth/${mode}/verify-otp`, {
        email: resolvedEmail,
        otp: digits.join(""),
      });
      onVerified(
        { redirect: res.redirect || "/client/dashboard", role: res.role },
        mode === "signup"
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : "The code could not be verified.");
    } finally {
      setBusy(false);
    }
  }

  async function resend() {
    if (resending) return;
    setResending(true);
    setError("");
    setStatus("");
    try {
      const values: Record<string, string> =
        mode === "login"
          ? { email: resolvedEmail }
          : signupData ?? (() => {
              throw new Error("Please return to sign up and enter your details again.");
            })();
      const res = await authRequest(`/auth/${mode}/send-otp`, values);
      setStatus(res.message || "A new verification code has been sent.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "We could not resend the code.");
    } finally {
      setResending(false);
    }
  }

  return (
    <div className="screen form-screen">
      <header className="form-header">
        <BackButton onClick={() => navigate(mode === "signup" ? "/signup" : "/login")} />
        <button type="button" className="brand-link" onClick={() => navigate("/")} aria-label="Aniket Fitness home">
          <BrandLogo showName compact />
        </button>
        <div className="form-header-right">
          <ThemeToggleButton dark={dark} onToggle={onToggleDark} />
        </div>
      </header>

      <div className="otp-symbol">
        <Icon name="lock" size={28} />
        <span />
      </div>

      <div className="form-intro compact animate-in">
        <p className="step-label">SECURE VERIFICATION</p>
        <h1>
          Check your
          <br />
          inbox<span>.</span>
        </h1>
        <p>
          We sent a 6-digit code to <strong>{resolvedEmail || "your email"}</strong>. Enter it below to continue.
        </p>
      </div>

      <form onSubmit={verify}>
        <div className="otp-row" aria-label="One-time password">
          {digits.map((digit, index) => (
            <input
              key={index}
              ref={(element) => {
                inputs.current[index] = element;
              }}
              className={error ? "otp-error" : ""}
              aria-label={`Digit ${index + 1}`}
              inputMode="numeric"
              autoComplete={index === 0 ? "one-time-code" : "off"}
              maxLength={6}
              value={digit}
              onChange={(event) => changeDigit(index, event.target.value)}
              onKeyDown={(event) => keyDown(index, event)}
            />
          ))}
        </div>
        {error && (
          <p className="error-text centered" role="alert">
            {error}
          </p>
        )}
        {status && (
          <p className="status-text" role="status">
            {status}
          </p>
        )}
        <p className="otp-hint">Check Spam or Promotions if you don’t see it within 30 seconds.</p>
        <button className="primary-button full-width" type="submit" disabled={busy}>
          {busy ? (
            <>
              <span className="btn-spinner" aria-hidden="true" /> Verifying…
            </>
          ) : (
            <>
              Verify &amp; continue <Icon name="arrow" size={16} />
            </>
          )}
        </button>
      </form>

      <button className="resend-button" type="button" onClick={resend} disabled={resending}>
        Didn&apos;t receive it? <strong>{resending ? "Resending…" : "Resend code"}</strong>
      </button>
    </div>
  );
}

function WelcomeScreen({
  onContinue,
  dark,
  onToggleDark,
}: {
  onContinue: () => void;
  dark: boolean;
  onToggleDark: () => void;
}) {
  const params = new URLSearchParams(window.location.search);
  const isNew = params.get("new") === "true";

  return (
    <div className="screen welcome-screen">
      <div className="welcome-topbar">
        <BrandLogo showName />
        <ThemeToggleButton dark={dark} onToggle={onToggleDark} />
      </div>

      <div className="success-mark">
        <Icon name="check" size={38} />
      </div>
      <p className="step-label">{isNew ? "PROFILE CREATED" : "LOGIN COMPLETE"}</p>
      <h1>
        {isNew ? (
          <>
            YOU’RE IN<span>.</span>
          </>
        ) : (
          <>
            WELCOME
            <br />
            BACK<span>.</span>
          </>
        )}
      </h1>
      <p>
        {isNew
          ? "Your strongest chapter starts now. Let’s build something powerful."
          : "Your next session is waiting. Let’s get back to work."}
      </p>
      <button type="button" className="primary-button full-width" onClick={onContinue}>
        Explore Aniket Fitness <Icon name="arrow" size={16} />
      </button>
    </div>
  );
}

function screenFromPath(pathname: string): Screen {
  if (pathname === "/login") return "login";
  if (pathname === "/signup" || pathname === "/register") return "signup";
  if (pathname === "/verify") return "verify";
  if (pathname === "/welcome") return "welcome";
  return "index";
}

const SCREEN_RANK: Record<Screen, number> = {
  index: 0,
  login: 1,
  signup: 1,
  verify: 2,
  welcome: 3,
};

export default function AuthApp({
  dark,
  onToggleDark,
  onAuthenticated,
  canInstall,
  onInstall,
}: {
  dark: boolean;
  onToggleDark: () => void;
  onAuthenticated: (redirect: string, role?: string) => void;
  canInstall: boolean;
  onInstall: () => Promise<boolean>;
}) {
  const [screen, setScreen] = useState<Screen>(() => screenFromPath(window.location.pathname));
  const [transitionDir, setTransitionDir] = useState<"initial" | "forward" | "back" | "tab">("initial");
  const [exitingToDashboard, setExitingToDashboard] = useState(false);
  const [email, setEmail] = useState("");
  const [signupData, setSignupData] = useState<SignupData | null>(null);
  const [authResult, setAuthResult] = useState<AuthResult | null>(null);

  useEffect(() => {
    const syncScreen = () => {
      const next = screenFromPath(window.location.pathname);
      setScreen((prev) => {
        if (next !== prev) {
          if (SCREEN_RANK[next] > SCREEN_RANK[prev]) setTransitionDir("forward");
          else if (SCREEN_RANK[next] < SCREEN_RANK[prev]) setTransitionDir("back");
          else setTransitionDir("tab");
        }
        return next;
      });
    };
    window.addEventListener("popstate", syncScreen);
    return () => window.removeEventListener("popstate", syncScreen);
  }, []);

  const navigate = (path: string) => {
    window.history.pushState(null, "", path);
    const cleanPath = path.split("?")[0];
    const next = screenFromPath(cleanPath);
    setScreen((prev) => {
      if (next !== prev) {
        if (SCREEN_RANK[next] > SCREEN_RANK[prev]) setTransitionDir("forward");
        else if (SCREEN_RANK[next] < SCREEN_RANK[prev]) setTransitionDir("back");
        else setTransitionDir("tab");
      }
      return next;
    });
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const handleVerified = (result: AuthResult, isNew: boolean) => {
    setAuthResult(result);
    navigate(isNew ? "/welcome?new=true" : "/welcome");
  };

  const enterDashboard = () => {
    if (exitingToDashboard) return;
    setExitingToDashboard(true);
    const proceed = (target: string, userRole?: string) => {
      window.setTimeout(() => onAuthenticated(target, userRole), 420);
    };
    if (authResult) {
      proceed(authResult.redirect, authResult.role);
      return;
    }
    fetch("/api/client/session", { credentials: "same-origin" })
      .then((res) => (res.ok ? res.json() : null))
      .then((json: { authenticated?: boolean; role?: string } | null) => {
        if (json?.authenticated) {
          const r = (json.role || "CLIENT").toUpperCase();
          const target = r === "TRAINER" || r === "ADMIN" ? "/trainer/dashboard" : "/client/dashboard";
          proceed(target, r);
        } else {
          setExitingToDashboard(false);
          navigate("/login");
        }
      })
      .catch(() => {
        setExitingToDashboard(false);
        navigate("/login");
      });
  };

  return (
    <main className={`auth-app ${dark ? "dark" : "light"}`}>
      <section
        className={`phone-frame ${exitingToDashboard ? "is-exiting" : ""}`}
        aria-label="Aniket Fitness application"
      >
        <div key={screen} className={`screen-stage screen-stage--${transitionDir}`}>
          {screen === "index" && (
            <HomeScreen
              navigate={navigate}
              dark={dark}
              onToggleDark={onToggleDark}
              canInstall={canInstall}
              onInstall={onInstall}
            />
          )}
          {screen === "login" && (
            <LoginScreen
              navigate={navigate}
              email={email}
              setEmail={setEmail}
              dark={dark}
              onToggleDark={onToggleDark}
            />
          )}
          {screen === "signup" && (
            <SignupScreen
              navigate={navigate}
              setEmail={setEmail}
              setSignupData={setSignupData}
              dark={dark}
              onToggleDark={onToggleDark}
            />
          )}
          {screen === "verify" && (
            <OtpScreen
              navigate={navigate}
              email={email}
              signupData={signupData}
              onVerified={handleVerified}
              dark={dark}
              onToggleDark={onToggleDark}
            />
          )}
          {screen === "welcome" && (
            <WelcomeScreen
              onContinue={enterDashboard}
              dark={dark}
              onToggleDark={onToggleDark}
            />
          )}
        </div>
      </section>
    </main>
  );
}
