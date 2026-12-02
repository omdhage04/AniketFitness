/**
 * AniketFitness — Theme Controller v4.0
 * Default: Light Mode (Twitter-minimalist). Dark Mode only when toggled by user.
 */
(function() {
  const STORAGE_KEY = 'anf-theme';

  function readStored() {
    try { return localStorage.getItem(STORAGE_KEY); }
    catch (_) { return null; }
  }

  function getPreferred() {
    const stored = readStored();
    if (stored === 'dark' || stored === 'light') return stored;
    return 'light';
  }

  function apply(theme) {
    const html = document.documentElement;
    if (theme === 'dark') {
      html.classList.add('dark');
    } else {
      html.classList.remove('dark');
    }
    try { localStorage.setItem(STORAGE_KEY, theme); } catch (_) { /* Theme still applies for this page. */ }

    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.content = theme === 'dark' ? '#000000' : '#FFFFFF';
    }
  }

  function toggle() {
    const current = document.documentElement.classList.contains('dark') ? 'dark' : 'light';
    const next = current === 'dark' ? 'light' : 'dark';
    apply(next);

    document.querySelectorAll('[data-theme-icon]').forEach(el => {
      el.setAttribute('data-lucide', next === 'dark' ? 'sun' : 'moon');
    });

    if (window.lucide) window.lucide.createIcons();

    if (window.AnfUI) {
      window.AnfUI.toast(
        next === 'dark' ? 'Dark mode enabled' : 'Light mode enabled',
        'info'
      );
    }
  }

  apply(getPreferred());
  window.AnfTheme = { toggle, apply, getPreferred };

  if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('/service-worker.js').catch(() => {});
    });
  }
})();
