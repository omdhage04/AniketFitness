/**
 * AniketFitness — Client Controller v3.0
 * Rest timer, immutable set submission, volume calculation
 */
window.AnfClient = {
  _restInterval: null,
  _restSeconds: 0,

  startRestTimer(seconds) {
    this.stopRestTimer();
    this._restSeconds = seconds || 90;
    const display = document.getElementById('rest-timer-display');
    const container = document.getElementById('rest-timer-container');
    if (container) container.classList.remove('hidden');

    this._restInterval = setInterval(() => {
      this._restSeconds--;
      if (display) {
        const m = Math.floor(this._restSeconds / 60);
        const s = this._restSeconds % 60;
        display.textContent = m + ':' + (s < 10 ? '0' : '') + s;
      }
      if (this._restSeconds <= 0) {
        this.stopRestTimer();
        if (window.AnfUI) window.AnfUI.toast('Rest complete — next set!', 'success');
        if (navigator.vibrate) navigator.vibrate([200, 100, 200]);
      }
    }, 1000);
  },

  stopRestTimer() {
    clearInterval(this._restInterval);
    this._restInterval = null;
    const container = document.getElementById('rest-timer-container');
    if (container) container.classList.add('hidden');
  },

  skipRestTimer() {
    this.stopRestTimer();
    if (window.AnfUI) window.AnfUI.toast('Rest skipped', 'info');
  },

  submitSet(setNumber) {
    const block = document.getElementById('set-block-' + setNumber);
    if (!block) return;

    const inputs = block.querySelectorAll('.anf-set-input');
    let valid = true;
    inputs.forEach(inp => {
      if (!inp.value || parseFloat(inp.value) <= 0) {
        valid = false;
        inp.style.borderColor = 'var(--anf-danger)';
        setTimeout(() => { inp.style.borderColor = ''; }, 1500);
      }
    });

    if (!valid) {
      if (window.AnfUI) window.AnfUI.toast('Please fill all fields', 'warning');
      return;
    }

    inputs.forEach(inp => {
      inp.disabled = true;
    });

    block.classList.remove('active');
    block.classList.add('completed');

    const nextBlock = document.getElementById('set-block-' + (setNumber + 1));
    if (nextBlock) {
      nextBlock.classList.remove('locked');
      nextBlock.classList.add('active');
      const nextInputs = nextBlock.querySelectorAll('.anf-set-input');
      nextInputs.forEach(inp => inp.disabled = false);
      if (nextInputs.length) nextInputs[0].focus();
    }

    if (window.AnfUI) window.AnfUI.toast('Set ' + setNumber + ' recorded', 'success');
    this.startRestTimer(90);
    this.updateTotalVolume();
  },

  updateTotalVolume() {
    let totalVolume = 0;
    document.querySelectorAll('.anf-set-block.completed').forEach(block => {
      const inputs = block.querySelectorAll('.anf-set-input');
      if (inputs.length >= 2) {
        const weight = parseFloat(inputs[0].value) || 0;
        const reps = parseFloat(inputs[1].value) || 0;
        totalVolume += weight * reps;
      }
    });

    const volumeEl = document.getElementById('total-volume');
    if (volumeEl) {
      if (window.AnfUI) {
        window.AnfUI.animateCount(volumeEl, totalVolume);
      } else {
        volumeEl.textContent = totalVolume;
      }
    }
  },

  confirmAttendance(status) {
    const confirmBtn = document.getElementById('btn-confirm');
    const notAvailBtn = document.getElementById('btn-not-available');

    if (status === 'confirmed') {
      if (confirmBtn) {
        confirmBtn.disabled = true;
        confirmBtn.textContent = 'Confirmed ✓';
      }
      if (notAvailBtn) notAvailBtn.disabled = true;
      if (window.AnfUI) window.AnfUI.toast('Attendance confirmed!', 'success');
    } else {
      if (notAvailBtn) {
        notAvailBtn.disabled = true;
        notAvailBtn.textContent = 'Marked Unavailable';
      }
      if (confirmBtn) confirmBtn.disabled = true;
      if (window.AnfUI) window.AnfUI.toast('Marked as not available', 'info');
    }
  }
};

/* Compatibility alias for ClientUI inline handlers */
window.ClientUI = {
  _timer: null,
  startRestTimer(seconds = 90) {
    clearInterval(this._timer);
    let remaining = seconds;
    const display = document.getElementById('rest-timer-display');
    const tick = () => {
      if (display) {
        const m = Math.floor(remaining / 60);
        const s = remaining % 60;
        display.textContent = `${m}:${s < 10 ? '0' : ''}${s} remaining`;
      }
      if (remaining <= 0) {
        clearInterval(this._timer);
        if (display) display.textContent = 'Rest complete!';
        if (window.AnfUI) window.AnfUI.toast('Rest complete — next set!', 'success');
      }
      remaining--;
    };
    tick();
    this._timer = setInterval(tick, 1000);
  },
  submitSet(n) {
    const wEl = document.getElementById('set-weight-' + n);
    const rEl = document.getElementById('set-reps-' + n);
    const volEl = document.getElementById('set-vol-' + n);
    const btnEl = document.getElementById('set-btn-' + n);
    const block = document.getElementById('set-block-' + n);
    if (!wEl || !rEl) return;
    const w = parseFloat(wEl.value) || 0;
    const r = parseInt(rEl.value, 10) || 0;
    if (w <= 0 || r <= 0) {
      if (window.AnfUI) window.AnfUI.toast('Enter valid weight and reps', 'warning');
      return;
    }
    const vol = Math.round(w * r);
    wEl.disabled = true;
    rEl.disabled = true;
    if (volEl) {
      volEl.textContent = vol + ' KG';
      volEl.className = 'text-[11px] font-semibold text-anf-success tabular-nums';
    }
    if (btnEl) {
      btnEl.disabled = true;
      btnEl.textContent = 'Saved';
      btnEl.className = 'anf-btn anf-btn-sm anf-btn-success shrink-0';
    }
    if (block) {
      block.classList.remove('border-anf-accent');
      block.classList.add('opacity-90');
    }
    const next = document.getElementById('set-block-' + (n + 1));
    if (next) {
      next.classList.remove('opacity-50', 'pointer-events-none');
      next.classList.add('border-anf-accent');
    }
    let total = 0;
    document.querySelectorAll('[data-set-volume]').forEach(el => {
      total += parseFloat(el.textContent) || 0;
    });
    const totalEl = document.getElementById('exercise-total-volume');
    if (totalEl) totalEl.textContent = total + ' KG';
    if (window.AnfUI) window.AnfUI.toast('Set ' + n + ' locked (' + vol + ' KG)', 'success');
    this.startRestTimer(90);
  }
};
