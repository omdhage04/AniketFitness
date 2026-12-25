import { useEffect } from "react";
import { isIosNonSafariBrowser } from "../utils/iosPwa";

function AppleShareIcon() {
  return (
    <svg
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.9"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M12 3v12" />
      <path d="m7.5 7.5 4.5-4.5 4.5 4.5" />
      <path d="M5 12v7a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-7" />
    </svg>
  );
}

function AddSquareIcon() {
  return (
    <svg
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.9"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <rect x="3" y="3" width="18" height="18" rx="4" />
      <path d="M12 8v8M8 12h8" />
    </svg>
  );
}

export default function IosInstallSheet({
  open,
  onClose,
}: {
  open: boolean;
  onClose: () => void;
}) {
  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  const nonSafari = isIosNonSafariBrowser();

  return (
    <div
      className="ios-install-backdrop"
      role="dialog"
      aria-modal="true"
      aria-labelledby="ios-install-title"
      onClick={onClose}
    >
      <div className="ios-install-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="ios-install-handle" aria-hidden="true" />
        <div className="ios-install-header">
          <img
            src="/assets/icons/apple-touch-icon.png"
            alt="AniketFitness app icon"
            className="ios-install-appicon"
            width={48}
            height={48}
          />
          <div>
            <h2 id="ios-install-title">Install on iPhone</h2>
            <p>Full-screen app experience & push alerts</p>
          </div>
          <button
            type="button"
            className="ios-install-close"
            onClick={onClose}
            aria-label="Close install instructions"
          >
            ✕
          </button>
        </div>

        <ol className="ios-install-steps">
          <li>
            <span className="ios-install-step-icon">
              <AppleShareIcon />
            </span>
            <div>
              <strong>1. Tap the Share button</strong>
              <small>
                {nonSafari
                  ? "Look at the top-right address bar, or open this site in Safari."
                  : "Find the Share icon at the bottom of Safari."}
              </small>
            </div>
          </li>
          <li>
            <span className="ios-install-step-icon">
              <AddSquareIcon />
            </span>
            <div>
              <strong>2. Choose “Add to Home Screen”</strong>
              <small>Scroll the share sheet menu and tap it.</small>
            </div>
          </li>
          <li>
            <span className="ios-install-step-icon ios-install-step-icon--accent">
              <span>✓</span>
            </span>
            <div>
              <strong>3. Tap “Add” in the top corner</strong>
              <small>
                Open AniketFitness from your Home Screen to enable workout &amp; 8:00 AM reminders.
              </small>
            </div>
          </li>
        </ol>

        <button type="button" className="ios-install-done" onClick={onClose}>
          Got it
        </button>
      </div>
    </div>
  );
}
