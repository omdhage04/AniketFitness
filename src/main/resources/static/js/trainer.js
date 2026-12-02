/**
 * AniketFitness — Trainer Dashboard Controller v3.0
 * Table filtering, muscle group selection, client multi-select
 */
window.AnfTrainer = {
  filterTable(inputId, tableId) {
    const input = document.getElementById(inputId);
    const table = document.getElementById(tableId);
    if (!input || !table) return;

    const query = input.value.toLowerCase().trim();
    const rows = table.querySelectorAll('tbody tr');

    rows.forEach(row => {
      const text = row.textContent.toLowerCase();
      row.style.display = text.includes(query) ? '' : 'none';
    });

    const countEl = document.getElementById(tableId + '-count');
    if (countEl) {
      const visible = Array.from(rows).filter(r => r.style.display !== 'none').length;
      countEl.textContent = visible;
    }
  },

  toggleMuscleGroup(card, groupName) {
    const wasSelected = card.classList.contains('selected');
    document.querySelectorAll('.anf-muscle-card').forEach(c => c.classList.remove('selected'));

    if (!wasSelected) {
      card.classList.add('selected');
      this.showExercisesForGroup(groupName);
    } else {
      this.showExercisesForGroup(null);
    }
  },

  showExercisesForGroup(groupName) {
    const items = document.querySelectorAll('[data-muscle-group]');
    items.forEach(item => {
      if (!groupName || item.dataset.muscleGroup === groupName) {
        item.style.display = '';
      } else {
        item.style.display = 'none';
      }
    });

    const label = document.getElementById('active-muscle-group');
    if (label) {
      label.textContent = groupName || 'All Exercises';
    }
  },

  toggleClientSelect(checkbox, clientId) {
    const row = checkbox.closest('tr') || checkbox.closest('[data-client-row]');
    if (row) {
      row.classList.toggle('selected', checkbox.checked);
    }
    this.updateSelectedCount();
  },

  toggleSelectAll(masterCheckbox) {
    const checkboxes = document.querySelectorAll('.client-checkbox');
    checkboxes.forEach(cb => {
      cb.checked = masterCheckbox.checked;
      const row = cb.closest('tr') || cb.closest('[data-client-row]');
      if (row) row.classList.toggle('selected', cb.checked);
    });
    this.updateSelectedCount();
  },

  updateSelectedCount() {
    const checked = document.querySelectorAll('.client-checkbox:checked');
    const countEl = document.getElementById('selected-client-count');
    const actionsEl = document.getElementById('bulk-actions');
    if (countEl) countEl.textContent = checked.length;
    if (actionsEl) {
      actionsEl.style.display = checked.length > 0 ? 'flex' : 'none';
    }
  },

  switchTab(tabGroup, tabName) {
    document.querySelectorAll('[data-tab-group="' + tabGroup + '"]').forEach(tab => {
      tab.classList.toggle('active', tab.dataset.tab === tabName);
    });
    document.querySelectorAll('[data-tab-content="' + tabGroup + '"]').forEach(panel => {
      panel.classList.toggle('hidden', panel.dataset.tabPanel !== tabName);
    });
  }
};

/* Compatibility alias for existing TrainerUI inline handlers */
window.TrainerUI = {
  filterTable(inputId, selector) {
    const input = document.getElementById(inputId);
    if (!input) return;
    const query = input.value.toLowerCase().trim();
    const items = document.querySelectorAll(selector);
    items.forEach(item => {
      const text = item.textContent.toLowerCase();
      item.style.display = text.includes(query) ? '' : 'none';
    });
  },
  selectMuscleGroup(card, groupName) {
    document.querySelectorAll('.anf-muscle-card, .muscle-card').forEach(c => c.classList.remove('selected'));
    if (card && groupName !== 'All') card.classList.add('selected');
    const title = document.getElementById('selected-muscle-title');
    if (title) title.textContent = groupName === 'All' ? 'All Exercises' : groupName + ' Exercises';
    document.querySelectorAll('[data-muscle]').forEach(item => {
      const match = groupName === 'All' || item.dataset.muscle === groupName;
      item.classList.toggle('hidden', !match);
    });
  },
  toggleSelectAllClients(masterCheckbox, cbSelector) {
    const cbs = document.querySelectorAll(cbSelector);
    cbs.forEach(cb => { cb.checked = masterCheckbox.checked; });
    this.updateSelectedCount(cbSelector, 'selected-clients-count');
  },
  updateSelectedCount(cbSelector, countId) {
    const count = document.querySelectorAll(cbSelector + ':checked').length;
    const el = document.getElementById(countId);
    if (el) el.textContent = count;
  }
};
