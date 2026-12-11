/**
 * AniketFitness — UI Controller v3.0
 * Kotak811-inspired: Lucide Icons, subtle animations, toast, modal, bottom sheet, launch curtain
 */
window.AnfUI = {
  _toastTimer: null,

  init() {
    this.initIcons();
    this.initAnimations();
    this.initPageTransition();
  },

  initIcons() {
    if (window.lucide && typeof window.lucide.createIcons === 'function') {
      window.lucide.createIcons();
    }
  },

  initAnimations() {
    const items = document.querySelectorAll('[data-animate]');
    if (!items.length) return;

    if ('IntersectionObserver' in window) {
      const observer = new IntersectionObserver((entries) => {
        entries.forEach(entry => {
          if (entry.isIntersecting) {
            const el = entry.target;
            const delay = el.dataset.animateDelay || 0;
            el.style.animationDelay = delay + 'ms';
            el.classList.add('anf-reveal');
            observer.unobserve(el);
          }
        });
      }, { threshold: 0.1, rootMargin: '0px 0px -20px 0px' });

      items.forEach((el, idx) => {
        if (!el.dataset.animateDelay) {
          el.dataset.animateDelay = Math.min(idx * 40, 200);
        }
        observer.observe(el);
      });
    } else {
      items.forEach((el, idx) => {
        el.style.animationDelay = Math.min(idx * 40, 200) + 'ms';
        el.classList.add('anf-reveal');
      });
    }
  },

  _navBound: false,
  _prefetchMap: new Map(),
  _loadedScripts: new Set(),

  initPageTransition() {
    if (this._navBound) return;
    this._navBound = true;

    document.querySelectorAll('script[src]').forEach(s => {
      try { this._loadedScripts.add(new URL(s.src, location.origin).href); } catch (_) {}
    });

    const canPrefetch = !('connection' in navigator && navigator.connection.saveData);

    const shouldIntercept = (link) => {
      if (!link || link.origin !== location.origin) return false;
      if (link.hasAttribute('download') || link.target || link.hasAttribute('data-no-pjax')) return false;
      const hrefAttr = link.getAttribute('href') || '';
      if (!hrefAttr || hrefAttr.startsWith('#') || hrefAttr.startsWith('javascript:')) return false;
      const url = new URL(link.href);
      if (url.pathname.startsWith('/api/') || url.pathname === '/logout') return false;
      return true;
    };

    const prefetchUrl = (href) => {
      if (!canPrefetch) return null;
      const existing = this._prefetchMap.get(href);
      if (existing && (Date.now() - existing.ts) < 15000) return existing.promise;
      const promise = fetch(href, {
        method: 'GET',
        credentials: 'same-origin',
        headers: { 'X-Requested-With': 'AnfPJAX' }
      }).then(res => {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.text().then(html => ({ html, finalUrl: res.url || href }));
      }).catch(err => {
        this._prefetchMap.delete(href);
        throw err;
      });
      this._prefetchMap.set(href, { ts: Date.now(), promise });
      return promise;
    };

    // Prefetch on touch/pointerdown (~100ms head-start before click) and pointerover
    const warmLink = (event) => {
      const link = event.target.closest('a[href]');
      if (shouldIntercept(link)) prefetchUrl(link.href);
    };
    document.addEventListener('pointerdown', warmLink, { passive: true });
    document.addEventListener('pointerover', warmLink, { passive: true });

    // Intercept clicks for instant in-memory PJAX swap (avoids re-running Tailwind CDN)
    document.addEventListener('click', (event) => {
      if (event.defaultPrevented || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) return;
      const link = event.target.closest('a[href]');
      if (!shouldIntercept(link)) return;
      if (link.href === location.href) {
        event.preventDefault();
        window.scrollTo({ top: 0, behavior: 'smooth' });
        return;
      }
      event.preventDefault();
      this.navigateTo(link.href, true);
    });

    window.addEventListener('popstate', () => {
      this.navigateTo(location.href, false);
    });
  },

  async navigateTo(targetUrl, pushState = true) {
    try {
      document.body.style.overflow = '';
      const cached = this._prefetchMap.get(targetUrl);
      const data = await (cached ? cached.promise : fetch(targetUrl, {
        method: 'GET',
        credentials: 'same-origin',
        headers: { 'X-Requested-With': 'AnfPJAX' }
      }).then(res => {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.text().then(html => ({ html, finalUrl: res.url || targetUrl }));
      }));

      this._prefetchMap.delete(targetUrl);
      const parsed = new DOMParser().parseFromString(data.html, 'text/html');
      if (!parsed.body) {
        window.location.assign(targetUrl);
        return;
      }

      const inlineScripts = [];
      const externalScripts = [];
      parsed.body.querySelectorAll('script').forEach(s => {
        if (s.src) {
          const absSrc = new URL(s.getAttribute('src'), location.origin).href;
          if (!this._loadedScripts.has(absSrc)) externalScripts.push(absSrc);
        } else if (s.textContent.trim()) {
          inlineScripts.push(s.textContent);
        }
        s.remove();
      });

      document.title = parsed.title || document.title;
      document.body.className = parsed.body.className;
      document.body.innerHTML = parsed.body.innerHTML;

      if (pushState) {
        history.pushState({ pjax: true }, '', data.finalUrl || targetUrl);
      }
      window.scrollTo(0, 0);

      for (const src of externalScripts) {
        await new Promise((resolve) => {
          const el = document.createElement('script');
          el.src = src;
          el.onload = () => { this._loadedScripts.add(src); resolve(); };
          el.onerror = resolve;
          document.body.appendChild(el);
        });
      }

      inlineScripts.forEach(code => {
        try {
          const el = document.createElement('script');
          el.textContent = code;
          document.body.appendChild(el);
          el.remove();
        } catch (_) {}
      });

      this.init();
      document.dispatchEvent(new Event('DOMContentLoaded'));
    } catch (_) {
      window.location.assign(targetUrl);
    }
  },

  toast(message, type = 'info') {
    const toast = document.getElementById('app-toast');
    const text = document.getElementById('app-toast-text');
    const dot = document.getElementById('app-toast-dot');
    if (!toast || !text) return;

    text.textContent = message;
    if (dot) {
      const colorMap = {
        success: 'var(--anf-success)',
        warning: 'var(--anf-warning)',
        danger: 'var(--anf-danger)',
        info: 'var(--anf-accent)'
      };
      dot.style.backgroundColor = colorMap[type] || colorMap.info;
    }

    toast.classList.add('visible');
    clearTimeout(this._toastTimer);
    this._toastTimer = setTimeout(() => {
      toast.classList.remove('visible');
    }, 2800);
  },

  openModal(modalId) {
    const el = document.getElementById(modalId);
    if (!el) return;
    el.classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    requestAnimationFrame(() => {
      el.classList.remove('opacity-0');
      const card = el.querySelector('[data-modal-card]');
      if (card) {
        card.classList.remove('scale-95', 'translate-y-2');
        card.classList.add('scale-100', 'translate-y-0');
      }
    });
  },

  closeModal(modalId) {
    const el = document.getElementById(modalId);
    if (!el) return;
    el.classList.add('opacity-0');
    const card = el.querySelector('[data-modal-card]');
    if (card) {
      card.classList.remove('scale-100', 'translate-y-0');
      card.classList.add('scale-95', 'translate-y-2');
    }
    setTimeout(() => {
      el.classList.add('hidden');
      document.body.style.overflow = '';
    }, 200);
  },

  openBottomSheet(sheetId) {
    const backdrop = document.getElementById(sheetId + '-backdrop');
    const sheet = document.getElementById(sheetId);
    if (backdrop) backdrop.classList.add('open');
    if (sheet) sheet.classList.add('open');
    document.body.style.overflow = 'hidden';
  },

  closeBottomSheet(sheetId) {
    const backdrop = document.getElementById(sheetId + '-backdrop');
    const sheet = document.getElementById(sheetId);
    if (sheet) sheet.classList.remove('open');
    if (backdrop) backdrop.classList.remove('open');
    setTimeout(() => {
      document.body.style.overflow = '';
    }, 300);
  },

  toggleMobileDrawer() {
    const backdrop = document.getElementById('drawer-backdrop');
    const drawer = document.getElementById('trainer-mobile-drawer');
    if (!drawer) return;
    const isOpen = drawer.classList.contains('open');
    if (isOpen) {
      drawer.classList.remove('open');
      if (backdrop) backdrop.classList.remove('open');
      setTimeout(() => { document.body.style.overflow = ''; }, 300);
    } else {
      drawer.classList.add('open');
      if (backdrop) backdrop.classList.add('open');
      document.body.style.overflow = 'hidden';
    }
  },

  launchWithArrow(el, targetUrl) {
    if (el) el.classList.add('launching');
    window.location.assign(targetUrl);
  },

  animateCount(element, target, duration = 600) {
    const start = parseInt(element.textContent) || 0;
    const diff = target - start;
    const startTime = performance.now();

    function update(currentTime) {
      const elapsed = currentTime - startTime;
      const progress = Math.min(elapsed / duration, 1);
      const eased = 1 - Math.pow(1 - progress, 3);
      element.textContent = Math.round(start + diff * eased);
      if (progress < 1) requestAnimationFrame(update);
    }
    requestAnimationFrame(update);
  },

  formatNumber(n) {
    return n.toString().replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  },

  showInlineAlert(target, message, type = 'info') {
    const el = typeof target === 'string' ? document.getElementById(target) : target;
    if (!el || !message) return;
    const styles = {
      error: 'border-red-500/30 bg-red-500/10 text-red-700 dark:text-red-300',
      success: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-700 dark:text-emerald-300',
      info: 'border-amber-500/35 bg-amber-500/10 text-amber-800 dark:text-amber-200'
    };
    const dot = {
      error: 'bg-red-500',
      success: 'bg-emerald-500',
      info: 'bg-amber-500'
    };
    el.className = `rounded-xl border px-3.5 py-2.5 text-xs font-medium flex items-start gap-2.5 transition-all ${styles[type] || styles.info}`;
    el.innerHTML = `<span class="w-2 h-2 rounded-full mt-1 shrink-0 ${dot[type] || dot.info}"></span><span class="leading-relaxed"></span>`;
    el.querySelector('span:last-child').textContent = message;
  },

  hideInlineAlert(target) {
    const el = typeof target === 'string' ? document.getElementById(target) : target;
    if (el) el.classList.add('hidden');
  },

  async submitAuthForm(form) {
    const response = await fetch(form.action, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8', 'Accept': 'application/json' },
      body: new URLSearchParams(new FormData(form)),
      credentials: 'same-origin'
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
      const err = new Error(data.message || 'Request failed. Please try again.');
      err.status = response.status;
      err.redirect = data.redirect || '';
      throw err;
    }
    return data;
  },

  startCooldown(button, seconds = 30) {
    if (!button) return;
    let remaining = seconds;
    button.disabled = true;
    button.textContent = `Resend code (${remaining}s)`;
    clearInterval(button._cooldownTimer);
    button._cooldownTimer = setInterval(() => {
      remaining -= 1;
      if (remaining <= 0) {
        clearInterval(button._cooldownTimer);
        button.disabled = false;
        button.textContent = 'Resend code';
      } else {
        button.textContent = `Resend code (${remaining}s)`;
      }
    }, 1000);
  }
};

document.addEventListener('DOMContentLoaded', () => {
  window.AnfUI.init();
});
