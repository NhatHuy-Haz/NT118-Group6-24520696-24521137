// Dashboard extras: appointments filter/search + weekly bookings & revenue chart
(function () {
  'use strict';

  // ---------- Rounded top corners for vertical bars (Chart.js 2.x has no borderRadius) ----------
  if (typeof Chart !== 'undefined' && Chart.elements && Chart.elements.Rectangle) {
    var Rectangle = Chart.elements.Rectangle;
    var originalDraw = Rectangle.prototype.draw;

    Rectangle.prototype.draw = function () {
      var opts = this._chart && this._chart.config && this._chart.config.options;
      if (!opts || !opts.roundedBars) return originalDraw.apply(this, arguments);

      var ctx = this._chart.ctx;
      var vm = this._view;
      var left = vm.x - vm.width / 2;
      var right = vm.x + vm.width / 2;
      var base = vm.base;
      var top = Math.min(vm.y, base);
      var bottom = Math.max(vm.y, base);
      var positive = vm.y <= base;
      var radius = Math.min(opts.roundedBarRadius || 6, (right - left) / 2, bottom - top);
      var r = Math.max(0, radius);

      ctx.beginPath();
      ctx.fillStyle = vm.backgroundColor;

      if (positive) {
        ctx.moveTo(left, bottom);
        ctx.lineTo(left, top + r);
        ctx.quadraticCurveTo(left, top, left + r, top);
        ctx.lineTo(right - r, top);
        ctx.quadraticCurveTo(right, top, right, top + r);
        ctx.lineTo(right, bottom);
      } else {
        ctx.moveTo(left, top);
        ctx.lineTo(left, bottom - r);
        ctx.quadraticCurveTo(left, bottom, left + r, bottom);
        ctx.lineTo(right - r, bottom);
        ctx.quadraticCurveTo(right, bottom, right, bottom - r);
        ctx.lineTo(right, top);
      }

      ctx.closePath();
      ctx.fill();

      if (vm.borderWidth) {
        ctx.lineWidth = vm.borderWidth;
        ctx.strokeStyle = vm.borderColor;
        ctx.stroke();
      }
    };
  }

  // ---------- Appointments filter + search ----------
  var filterGroup = document.getElementById('apptFilters');
  var searchInput = document.getElementById('apptSearch');
  var table = document.getElementById('apptTable');

  if (filterGroup && table) {
    var activeFilter = 'all';
    var footerInfo = document.getElementById('apptFooterInfo');

    function matchesFilter(status) {
      if (activeFilter === 'all') return true;
      // "Upcoming" groups confirmed (not yet completed/cancelled) appointments
      if (activeFilter === 'upcoming') return status === 'confirmed';
      return status === activeFilter;
    }

    function applyFilters() {
      var rows = Array.prototype.slice.call(table.querySelectorAll('tbody tr'));
      var query = (searchInput && searchInput.value ? searchInput.value : '').toLowerCase().trim();
      var visible = 0;

      rows.forEach(function (row) {
        var status = (row.getAttribute('data-status') || '').toLowerCase();
        var text = row.textContent.toLowerCase();
        var show = matchesFilter(status) && (!query || text.indexOf(query) !== -1);
        row.style.display = show ? '' : 'none';
        if (show) visible++;
      });

      if (footerInfo) {
        footerInfo.textContent = 'Showing ' + visible + ' of ' + rows.length + ' appointments today';
      }
    }

    window.__applyDashboardAppointmentFilters = applyFilters;

    filterGroup.addEventListener('click', function (event) {
      var btn = event.target.closest('button[data-filter]');
      if (!btn) return;

      activeFilter = btn.getAttribute('data-filter');
      filterGroup.querySelectorAll('button').forEach(function (item) {
        item.classList.remove('active');
      });
      btn.classList.add('active');
      applyFilters();
    });

    if (searchInput) {
      searchInput.addEventListener('input', applyFilters);
    }

    applyFilters();
  }

  // ---------- Weekly Bookings & Revenue (combo chart) ----------
  var weeklyCanvas = document.getElementById('weeklyBookingsChart');
  var weeklyChart = null;

  if (weeklyCanvas && typeof Chart !== 'undefined') {
    weeklyChart = new Chart(weeklyCanvas, {
      type: 'bar',
      data: {
        labels: ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'],
        datasets: [
          {
            type: 'bar',
            label: 'Bookings',
            data: [0, 0, 0, 0, 0, 0, 0],
            backgroundColor: 'rgba(78, 115, 223, 0.65)',
            hoverBackgroundColor: '#4e73df',
            borderWidth: 0,
            barPercentage: 0.45,
            categoryPercentage: 0.6,
            maxBarThickness: 28,
            yAxisID: 'y-bookings'
          },
          {
            type: 'line',
            label: 'Revenue ($)',
            data: [0, 0, 0, 0, 0, 0, 0],
            borderColor: '#1cc88a',
            backgroundColor: 'rgba(28, 200, 138, 0.08)',
            pointBackgroundColor: '#1cc88a',
            pointBorderColor: '#ffffff',
            pointRadius: 3,
            pointHoverRadius: 5,
            fill: false,
            tension: 0.35,
            yAxisID: 'y-revenue'
          }
        ]
      },
      options: {
        maintainAspectRatio: false,
        legend: {
          display: true,
          position: 'top',
          labels: { boxWidth: 12, fontColor: '#858796' }
        },
        tooltips: {
          mode: 'index',
          intersect: false,
          backgroundColor: 'rgb(255,255,255)',
          bodyFontColor: '#858796',
          titleFontColor: '#6e707e',
          borderColor: '#dddfeb',
          borderWidth: 1,
          xPadding: 12,
          yPadding: 12,
          displayColors: true,
          caretPadding: 8
        },
        scales: {
          xAxes: [{
            gridLines: { display: false },
            ticks: { fontColor: '#858796' }
          }],
          yAxes: [
            {
              id: 'y-bookings',
              position: 'left',
              ticks: { beginAtZero: true, precision: 0, fontColor: '#858796' },
              gridLines: { color: 'rgba(0, 0, 0, 0.05)' },
              scaleLabel: { display: true, labelString: 'Bookings', fontColor: '#858796' }
            },
            {
              id: 'y-revenue',
              position: 'right',
              ticks: {
                beginAtZero: true,
                fontColor: '#858796',
                callback: function (value) { return '$' + value; }
              },
              gridLines: { display: false },
              scaleLabel: { display: true, labelString: 'Revenue', fontColor: '#858796' }
            }
          ]
        }
      }
    });
  }

  // ---------- Today's Booking Capacity (slots per hour) ----------
  var capacityCanvas = document.getElementById('bookingCapacityChart');
  var bookingCapacityChart = null;

  function buildCapacityColors(values, maxSlots) {
    return values.map(function (value) {
      return value >= maxSlots ? '#e74a3b' : '#4e73df';
    });
  }
  function buildCapacityHoverColors(values, maxSlots) {
    return values.map(function (value) {
      return value >= maxSlots ? '#be2617' : '#2e59d9';
    });
  }

  if (capacityCanvas && typeof Chart !== 'undefined') {
    var defaultLabels = ['08:00', '09:00', '10:00', '11:00', '12:00', '13:00', '14:00', '15:00', '16:00', '17:00'];
    var defaultValues = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0];
    var defaultMax = 4;

    bookingCapacityChart = new Chart(capacityCanvas, {
      type: 'bar',
      data: {
        labels: defaultLabels,
        datasets: [{
          label: 'Slots booked',
          data: defaultValues,
          backgroundColor: buildCapacityColors(defaultValues, defaultMax),
          hoverBackgroundColor: buildCapacityHoverColors(defaultValues, defaultMax),
          maxBarThickness: 18
        }]
      },
      options: {
        roundedBars: true,
        roundedBarRadius: 4,
        maintainAspectRatio: false,
        legend: { display: false },
        tooltips: {
          backgroundColor: 'rgb(255,255,255)',
          bodyFontColor: '#858796',
          borderColor: '#dddfeb',
          borderWidth: 1,
          xPadding: 10,
          yPadding: 10,
          displayColors: false,
          caretPadding: 6,
          callbacks: {
            label: function (tooltipItem) {
              var max = (bookingCapacityChart && bookingCapacityChart.__maxSlotsPerHour) || 4;
              return tooltipItem.yLabel + ' / ' + max + ' slots';
            }
          }
        },
        scales: {
          xAxes: [{
            gridLines: { display: false },
            ticks: { fontColor: '#858796', fontSize: 12 }
          }],
          yAxes: [{
            ticks: {
              beginAtZero: true,
              max: 4,
              stepSize: 1,
              fontColor: '#858796',
              fontSize: 12
            },
            gridLines: { color: 'rgba(0, 0, 0, 0.05)' }
          }]
        }
      }
    });
    bookingCapacityChart.__maxSlotsPerHour = defaultMax;
  }

  var pendingExtraChartPayload = null;

  function applyDashboardExtraCharts(payload) {
    var todayHourlyBookings = payload.todayHourlyBookings;
    var weeklyStats = payload.weeklyStats;
    var maxSlotsPerHour = payload.maxSlotsPerHour;
    var maxSlots = Number(maxSlotsPerHour) || 4;
    if (maxSlots < 1) maxSlots = 4;

    // Today's booking chart
    if (bookingCapacityChart) {
      var hasHourly = Array.isArray(todayHourlyBookings);
      // Empty array means "closed day" => show empty axis (no fallback to hardcoded hours)
      var labels = hasHourly ? todayHourlyBookings.map(function (h) { return h.hour || h.label || ''; }) : ['08:00','09:00','10:00','11:00','12:00','13:00','14:00','15:00','16:00','17:00'];
      var values = hasHourly ? todayHourlyBookings.map(function (h) { return Number(h.bookings || h.count || 0) || 0; }) : [0,0,0,0,0,0,0,0,0,0];
      bookingCapacityChart.data.labels = labels;
      bookingCapacityChart.data.datasets[0].data = values;
      bookingCapacityChart.data.datasets[0].backgroundColor = buildCapacityColors(values, maxSlots);
      bookingCapacityChart.data.datasets[0].hoverBackgroundColor = buildCapacityHoverColors(values, maxSlots);
      bookingCapacityChart.options.scales.yAxes[0].ticks.max = Math.max(maxSlots, 1);
      bookingCapacityChart.options.scales.yAxes[0].ticks.stepSize = maxSlots <= 6 ? 1 : Math.ceil(maxSlots / 6);
      bookingCapacityChart.__maxSlotsPerHour = maxSlots;
      bookingCapacityChart.update();
    }

    // Weekly bookings & revenue chart
    if (weeklyChart) {
      var hasWeekly = Array.isArray(weeklyStats);
      var weekLabels = hasWeekly && weeklyStats.length ? weeklyStats.map(function (d) { return d.dayLabel || d.label || ''; }) : ['Mon','Tue','Wed','Thu','Fri','Sat','Sun'];
      var bookingValues = hasWeekly && weeklyStats.length ? weeklyStats.map(function (d) { return Number(d.bookingsCount || d.bookings_count || 0) || 0; }) : [0,0,0,0,0,0,0];
      var revenueValues = hasWeekly && weeklyStats.length ? weeklyStats.map(function (d) { return Number(d.revenue || 0) || 0; }) : [0,0,0,0,0,0,0];
      weeklyChart.data.labels = weekLabels;
      weeklyChart.data.datasets[0].data = bookingValues;
      weeklyChart.data.datasets[1].data = revenueValues;
      weeklyChart.update();
    }
  }

  window.updateDashboardExtraCharts = function (todayHourlyBookings, weeklyStats, maxSlotsPerHour) {
    pendingExtraChartPayload = {
      todayHourlyBookings: todayHourlyBookings,
      weeklyStats: weeklyStats,
      maxSlotsPerHour: maxSlotsPerHour
    };

    // Charts may not be initialized yet (script order / Chart.js timing). Buffer and retry.
    if (!bookingCapacityChart || !weeklyChart) return;
    applyDashboardExtraCharts(pendingExtraChartPayload);
  };

  // If data arrived before charts were ready, paint it now.
  if (pendingExtraChartPayload && bookingCapacityChart && weeklyChart) {
    applyDashboardExtraCharts(pendingExtraChartPayload);
  }
})();
