export function isIosDevice(): boolean {
  if (typeof window === "undefined") return false;
  const ua = window.navigator.userAgent || "";
  const isClassicIos = /iPad|iPhone|iPod/.test(ua);
  const isIpadOs =
    window.navigator.platform === "MacIntel" && window.navigator.maxTouchPoints > 1;
  return isClassicIos || isIpadOs;
}

export function isStandalonePwa(): boolean {
  if (typeof window === "undefined") return false;
  const nav = window.navigator as Navigator & { standalone?: boolean };
  return (
    Boolean(nav.standalone) ||
    window.matchMedia("(display-mode: standalone)").matches
  );
}

export function canShowIosInstallGuide(): boolean {
  return isIosDevice() && !isStandalonePwa();
}

export function isIosNonSafariBrowser(): boolean {
  if (!isIosDevice()) return false;
  const ua = window.navigator.userAgent || "";
  return /CriOS|FxiOS|EdgiOS|OPiOS/.test(ua);
}
