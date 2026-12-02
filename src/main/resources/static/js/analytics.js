/**
 * AniketFitness — Analytics Chart Helper v4.0
 * Twitter-minimalist + Crimson Red (#DC2626) & Ink Black (#0F1419)
 */
window.AnfCharts = {
  colors: {
    primary: '#0F1419',
    accent: '#DC2626',
    accentLight: 'rgba(220, 38, 38, 0.10)',
    success: '#16A34A',
    successLight: 'rgba(22, 163, 74, 0.10)',
    danger: '#DC2626',
    dangerLight: 'rgba(220, 38, 38, 0.10)',
    info: '#1D9BF0',
    infoLight: 'rgba(29, 155, 240, 0.10)',
    muted: '#536471',
    border: '#EFF3F4',
    surface: '#FFFFFF',
    gridLine: 'rgba(15, 20, 25, 0.05)'
  },

  baseOptions: {
    responsive: true,
    maintainAspectRatio: false,
    interaction: {
      mode: 'index',
      intersect: false
    },
    plugins: {
      legend: { display: false },
      tooltip: {
        backgroundColor: '#0F1419',
        titleColor: '#FFFFFF',
        bodyColor: 'rgba(255,255,255,0.85)',
        borderColor: 'rgba(255,255,255,0.10)',
        borderWidth: 1,
        cornerRadius: 8,
        padding: { top: 10, right: 14, bottom: 10, left: 14 },
        titleFont: { size: 12, weight: '600', family: 'Inter' },
        bodyFont: { size: 12, weight: '400', family: 'Inter' },
        displayColors: false,
        caretSize: 0,
        boxPadding: 4
      }
    },
    scales: {
      x: {
        grid: { display: false },
        ticks: {
          font: { size: 11, weight: '500', family: 'Inter' },
          color: '#536471',
          padding: 8
        },
        border: { display: false }
      },
      y: {
        grid: {
          color: 'rgba(15, 20, 25, 0.05)',
          lineWidth: 1,
          drawBorder: false
        },
        ticks: {
          font: { size: 11, weight: '500', family: 'Inter' },
          color: '#536471',
          padding: 8,
          maxTicksLimit: 6
        },
        border: { display: false },
        beginAtZero: true
      }
    },
    elements: {
      point: { radius: 0, hoverRadius: 5, hitRadius: 20, hoverBorderWidth: 2 },
      line: { tension: 0.35, borderWidth: 2 },
      bar: { borderRadius: 4, borderWidth: 0 }
    },
    animation: {
      duration: 450,
      easing: 'easeOutQuart'
    }
  },

  createLineChart(canvasId, labels, datasets, options = {}) {
    const ctx = document.getElementById(canvasId);
    if (!ctx) return null;

    const chartDatasets = datasets.map((ds, i) => ({
      label: ds.label || 'Dataset ' + (i + 1),
      data: ds.data,
      borderColor: ds.color || this.colors.accent,
      backgroundColor: ds.fillColor || this.colors.accentLight,
      fill: ds.fill !== undefined ? ds.fill : true,
      pointBackgroundColor: ds.color || this.colors.accent,
      pointBorderColor: this.colors.surface,
      pointBorderWidth: 2,
      ...ds.extra
    }));

    return new Chart(ctx, {
      type: 'line',
      data: { labels, datasets: chartDatasets },
      options: { ...this.baseOptions, ...options }
    });
  },

  createBarChart(canvasId, labels, datasets, options = {}) {
    const ctx = document.getElementById(canvasId);
    if (!ctx) return null;

    const chartDatasets = datasets.map((ds, i) => ({
      label: ds.label || 'Dataset ' + (i + 1),
      data: ds.data,
      backgroundColor: ds.color || this.colors.primary,
      hoverBackgroundColor: ds.hoverColor || this.colors.accent,
      barPercentage: 0.55,
      categoryPercentage: 0.8,
      ...ds.extra
    }));

    return new Chart(ctx, {
      type: 'bar',
      data: { labels, datasets: chartDatasets },
      options: { ...this.baseOptions, ...options }
    });
  },

  createDoughnutChart(canvasId, labels, data, colors, options = {}) {
    const ctx = document.getElementById(canvasId);
    if (!ctx) return null;

    return new Chart(ctx, {
      type: 'doughnut',
      data: {
        labels,
        datasets: [{
          data,
          backgroundColor: colors || [this.colors.accent, this.colors.success, this.colors.info, this.colors.muted],
          borderWidth: 0,
          cutout: '72%',
          borderRadius: 4
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: false },
          tooltip: this.baseOptions.plugins.tooltip
        },
        animation: { duration: 450, easing: 'easeOutQuart' }
      }
    });
  },

  destroy(chart) {
    if (chart && typeof chart.destroy === 'function') {
      chart.destroy();
    }
  },

  renderBarChart(canvasId, labels, data, label = 'Volume (KG)', color) {
    return this.createBarChart(canvasId, labels, [{
      label,
      data,
      color: color || this.colors.primary
    }]);
  },

  renderLineChart(canvasId, labels, data, label = 'Trend', color) {
    return this.createLineChart(canvasId, labels, [{
      label,
      data,
      color: color || this.colors.accent
    }]);
  }
};
