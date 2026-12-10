const path = require('path');
const bcrypt = require('bcryptjs');
const pool = require('../config/db');
const AppError = require('../utils/AppErorr');
const {
  flattenFiles,
  cleanupFiles,
  removeClinicAvatar,
} = require('../middlewares/clinicAdminUpload');

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const HEALTH_TYPES = ['CHECKUP', 'VACCINATION', 'TREATMENT', 'EMERGENCY'];

const isUuid = (value) => UUID_RE.test(String(value || ''));

const requireUuid = (value, code, message) => {
  if (!isUuid(value)) throw new AppError(400, message, code);
  return String(value);
};

const requireDate = (value, code = 'INVALID_DATE') => {
  if (!DATE_RE.test(String(value || ''))) {
    throw new AppError(400, 'Date must be in YYYY-MM-DD format', code);
  }
  return String(value);
};

const pick = (body, names) => {
  if (!body) return undefined;
  for (const name of names) {
    const value = body[name];
    if (value !== undefined && value !== null && String(value).trim() !== '') return value;
  }
  return undefined;
};

const hasField = (body, names) =>
  !!body && names.some((name) => Object.prototype.hasOwnProperty.call(body, name));

/**
 * Geocode a clinic address to lat/lng using OpenStreetMap Nominatim.
 * - Skips empty / placeholder addresses.
 * - Tries the full address first, then falls back to the last 3, then last 2
 *   comma-separated segments (useful when the full street address is too specific).
 * - Returns { latitude, longitude } or null when no result / on error.
 */
async function geocodeAddress(address) {
  const raw = String(address || '').trim();
  if (!raw || raw.toLowerCase() === 'updating') return null;

  const parts = raw
    .split(',')
    .map((part) => part.trim())
    .filter(Boolean);

  const candidates = [raw];
  if (parts.length > 3) candidates.push(parts.slice(-3).join(', '));
  if (parts.length > 2) candidates.push(parts.slice(-2).join(', '));

  // De-duplicate while preserving order.
  const seen = new Set();
  const queries = candidates.filter((q) => {
    const key = q.toLowerCase();
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });

  for (const query of queries) {
    try {
      const url = `https://nominatim.openstreetmap.org/search?format=json&limit=1&q=${encodeURIComponent(query)}`;
      const response = await fetch(url, {
        headers: { 'User-Agent': 'PettieClinicApp/1.0' },
      });
      if (!response.ok) continue;
      const data = await response.json();
      if (Array.isArray(data) && data[0] && data[0].lat && data[0].lon) {
        const latitude = parseFloat(data[0].lat);
        const longitude = parseFloat(data[0].lon);
        if (Number.isFinite(latitude) && Number.isFinite(longitude)) {
          return { latitude, longitude };
        }
      }
    } catch (err) {
      console.warn('[CLINIC] Geocode lookup failed:', err.message || err);
    }
  }

  return null;
}

const parseList = (value) => {
  if (value === undefined || value === null || value === '') return [];
  if (Array.isArray(value)) return value;
  if (typeof value === 'object') return [value];
  try {
    const parsed = JSON.parse(value);
    if (Array.isArray(parsed)) return parsed;
    if (parsed && typeof parsed === 'object') return [parsed];
  } catch {
    // not JSON, ignore
  }
  return [];
};

const toInt = (value, fallback) => {
  const n = Number.parseInt(value, 10);
  return Number.isFinite(n) ? n : fallback;
};

const toIntOrNull = (value) => {
  if (value === undefined || value === null || value === '') return null;
  const n = Number.parseInt(value, 10);
  return Number.isFinite(n) ? n : null;
};

const toNumber = (value, fallback) => {
  const n = Number(value);
  return Number.isFinite(n) ? n : fallback;
};

const formatDateOnly = (value) => {
  if (!value) return null;
  if (value instanceof Date) {
    const year = value.getFullYear();
    const month = String(value.getMonth() + 1).padStart(2, '0');
    const day = String(value.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  }
  return String(value).slice(0, 10);
};

const formatTime = (value) => (value ? String(value).slice(0, 5) : null);

const formatTimestamp = (value) => {
  if (!value) return null;
  return value instanceof Date ? value.toISOString() : value;
};

const clampLimit = (value, fallback = 100, max = 200) => {
  const n = toInt(value, fallback);
  return Math.min(Math.max(n, 1), max);
};

const normalizeServiceStatus = (value, fallback = 'Active') => {
  if (value === undefined || value === null || String(value).trim() === '') return fallback;
  const normalized = String(value).trim().toLowerCase();
  if (normalized === 'active') return 'Active';
  if (normalized === 'inactive') return 'Inactive';
  throw new AppError(400, 'Service status must be Active or Inactive', 'INVALID_SERVICE_STATUS');
};

const normalizeRecordType = (value) => {
  if (value === undefined || value === null || String(value).trim() === '') return 'CHECKUP';
  const type = String(value).trim().toUpperCase();
  if (!HEALTH_TYPES.includes(type)) {
    throw new AppError(400, 'Record type must be CHECKUP, VACCINATION, TREATMENT or EMERGENCY', 'INVALID_RECORD_TYPE');
  }
  return type;
};

const formatAttachment = (row) => ({
  attachment_id: row.id,
  attachmentId: row.id,
  owner_type: row.owner_type,
  ownerType: row.owner_type,
  owner_id: row.owner_id,
  ownerId: row.owner_id,
  file_name: row.file_name,
  fileName: row.file_name,
  file_url: row.file_url,
  fileUrl: row.file_url,
  file_type: row.file_type,
  fileType: row.file_type,
  mime_type: row.mime_type,
  mimeType: row.mime_type,
  uploaded_at: formatTimestamp(row.uploaded_at),
  uploadedAt: formatTimestamp(row.uploaded_at),
});

const groupAttachments = (rows) => {
  const grouped = new Map();
  for (const row of rows) {
    const key = `${row.owner_type}:${row.owner_id}`;
    if (!grouped.has(key)) grouped.set(key, []);
    grouped.get(key).push(formatAttachment(row));
  }
  return grouped;
};

const formatAppointment = (row) => {
  const date = formatDateOnly(row.appointment_date);
  const time = formatTime(row.appointment_time);
  const totalPrice = Number(row.total_price) || 0;

  return {
    id: row.id,
    booking_code: row.booking_code,
    bookingCode: row.booking_code,

    owner_name: row.owner_name || row.customer_name || '',
    ownerName: row.owner_name || row.customer_name || '',
    owner_email: row.owner_email || row.customer_email || '',
    ownerEmail: row.owner_email || row.customer_email || '',
    owner_phone: row.owner_phone || row.customer_phone || '',
    ownerPhone: row.owner_phone || row.customer_phone || '',

    pet_id: row.pet_id,
    petId: row.pet_id,
    pet_name: row.pet_name,
    petName: row.pet_name,
    pet_avatar_url: row.pet_avatar_url,
    petAvatarUrl: row.pet_avatar_url,
    pet_breed: row.pet_breed,
    petBreed: row.pet_breed,
    species_name: row.species_name,
    speciesName: row.species_name,

    service_id: row.service_id,
    serviceId: row.service_id,
    service_name: row.service_name,
    serviceName: row.service_name,

    appointment_date: date,
    appointmentDate: date,
    appointment_time: time,
    appointmentTime: time,

    status: row.status,
    total_price: totalPrice,
    totalPrice,
    payment_method: row.payment_method,
    paymentMethod: row.payment_method,
    payment_status: row.payment_status,
    paymentStatus: row.payment_status,

    medical_record_id: row.medical_record_id || null,
    medicalRecordId: row.medical_record_id || null,

    created_at: formatTimestamp(row.created_at),
    createdAt: formatTimestamp(row.created_at),
    updated_at: formatTimestamp(row.updated_at),
    updatedAt: formatTimestamp(row.updated_at),
  };
};

const formatService = (row) => ({
  id: row.id,
  clinic_id: row.clinic_id,
  clinicId: row.clinic_id,
  category_id: row.category_id,
  categoryId: row.category_id,
  category_name: row.category_name,
  categoryName: row.category_name,
  name: row.name,
  description: row.description,
  price: Number(row.price) || 0,
  duration_minutes: row.duration_minutes,
  durationMinutes: row.duration_minutes,
  status: row.status,
  booking_count: row.booking_count === undefined ? undefined : Number(row.booking_count),
  bookingCount: row.booking_count === undefined ? undefined : Number(row.booking_count),
  created_at: formatTimestamp(row.created_at),
  createdAt: formatTimestamp(row.created_at),
  updated_at: formatTimestamp(row.updated_at),
  updatedAt: formatTimestamp(row.updated_at),
});

const appointmentSelect = `
  SELECT
    a.id,
    a.booking_code,
    a.user_id,
    u.full_name AS owner_name,
    u.email AS owner_email,
    u.phone_number AS owner_phone,
    a.pet_id,
    p.name AS pet_name,
    p.avatar_url AS pet_avatar_url,
    p.breed AS pet_breed,
    s.name AS species_name,
    a.service_id,
    cs.name AS service_name,
    a.appointment_date,
    a.appointment_time,
    a.status,
    a.total_price::float AS total_price,
    a.payment_method,
    a.payment_status,
    mr.id AS medical_record_id,
    a.created_at,
    a.updated_at
  FROM appointments a
  JOIN users u ON u.id = a.user_id
  JOIN pets p ON p.id = a.pet_id
  LEFT JOIN pet_species s ON s.id = p.species_id
  JOIN clinic_services cs ON cs.id = a.service_id
  LEFT JOIN medical_records mr ON mr.appointment_id = a.id
`;

async function fetchAppointment(appointmentId, clinicId) {
  const { rows } = await pool.query(
    `${appointmentSelect} WHERE a.id = $1 AND a.clinic_id = $2`,
    [appointmentId, clinicId]
  );
  return rows[0] || null;
}

/* ------------------------------------------------------------------ */
/* Dashboard                                                          */
/* ------------------------------------------------------------------ */

exports.getDashboard = async (req, res) => {
  const date = req.query.date
    ? requireDate(req.query.date)
    : formatDateOnly(new Date());

  const statsResult = await pool.query(
    `SELECT
       COUNT(*) FILTER (WHERE status <> 'PENDING')::int AS total,
       COUNT(*) FILTER (WHERE status = 'PENDING')::int AS pending,
       COUNT(*) FILTER (WHERE status = 'CONFIRMED')::int AS confirmed,
       COUNT(*) FILTER (WHERE status = 'COMPLETED')::int AS completed,
       COUNT(*) FILTER (WHERE status = 'CANCELLED')::int AS cancelled,
       COALESCE(SUM(total_price) FILTER (WHERE status = 'COMPLETED'), 0)::float AS estimated_revenue
     FROM appointments
     WHERE clinic_id = $1 AND appointment_date = $2::date`,
    [req.clinicId, date]
  );

  const servicesResult = await pool.query(
    `SELECT COUNT(*)::int AS total,
            COUNT(*) FILTER (WHERE status = 'Active')::int AS active
     FROM clinic_services
     WHERE clinic_id = $1`,
    [req.clinicId]
  );

  const topServicesResult = await pool.query(
    `SELECT
       cs.id AS service_id,
       cs.name AS service_name,
       COUNT(a.id)::int AS booking_count,
       COALESCE(SUM(a.total_price) FILTER (WHERE a.status = 'COMPLETED'), 0)::float AS revenue
     FROM appointments a
     JOIN clinic_services cs ON cs.id = a.service_id
     WHERE a.clinic_id = $1 AND a.status NOT IN ('PENDING', 'CANCELLED')
     GROUP BY cs.id, cs.name
     ORDER BY booking_count DESC, cs.name ASC
     LIMIT 5`,
    [req.clinicId]
  );

  const todayAppointmentsResult = await pool.query(
    `${appointmentSelect}
     WHERE a.clinic_id = $1 AND a.appointment_date = $2::date
       AND a.status <> 'PENDING'
     ORDER BY a.appointment_time ASC, a.created_at ASC`,
    [req.clinicId, date]
  );

  const recentRecordsResult = await pool.query(
    `SELECT
       mr.id,
       mr.appointment_id,
       mr.pet_id,
       mr.record_type,
       mr.visit_date,
       mr.diagnosis,
       mr.condition_status,
       mr.treatment,
       mr.attending_vet,
       p.name AS pet_name,
       s.name AS species_name,
       u.full_name AS owner_name,
       a.booking_code
     FROM medical_records mr
     JOIN pets p ON p.id = mr.pet_id
     LEFT JOIN pet_species s ON s.id = p.species_id
     JOIN users u ON u.id = p.user_id
     LEFT JOIN appointments a ON a.id = mr.appointment_id
     WHERE mr.clinic_id = $1
     ORDER BY mr.visit_date DESC, mr.created_at DESC
     LIMIT 5`,
    [req.clinicId]
  );

  const clinicResult = await pool.query(
    'SELECT id, name, avatar_url, max_slots_per_hour FROM clinics WHERE id = $1',
    [req.clinicId]
  );

  const maxSlotsPerHour = Number(clinicResult.rows[0] && clinicResult.rows[0].max_slots_per_hour) || 4;

  // Today's bookings grouped by hour (exclude CANCELLED)
  // appointment_time is stored as VARCHAR ("HH:mm"), so extract hour via split/cast.
  const hourlyResult = await pool.query(
    `SELECT (LPAD(SPLIT_PART(appointment_time, ':', 1), 2, '0') || ':00') AS hour_label,
            COUNT(*)::int AS booking_count
     FROM appointments
     WHERE clinic_id = $1
       AND appointment_date = $2::date
       AND status NOT IN ('PENDING', 'CANCELLED')
       AND appointment_time IS NOT NULL
       AND appointment_time <> ''
     GROUP BY 1
     ORDER BY 1 ASC`,
    [req.clinicId, date]
  );
  const hourlyMap = new Map(hourlyResult.rows.map((r) => [r.hour_label, Number(r.booking_count) || 0]));

  // Dynamic hour slots from clinic_opening_hours for the selected date (0=Sun..6=Sat)
  const targetDateObj = new Date(date + 'T00:00:00Z');
  const targetDayOfWeek = targetDateObj.getUTCDay();
  const openingHourResult = await pool.query(
    `SELECT open_time, close_time, break_start, break_end, is_closed
     FROM clinic_opening_hours
     WHERE clinic_id = $1 AND day_of_week = $2
     LIMIT 1`,
    [req.clinicId, targetDayOfWeek]
  );
  const openingHour = openingHourResult.rows[0] || null;

  let todayHourlyBookings = [];
  if (openingHour && openingHour.is_closed) {
    todayHourlyBookings = [];
  } else {
    const openTimeStr = openingHour && openingHour.open_time ? String(openingHour.open_time).slice(0, 5) : '08:00';
    const closeTimeStr = openingHour && openingHour.close_time ? String(openingHour.close_time).slice(0, 5) : '20:00';
    const breakStartStr = openingHour && openingHour.break_start ? String(openingHour.break_start).slice(0, 5) : null;
    const breakEndStr = openingHour && openingHour.break_end ? String(openingHour.break_end).slice(0, 5) : null;

    const openHour = Math.max(0, Math.min(23, parseInt(openTimeStr.slice(0, 2), 10) || 0));
    const closeHourRaw = Math.max(0, Math.min(24, parseInt(closeTimeStr.slice(0, 2), 10) || 0));
    const closeHour = closeHourRaw > openHour ? closeHourRaw : 20; // fallback safety
    const breakStartHour = breakStartStr ? parseInt(breakStartStr.slice(0, 2), 10) : null;
    const breakEndHour = breakEndStr ? parseInt(breakEndStr.slice(0, 2), 10) : null;

    const hourSlots = [];
    for (let h = openHour; h < closeHour; h += 1) {
      const inBreak =
        breakStartHour !== null &&
        breakEndHour !== null &&
        h >= breakStartHour &&
        h < breakEndHour; // [break_start, break_end)
      if (inBreak) continue;
      const label = String(h).padStart(2, '0') + ':00';
      hourSlots.push(label);
    }

    todayHourlyBookings = hourSlots.map((hour) => ({
      hour,
      label: hour,
      bookings: hourlyMap.get(hour) || 0,
      count: hourlyMap.get(hour) || 0,
    }));
  }

  // Weekly stats (Mon-Sun of the week containing selected date, exclude CANCELLED)
  const baseDate = new Date(date + 'T00:00:00Z');
  const dayOfWeek = baseDate.getUTCDay(); // 0=Sun..6=Sat
  const diffToMonday = (dayOfWeek + 6) % 7; // Mon=0
  const monday = new Date(baseDate);
  monday.setUTCDate(baseDate.getUTCDate() - diffToMonday);
  const sunday = new Date(monday);
  sunday.setUTCDate(monday.getUTCDate() + 6);
  const weekStart = monday.toISOString().slice(0, 10);
  const weekEnd = sunday.toISOString().slice(0, 10);

  const weeklyResult = await pool.query(
    `SELECT appointment_date::date AS day_date,
            COUNT(*)::int AS bookings_count,
            COALESCE(SUM(CASE WHEN status = 'COMPLETED' THEN total_price ELSE 0 END), 0)::float AS revenue
     FROM appointments
     WHERE clinic_id = $1
       AND appointment_date BETWEEN $2::date AND $3::date
       AND status NOT IN ('PENDING', 'CANCELLED')
     GROUP BY appointment_date::date
     ORDER BY appointment_date::date ASC`,
    [req.clinicId, weekStart, weekEnd]
  );
  const weeklyMap = new Map(
    weeklyResult.rows.map((r) => [formatDateOnly(r.day_date), {
      bookingsCount: Number(r.bookings_count) || 0,
      revenue: Number(r.revenue) || 0,
    }])
  );
  const dayLabels = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
  const weeklyStats = dayLabels.map((label, idx) => {
    const d = new Date(monday);
    d.setUTCDate(monday.getUTCDate() + idx);
    const key = d.toISOString().slice(0, 10);
    const item = weeklyMap.get(key) || { bookingsCount: 0, revenue: 0 };
    return {
      date: key,
      dayLabel: label,
      label,
      bookingsCount: item.bookingsCount,
      bookings_count: item.bookingsCount,
      revenue: item.revenue,
    };
  });

  const stats = statsResult.rows[0];

  res.json({
    success: true,
    message: 'Retrieved clinic dashboard successfully',
    data: {
      date,
      clinic: clinicResult.rows[0] || null,
      max_slots_per_hour: maxSlotsPerHour,
      maxSlotsPerHour,
      today_hourly_bookings: todayHourlyBookings,
      todayHourlyBookings,
      weekly_stats: weeklyStats,
      weeklyStats,
      stats: {
        total_appointments: stats.total,
        totalAppointments: stats.total,
        pending: stats.pending,
        confirmed: stats.confirmed,
        completed: stats.completed,
        cancelled: stats.cancelled,
        estimated_revenue: stats.estimated_revenue,
        estimatedRevenue: stats.estimated_revenue,
        total_services: servicesResult.rows[0].total,
        totalServices: servicesResult.rows[0].total,
        active_services: servicesResult.rows[0].active,
        activeServices: servicesResult.rows[0].active,
      },
      top_services: topServicesResult.rows.map((row) => ({
        service_id: row.service_id,
        serviceId: row.service_id,
        service_name: row.service_name,
        serviceName: row.service_name,
        booking_count: Number(row.booking_count),
        bookingCount: Number(row.booking_count),
        revenue: Number(row.revenue),
      })),
      topServices: topServicesResult.rows.map((row) => ({
        service_id: row.service_id,
        serviceId: row.service_id,
        service_name: row.service_name,
        serviceName: row.service_name,
        booking_count: Number(row.booking_count),
        bookingCount: Number(row.booking_count),
        revenue: Number(row.revenue),
      })),
      today_appointments: todayAppointmentsResult.rows.map(formatAppointment),
      todayAppointments: todayAppointmentsResult.rows.map(formatAppointment),
      recent_medical_records: recentRecordsResult.rows.map((row) => ({
        id: row.id,
        appointment_id: row.appointment_id,
        appointmentId: row.appointment_id,
        pet_id: row.pet_id,
        petId: row.pet_id,
        pet_name: row.pet_name,
        petName: row.pet_name,
        species_name: row.species_name,
        speciesName: row.species_name,
        owner_name: row.owner_name,
        ownerName: row.owner_name,
        booking_code: row.booking_code,
        bookingCode: row.booking_code,
        record_type: row.record_type,
        recordType: row.record_type,
        visit_date: formatDateOnly(row.visit_date),
        visitDate: formatDateOnly(row.visit_date),
        diagnosis: row.diagnosis,
        condition_status: row.condition_status,
        conditionStatus: row.condition_status,
        treatment: row.treatment,
        attending_vet: row.attending_vet,
        attendingVet: row.attending_vet,
      })),
      recentMedicalRecords: recentRecordsResult.rows.map((row) => ({
        id: row.id,
        appointment_id: row.appointment_id,
        appointmentId: row.appointment_id,
        pet_id: row.pet_id,
        petId: row.pet_id,
        pet_name: row.pet_name,
        petName: row.pet_name,
        species_name: row.species_name,
        speciesName: row.species_name,
        owner_name: row.owner_name,
        ownerName: row.owner_name,
        booking_code: row.booking_code,
        bookingCode: row.booking_code,
        record_type: row.record_type,
        recordType: row.record_type,
        visit_date: formatDateOnly(row.visit_date),
        visitDate: formatDateOnly(row.visit_date),
        diagnosis: row.diagnosis,
        condition_status: row.condition_status,
        conditionStatus: row.condition_status,
        treatment: row.treatment,
        attending_vet: row.attending_vet,
        attendingVet: row.attending_vet,
      })),
    },
  });
};

/* ------------------------------------------------------------------ */
/* Appointments                                                       */
/* ------------------------------------------------------------------ */

exports.listAppointments = async (req, res) => {
  const values = [req.clinicId];
  const conditions = ['a.clinic_id = $1'];

  const rawStatus = String(req.query.status || 'ALL').trim().toUpperCase();

  // appointment_time is stored as VARCHAR ("HH:mm"); cast safely for ordering.
  const timeOrderExpr =
    "(CASE WHEN a.appointment_time ~ '^\\d{1,2}:\\d{2}' THEN a.appointment_time::time END)";
  const upcomingExpr = "(a.appointment_date >= CURRENT_DATE AND a.status <> 'CANCELLED')";

  let orderClause;

  if (rawStatus === 'UPCOMING') {
    // Upcoming tab: chỉ các lịch đã xác nhận (loại bỏ hoàn toàn PENDING).
    conditions.push("a.status = 'CONFIRMED'");
    // Nearest upcoming appointments first.
    orderClause = `ORDER BY a.appointment_date ASC, ${timeOrderExpr} ASC, a.created_at ASC`;
  } else if (rawStatus !== 'ALL' && rawStatus !== '') {
    if (!['CONFIRMED', 'COMPLETED', 'CANCELLED'].includes(rawStatus)) {
      throw new AppError(400, 'Status must be ALL, UPCOMING, COMPLETED or CANCELLED', 'INVALID_STATUS_FILTER');
    }
    values.push(rawStatus);
    conditions.push(`a.status = $${values.length}`);
    orderClause =
      rawStatus === 'CONFIRMED'
        ? `ORDER BY a.appointment_date ASC, ${timeOrderExpr} ASC, a.created_at ASC`
        : `ORDER BY a.appointment_date DESC, ${timeOrderExpr} DESC, a.created_at DESC`;
  } else {
    // ALL: ẩn các phiên thanh toán chưa hoàn tất (PENDING); upcoming (today onwards,
    // not cancelled) first ASC, then past appointments DESC.
    conditions.push("a.status <> 'PENDING'");
    orderClause = `ORDER BY
        (CASE WHEN ${upcomingExpr} THEN 0 ELSE 1 END) ASC,
        (CASE WHEN ${upcomingExpr} THEN a.appointment_date END) ASC,
        (CASE WHEN ${upcomingExpr} THEN ${timeOrderExpr} END) ASC,
        (CASE WHEN NOT ${upcomingExpr} THEN a.appointment_date END) DESC,
        (CASE WHEN NOT ${upcomingExpr} THEN ${timeOrderExpr} END) DESC,
        a.created_at DESC`;
  }

  if (req.query.date) {
    values.push(requireDate(req.query.date));
    conditions.push(`a.appointment_date = $${values.length}::date`);
  }

  const search = String(req.query.search || '').trim();
  if (search) {
    values.push(`%${search}%`);
    const idx = values.length;
    conditions.push(
      `(u.full_name ILIKE $${idx} OR u.email ILIKE $${idx} OR u.phone_number ILIKE $${idx}
        OR p.name ILIKE $${idx} OR a.booking_code ILIKE $${idx} OR cs.name ILIKE $${idx})`
    );
  }

  // Pagination: ?page=1&limit=15 (defaults page=1, limit=15).
  const limit = clampLimit(req.query.limit, 15, 200);
  let page = Math.max(toInt(req.query.page, 1), 1);
  let offset;
  if (req.query.page === undefined && req.query.offset !== undefined) {
    // Backwards compatibility for callers using ?offset=...
    offset = Math.max(toInt(req.query.offset, 0), 0);
    page = Math.floor(offset / limit) + 1;
  } else {
    offset = (page - 1) * limit;
  }

  const whereClause = conditions.join(' AND ');

  const countResult = await pool.query(
    `SELECT COUNT(*)::int AS total
     FROM appointments a
     JOIN users u ON u.id = a.user_id
     JOIN pets p ON p.id = a.pet_id
     LEFT JOIN clinic_services cs ON cs.id = a.service_id
     WHERE ${whereClause}`,
    values
  );
  const totalItems = Number(countResult.rows[0].total) || 0;
  const totalPages = Math.ceil(totalItems / limit);

  const pageValues = [...values, limit, offset];
  const { rows } = await pool.query(
    `${appointmentSelect}
     WHERE ${whereClause}
     ${orderClause}
     LIMIT $${pageValues.length - 1} OFFSET $${pageValues.length}`,
    pageValues
  );

  const appointments = rows.map(formatAppointment);
  const pagination = { page, limit, totalItems, totalPages };

  res.json({
    success: true,
    message: 'Retrieved appointments successfully',
    data: {
      appointments,
      pagination,
    },
    pagination,
  });
};

exports.updateAppointmentStatus = async (req, res) => {
  const appointmentId = requireUuid(
    req.params.appointmentId,
    'INVALID_APPOINTMENT_ID',
    'Invalid appointment ID'
  );

  const status = String(req.body.status || '').trim().toUpperCase();
  if (!['COMPLETED', 'CONFIRMED', 'CANCELLED'].includes(status)) {
    throw new AppError(400, 'Status must be COMPLETED, CONFIRMED or CANCELLED', 'INVALID_APPOINTMENT_STATUS');
  }

  const cancelReason = pick(req.body, ['cancelReason', 'cancel_reason']);
  const client = await pool.connect();
  let inTx = false;
  try {
    await client.query('BEGIN');
    inTx = true;

    const locked = await client.query(
      `SELECT id, status, payment_method, payment_status
       FROM appointments
       WHERE id = $1 AND clinic_id = $2
       FOR UPDATE`,
      [appointmentId, req.clinicId]
    );
    const current = locked.rows[0];
    if (!current) {
      throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
    }

    const currentStatus = String(current.status || '').toUpperCase();
    if (status === 'COMPLETED' && currentStatus === 'CANCELLED') {
      throw new AppError(409, 'Cannot complete a cancelled appointment', 'APPOINTMENT_CANCELLED');
    }

    const needsClinicPaymentSettlement = status === 'COMPLETED'
      && current.payment_method === 'Pay at Clinic'
      && String(current.payment_status || '').toUpperCase() === 'UNPAID';
    const alreadyInState = currentStatus === status
      && !needsClinicPaymentSettlement
      && !(status === 'CANCELLED' && cancelReason);

    if (!alreadyInState) {
      const sets = ['status = $1', 'updated_at = NOW()'];
      const values = [status];
      if (status === 'COMPLETED') {
        sets.push(`payment_status = CASE
          WHEN payment_method = 'Pay at Clinic' AND payment_status = 'UNPAID' THEN 'PAID'
          ELSE payment_status END`);
      }
      if (status === 'CANCELLED' && cancelReason) {
        values.push(String(cancelReason).slice(0, 1000));
        sets.push(`cancel_reason = $${values.length}`);
      }
      values.push(appointmentId, req.clinicId);
      await client.query(
        `UPDATE appointments SET ${sets.join(', ')}
         WHERE id = $${values.length - 1} AND clinic_id = $${values.length}`,
        values
      );
    }

    await client.query('COMMIT');
    inTx = false;
  } catch (error) {
    if (inTx) {
      try {
        await client.query('ROLLBACK');
      } catch (_) {
        // Ignore rollback error so original failure surfaces.
      }
    }
    throw error;
  } finally {
    client.release();
  }

  const updated = await fetchAppointment(appointmentId, req.clinicId);

  res.json({
    success: true,
    message: 'Appointment status updated successfully',
    data: formatAppointment(updated),
  });
};

/* ------------------------------------------------------------------ */
/* Services                                                           */
/* ------------------------------------------------------------------ */

exports.listServices = async (req, res) => {
  const values = [req.clinicId];
  const conditions = ['cs.clinic_id = $1'];

  const rawStatus = String(req.query.status || '').trim();
  if (rawStatus && rawStatus.toUpperCase() !== 'ALL') {
    values.push(normalizeServiceStatus(rawStatus));
    conditions.push(`cs.status = $${values.length}`);
  }

  const search = String(req.query.search || '').trim();
  if (search) {
    values.push(`%${search}%`);
    conditions.push(`cs.name ILIKE $${values.length}`);
  }

  // Pagination: ?page=1&limit=15 (defaults page=1, limit=15), same shape as appointments.
  const limit = clampLimit(req.query.limit, 15, 200);
  let page = Math.max(toInt(req.query.page, 1), 1);
  let offset;
  if (req.query.page === undefined && req.query.offset !== undefined) {
    offset = Math.max(toInt(req.query.offset, 0), 0);
    page = Math.floor(offset / limit) + 1;
  } else {
    offset = (page - 1) * limit;
  }

  const whereClause = conditions.join(' AND ');

  const countResult = await pool.query(
    `SELECT COUNT(*)::int AS total
     FROM clinic_services cs
     WHERE ${whereClause}`,
    values
  );
  const totalItems = Number(countResult.rows[0].total) || 0;
  const totalPages = Math.ceil(totalItems / limit);

  const pageValues = [...values, limit, offset];
  const { rows } = await pool.query(
    `SELECT
       cs.id,
       cs.clinic_id,
       cs.category_id,
       sc.name AS category_name,
       cs.name,
       cs.description,
       cs.price::float AS price,
       cs.duration_minutes,
       cs.status,
       cs.created_at,
       cs.updated_at,
       (SELECT COUNT(*) FROM appointments a WHERE a.service_id = cs.id)::int AS booking_count
     FROM clinic_services cs
     LEFT JOIN service_categories sc ON sc.id = cs.category_id
     WHERE ${whereClause}
     ORDER BY cs.name ASC
     LIMIT $${pageValues.length - 1} OFFSET $${pageValues.length}`,
    pageValues
  );

  const services = rows.map(formatService);
  const pagination = { page, limit, totalItems, totalPages };

  res.json({
    success: true,
    message: 'Retrieved services successfully',
    data: {
      services,
      pagination,
    },
    pagination,
  });
};

async function resolveCategoryId(categoryId) {
  if (categoryId !== undefined && categoryId !== null && String(categoryId).trim() !== '') {
    const id = toInt(categoryId, null);
    if (id === null) throw new AppError(400, 'Invalid category ID', 'INVALID_CATEGORY_ID');
    const { rows } = await pool.query('SELECT id FROM service_categories WHERE id = $1', [id]);
    if (!rows[0]) throw new AppError(400, 'Service category not found', 'CATEGORY_NOT_FOUND');
    return id;
  }

  const { rows } = await pool.query('SELECT id FROM service_categories ORDER BY id ASC LIMIT 1');
  if (!rows[0]) throw new AppError(400, 'No service category available', 'CATEGORY_REQUIRED');
  return rows[0].id;
}

exports.createService = async (req, res) => {
  const name = String(pick(req.body, ['name']) || '').trim();
  if (!name) throw new AppError(400, 'Service name is required', 'SERVICE_NAME_REQUIRED');
  if (name.length > 150) throw new AppError(400, 'Service name is too long', 'SERVICE_NAME_TOO_LONG');

  const price = toNumber(pick(req.body, ['price']), 0);
  if (price < 0) throw new AppError(400, 'Price must be zero or greater', 'INVALID_PRICE');

  const duration = toInt(pick(req.body, ['durationMinutes', 'duration_minutes']), 30);
  if (duration < 0) throw new AppError(400, 'Duration must be zero or greater', 'INVALID_DURATION');

  const status = normalizeServiceStatus(pick(req.body, ['status']));
  const description = pick(req.body, ['description']) || null;
  const categoryId = await resolveCategoryId(pick(req.body, ['categoryId', 'category_id']));

  const insert = await pool.query(
    `INSERT INTO clinic_services
       (clinic_id, category_id, name, description, price, duration_minutes, status)
     VALUES ($1, $2, $3, $4, $5, $6, $7)
     RETURNING id`,
    [req.clinicId, categoryId, name, description, price, duration, status]
  );

  const { rows } = await pool.query(
    `SELECT
       cs.id, cs.clinic_id, cs.category_id, sc.name AS category_name,
       cs.name, cs.description, cs.price::float AS price,
       cs.duration_minutes, cs.status, cs.created_at, cs.updated_at,
       0::int AS booking_count
     FROM clinic_services cs
     LEFT JOIN service_categories sc ON sc.id = cs.category_id
     WHERE cs.id = $1`,
    [insert.rows[0].id]
  );

  res.status(201).json({
    success: true,
    message: 'Service created successfully',
    data: formatService(rows[0]),
  });
};

exports.updateService = async (req, res) => {
  const serviceId = requireUuid(req.params.serviceId, 'INVALID_SERVICE_ID', 'Invalid service ID');

  const existing = await pool.query(
    'SELECT id FROM clinic_services WHERE id = $1 AND clinic_id = $2',
    [serviceId, req.clinicId]
  );
  if (!existing.rows[0]) throw new AppError(404, 'Service not found', 'SERVICE_NOT_FOUND');

  const sets = [];
  const values = [];

  if (hasField(req.body, ['name'])) {
    const name = String(req.body.name || '').trim();
    if (!name) throw new AppError(400, 'Service name is required', 'SERVICE_NAME_REQUIRED');
    if (name.length > 150) throw new AppError(400, 'Service name is too long', 'SERVICE_NAME_TOO_LONG');
    values.push(name);
    sets.push(`name = $${values.length}`);
  }

  if (hasField(req.body, ['price'])) {
    const price = toNumber(req.body.price, NaN);
    if (!Number.isFinite(price) || price < 0) {
      throw new AppError(400, 'Price must be zero or greater', 'INVALID_PRICE');
    }
    values.push(price);
    sets.push(`price = $${values.length}`);
  }

  if (hasField(req.body, ['durationMinutes', 'duration_minutes'])) {
    const duration = toInt(pick(req.body, ['durationMinutes', 'duration_minutes']), NaN);
    if (!Number.isFinite(duration) || duration < 0) {
      throw new AppError(400, 'Duration must be zero or greater', 'INVALID_DURATION');
    }
    values.push(duration);
    sets.push(`duration_minutes = $${values.length}`);
  }

  if (hasField(req.body, ['status'])) {
    values.push(normalizeServiceStatus(req.body.status));
    sets.push(`status = $${values.length}`);
  }

  if (hasField(req.body, ['description'])) {
    values.push(req.body.description ? String(req.body.description) : null);
    sets.push(`description = $${values.length}`);
  }

  if (hasField(req.body, ['categoryId', 'category_id'])) {
    const categoryId = await resolveCategoryId(pick(req.body, ['categoryId', 'category_id']));
    values.push(categoryId);
    sets.push(`category_id = $${values.length}`);
  }

  if (!sets.length) throw new AppError(400, 'No fields to update', 'NO_UPDATE_FIELDS');

  values.push(serviceId, req.clinicId);
  await pool.query(
    `UPDATE clinic_services
     SET ${sets.join(', ')}, updated_at = NOW()
     WHERE id = $${values.length - 1} AND clinic_id = $${values.length}`,
    values
  );

  const { rows } = await pool.query(
    `SELECT
       cs.id, cs.clinic_id, cs.category_id, sc.name AS category_name,
       cs.name, cs.description, cs.price::float AS price,
       cs.duration_minutes, cs.status, cs.created_at, cs.updated_at,
       (SELECT COUNT(*) FROM appointments a WHERE a.service_id = cs.id)::int AS booking_count
     FROM clinic_services cs
     LEFT JOIN service_categories sc ON sc.id = cs.category_id
     WHERE cs.id = $1`,
    [serviceId]
  );

  res.json({
    success: true,
    message: 'Service updated successfully',
    data: formatService(rows[0]),
  });
};

exports.deleteService = async (req, res) => {
  const serviceId = requireUuid(req.params.serviceId, 'INVALID_SERVICE_ID', 'Invalid service ID');

  const existing = await pool.query(
    'SELECT id, name FROM clinic_services WHERE id = $1 AND clinic_id = $2',
    [serviceId, req.clinicId]
  );
  if (!existing.rows[0]) throw new AppError(404, 'Service not found', 'SERVICE_NOT_FOUND');

  const usage = await pool.query(
    'SELECT COUNT(*)::int AS count FROM appointments WHERE service_id = $1',
    [serviceId]
  );
  const bookingCount = usage.rows[0].count;

  // Deleting would cascade-delete appointments through the FK. Keep data safe by
  // default; callers can explicitly pass ?force=true when they really want it.
  if (bookingCount > 0 && String(req.query.force || '').toLowerCase() !== 'true') {
    throw new AppError(
      409,
      `This service is used by ${bookingCount} appointment(s). Deactivate it instead, or pass force=true to delete.`,
      'SERVICE_IN_USE'
    );
  }

  await pool.query('DELETE FROM clinic_services WHERE id = $1 AND clinic_id = $2', [
    serviceId,
    req.clinicId,
  ]);

  res.json({
    success: true,
    message: 'Service deleted successfully',
    data: {
      id: serviceId,
      name: existing.rows[0].name,
      deleted_appointments: bookingCount,
      deletedAppointments: bookingCount,
    },
  });
};

/* ------------------------------------------------------------------ */
/* Medical records                                                    */
/* ------------------------------------------------------------------ */

const recordSelect = `
  SELECT
    mr.id,
    mr.pet_id,
    mr.appointment_id,
    mr.clinic_id,
    mr.record_type,
    mr.visit_date,
    mr.treatment,
    mr.notes,
    mr.attending_vet,
    mr.diagnosis,
    mr.condition_status,
    mr.test_notes,
    mr.created_at,
    mr.updated_at,
    p.name AS pet_name,
    p.avatar_url AS pet_avatar_url,
    p.breed AS pet_breed,
    s.name AS species_name,
    u.full_name AS owner_name,
    u.email AS owner_email,
    u.phone_number AS owner_phone,
    a.booking_code
  FROM medical_records mr
  JOIN pets p ON p.id = mr.pet_id
  LEFT JOIN pet_species s ON s.id = p.species_id
  JOIN users u ON u.id = p.user_id
  LEFT JOIN appointments a ON a.id = mr.appointment_id
`;

const formatRecordSummary = (row) => ({
  id: row.id,
  record_id: row.id,
  recordId: row.id,
  pet_id: row.pet_id,
  petId: row.pet_id,
  pet_name: row.pet_name,
  petName: row.pet_name,
  pet_avatar_url: row.pet_avatar_url,
  petAvatarUrl: row.pet_avatar_url,
  pet_breed: row.pet_breed,
  petBreed: row.pet_breed,
  species_name: row.species_name,
  speciesName: row.species_name,
  owner_name: row.owner_name,
  ownerName: row.owner_name,
  owner_email: row.owner_email,
  ownerEmail: row.owner_email,
  owner_phone: row.owner_phone,
  ownerPhone: row.owner_phone,
  appointment_id: row.appointment_id,
  appointmentId: row.appointment_id,
  booking_code: row.booking_code,
  bookingCode: row.booking_code,
  record_type: row.record_type,
  recordType: row.record_type,
  visit_date: formatDateOnly(row.visit_date),
  visitDate: formatDateOnly(row.visit_date),
  treatment: row.treatment,
  notes: row.notes,
  attending_vet: row.attending_vet,
  attendingVet: row.attending_vet,
  diagnosis: row.diagnosis,
  condition_status: row.condition_status,
  conditionStatus: row.condition_status,
  test_notes: row.test_notes || null,
  testNotes: row.test_notes || null,
  created_at: formatTimestamp(row.created_at),
  createdAt: formatTimestamp(row.created_at),
  updated_at: formatTimestamp(row.updated_at),
  updatedAt: formatTimestamp(row.updated_at),
});

exports.listMedicalRecords = async (req, res) => {
  const values = [req.clinicId];
  const conditions = ['mr.clinic_id = $1'];

  if (req.query.date) {
    values.push(requireDate(req.query.date));
    conditions.push(`mr.visit_date = $${values.length}::date`);
  }

  const search = String(req.query.search || '').trim();
  if (search) {
    values.push(`%${search}%`);
    const idx = values.length;
    conditions.push(
      `(p.name ILIKE $${idx} OR u.full_name ILIKE $${idx} OR u.email ILIKE $${idx}
        OR a.booking_code ILIKE $${idx} OR COALESCE(mr.diagnosis, '') ILIKE $${idx}
        OR COALESCE(mr.treatment, '') ILIKE $${idx})`
    );
  }

  // Pagination: ?page=1&limit=15 (defaults page=1, limit=15), same shape as appointments.
  const limit = clampLimit(req.query.limit, 15, 200);
  let page = Math.max(toInt(req.query.page, 1), 1);
  let offset;
  if (req.query.page === undefined && req.query.offset !== undefined) {
    offset = Math.max(toInt(req.query.offset, 0), 0);
    page = Math.floor(offset / limit) + 1;
  } else {
    offset = (page - 1) * limit;
  }

  const whereClause = conditions.join(' AND ');

  const countResult = await pool.query(
    `SELECT COUNT(*)::int AS total
     FROM medical_records mr
     JOIN pets p ON p.id = mr.pet_id
     JOIN users u ON u.id = p.user_id
     LEFT JOIN appointments a ON a.id = mr.appointment_id
     WHERE ${whereClause}`,
    values
  );
  const totalItems = Number(countResult.rows[0].total) || 0;
  const totalPages = Math.ceil(totalItems / limit);

  const pageValues = [...values, limit, offset];
  const { rows } = await pool.query(
    `${recordSelect}
     WHERE ${whereClause}
     ORDER BY mr.visit_date DESC, mr.created_at DESC
     LIMIT $${pageValues.length - 1} OFFSET $${pageValues.length}`,
    pageValues
  );

  const medicalRecords = rows.map(formatRecordSummary);
  const pagination = { page, limit, totalItems, totalPages };

  res.json({
    success: true,
    message: 'Retrieved medical records successfully',
    data: {
      medical_records: medicalRecords,
      pagination,
    },
    pagination,
  });
};

async function loadRecordDetail(recordId, clinicId) {
  const recordResult = await pool.query(`${recordSelect} WHERE mr.id = $1 AND mr.clinic_id = $2`, [
    recordId,
    clinicId,
  ]);
  const row = recordResult.rows[0];
  if (!row) throw new AppError(404, 'Medical record not found', 'MEDICAL_RECORD_NOT_FOUND');

  const attachmentsResult = await pool.query(
    `SELECT id, owner_type, owner_id, file_name, file_url, file_type, mime_type, uploaded_at
     FROM attachments
     WHERE record_id = $1
     ORDER BY owner_type, file_name`,
    [recordId]
  );
  const attachments = groupAttachments(attachmentsResult.rows);

  const examinationsResult = await pool.query(
    `SELECT id, test_name, test_type, test_date, result_summary
     FROM examinations
     WHERE record_id = $1
     ORDER BY test_date DESC, created_at DESC`,
    [recordId]
  );
  const examinations = examinationsResult.rows.map((exam) => {
    const files = attachments.get(`EXAMINATION:${exam.id}`) || [];
    return {
      examination_id: exam.id,
      examinationId: exam.id,
      test_name: exam.test_name,
      testName: exam.test_name,
      test_type: exam.test_type,
      testType: exam.test_type,
      test_date: formatDateOnly(exam.test_date),
      testDate: formatDateOnly(exam.test_date),
      result_summary: exam.result_summary,
      resultSummary: exam.result_summary,
      result_file_url: files.length ? files[0].file_url : null,
      resultFileUrl: files.length ? files[0].file_url : null,
      attachments: files,
    };
  });

  const diagnosisResult = await pool.query(
    `SELECT id, diagnosis, notes, doctor_name, diagnosis_date
     FROM final_diagnoses
     WHERE record_id = $1`,
    [recordId]
  );
  const diagnosisRow = diagnosisResult.rows[0];
  const diagnosisAttachments = diagnosisRow
    ? attachments.get(`DIAGNOSIS:${diagnosisRow.id}`) || []
    : [];
  const finalDiagnosis = diagnosisRow
    ? {
        diagnosis_id: diagnosisRow.id,
        diagnosisId: diagnosisRow.id,
        diagnosis: diagnosisRow.diagnosis,
        notes: diagnosisRow.notes,
        doctor_name: diagnosisRow.doctor_name,
        doctorName: diagnosisRow.doctor_name,
        diagnosis_date: formatDateOnly(diagnosisRow.diagnosis_date),
        diagnosisDate: formatDateOnly(diagnosisRow.diagnosis_date),
        attachments: diagnosisAttachments,
      }
    : null;

  const medicationsResult = await pool.query(
    `SELECT id, medication_name, dosage, frequency, duration_days, instructions
     FROM medications
     WHERE record_id = $1
     ORDER BY created_at, id`,
    [recordId]
  );
  const medications = medicationsResult.rows.map((med) => {
    const files = attachments.get(`MEDICATION:${med.id}`) || [];
    return {
      medication_id: med.id,
      medicationId: med.id,
      medication_name: med.medication_name,
      medicationName: med.medication_name,
      dosage: med.dosage,
      frequency: med.frequency,
      duration_days: med.duration_days,
      durationDays: med.duration_days,
      instructions: med.instructions,
      prescription_file_url: files.length ? files[0].file_url : null,
      prescriptionFileUrl: files.length ? files[0].file_url : null,
      attachments: files,
    };
  });

  const summary = formatRecordSummary(row);

  return {
    ...summary,
    examinations,
    final_diagnosis: finalDiagnosis,
    finalDiagnosis,
    medications,
  };
}

exports.getMedicalRecord = async (req, res) => {
  const recordId = requireUuid(
    req.params.recordId,
    'INVALID_MEDICAL_RECORD_ID',
    'Invalid medical record ID'
  );

  const data = await loadRecordDetail(recordId, req.clinicId);

  res.json({
    success: true,
    message: 'Retrieved medical record details successfully',
    data,
  });
};

async function findPet(petId) {
  const { rows } = await pool.query(
    `SELECT p.id, p.name, p.user_id
     FROM pets p
     WHERE p.id = $1 AND p.deleted_at IS NULL`,
    [petId]
  );
  return rows[0] || null;
}

async function resolvePetAndAppointment(body, clinicId) {
  const appointmentValue = pick(body, ['appointmentId', 'appointment_id']);
  let petId = pick(body, ['petId', 'pet_id']);
  let appointment = null;

  if (appointmentValue) {
    const appointmentId = requireUuid(
      appointmentValue,
      'INVALID_APPOINTMENT_ID',
      'Invalid appointment ID'
    );
    const { rows } = await pool.query(
      'SELECT id, pet_id, user_id, appointment_date FROM appointments WHERE id = $1 AND clinic_id = $2',
      [appointmentId, clinicId]
    );
    appointment = rows[0];
    if (!appointment) throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
    if (petId && String(petId) !== String(appointment.pet_id)) {
      throw new AppError(400, 'Pet does not match the selected appointment', 'PET_APPOINTMENT_MISMATCH');
    }
    petId = appointment.pet_id;
  }

  if (!petId) throw new AppError(400, 'Pet ID is required', 'PET_REQUIRED');
  const pet = await findPet(petId);
  if (!pet) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');

  return { petId, appointment };
}

async function insertExamination(client, recordId, item, fallbackDate) {
  const testName = String(
    pick(item, ['testName', 'test_name', 'name']) || 'Examination'
  ).slice(0, 150);
  const testType = pick(item, ['testType', 'test_type']) || null;
  const testDate = pick(item, ['testDate', 'test_date']) || fallbackDate || null;
  const summary = pick(item, ['resultSummary', 'result_summary', 'result']) || null;

  const { rows } = await client.query(
    `INSERT INTO examinations (record_id, test_name, test_type, test_date, result_summary)
     VALUES ($1, $2, $3, COALESCE($4::date, CURRENT_DATE), $5)
     RETURNING id`,
    [recordId, testName, testType, testDate, summary]
  );
  return rows[0].id;
}

async function updateExamination(client, recordId, item, fallbackDate) {
  const rawId = pick(item, ['id', 'examinationId', 'examination_id']);
  if (!isUuid(rawId)) {
    return insertExamination(client, recordId, item, fallbackDate);
  }

  const existing = await client.query(
    'SELECT * FROM examinations WHERE id = $1 AND record_id = $2',
    [rawId, recordId]
  );
  if (!existing.rows[0]) {
    throw new AppError(404, 'Examination not found', 'EXAMINATION_NOT_FOUND');
  }

  const current = existing.rows[0];
  const testName = pick(item, ['testName', 'test_name', 'name']);
  const testType = pick(item, ['testType', 'test_type']);
  const testDate = pick(item, ['testDate', 'test_date']);
  const summary = pick(item, ['resultSummary', 'result_summary', 'result']);

  await client.query(
    `UPDATE examinations
     SET test_name = $1,
         test_type = $2,
         test_date = $3,
         result_summary = $4
     WHERE id = $5 AND record_id = $6`,
    [
      testName !== undefined ? String(testName).slice(0, 150) : current.test_name,
      testType !== undefined ? testType : current.test_type,
      testDate !== undefined ? testDate : current.test_date,
      summary !== undefined ? summary : current.result_summary,
      rawId,
      recordId,
    ]
  );
  return rawId;
}

async function insertMedication(client, recordId, item) {
  const medicationName = String(
    pick(item, ['medicationName', 'medication_name', 'name']) || 'Prescription'
  ).slice(0, 150);
  const dosage = pick(item, ['dosage']) || null;
  const frequency = pick(item, ['frequency']) || null;
  const durationDays = toIntOrNull(pick(item, ['durationDays', 'duration_days']));
  const instructions = pick(item, ['instructions', 'notes']) || null;

  const { rows } = await client.query(
    `INSERT INTO medications
       (record_id, medication_name, dosage, frequency, duration_days, instructions)
     VALUES ($1, $2, $3, $4, $5, $6)
     RETURNING id`,
    [recordId, medicationName, dosage, frequency, durationDays, instructions]
  );
  return rows[0].id;
}

async function updateMedication(client, recordId, item) {
  const rawId = pick(item, ['id', 'medicationId', 'medication_id']);
  if (!isUuid(rawId)) {
    return insertMedication(client, recordId, item);
  }

  const existing = await client.query(
    'SELECT * FROM medications WHERE id = $1 AND record_id = $2',
    [rawId, recordId]
  );
  if (!existing.rows[0]) {
    throw new AppError(404, 'Medication not found', 'MEDICATION_NOT_FOUND');
  }

  const current = existing.rows[0];
  const medicationName = pick(item, ['medicationName', 'medication_name', 'name']);
  const dosage = pick(item, ['dosage']);
  const frequency = pick(item, ['frequency']);
  const durationDays = pick(item, ['durationDays', 'duration_days']);
  const instructions = pick(item, ['instructions', 'notes']);

  await client.query(
    `UPDATE medications
     SET medication_name = $1,
         dosage = $2,
         frequency = $3,
         duration_days = $4,
         instructions = $5
     WHERE id = $6 AND record_id = $7`,
    [
      medicationName !== undefined ? String(medicationName).slice(0, 150) : current.medication_name,
      dosage !== undefined ? dosage : current.dosage,
      frequency !== undefined ? frequency : current.frequency,
      durationDays !== undefined ? toIntOrNull(durationDays) : current.duration_days,
      instructions !== undefined ? instructions : current.instructions,
      rawId,
      recordId,
    ]
  );
  return rawId;
}

async function syncFinalDiagnosis(client, recordId, data) {
  const existing = await client.query('SELECT * FROM final_diagnoses WHERE record_id = $1', [
    recordId,
  ]);
  const current = existing.rows[0];

  if (current) {
    await client.query(
      `UPDATE final_diagnoses
       SET diagnosis = $1, notes = $2, doctor_name = $3, diagnosis_date = $4
       WHERE record_id = $5`,
      [
        data.diagnosis !== undefined ? data.diagnosis : current.diagnosis,
        data.notes !== undefined ? data.notes : current.notes,
        data.doctorName !== undefined ? data.doctorName : current.doctor_name,
        data.diagnosisDate !== undefined ? data.diagnosisDate : current.diagnosis_date,
        recordId,
      ]
    );
    return;
  }

  if (data.diagnosis === undefined && data.notes === undefined) return;

  await client.query(
    `INSERT INTO final_diagnoses (record_id, diagnosis, notes, doctor_name, diagnosis_date)
     VALUES ($1, $2, $3, $4, COALESCE($5::date, CURRENT_DATE))`,
    [
      recordId,
      data.diagnosis || 'Pending diagnosis',
      data.notes || null,
      data.doctorName || null,
      data.diagnosisDate || null,
    ]
  );
}

async function insertAttachment(client, recordId, ownerType, ownerId, file) {
  const extension = path.extname(file.filename).slice(1).toLowerCase();
  const fileType = extension === 'jpeg' ? 'jpeg' : extension;
  const fileName = String(file.originalname || file.filename).slice(0, 255);
  const fileUrl = `/uploads/health/${file.filename}`;

  await client.query(
    `INSERT INTO attachments
       (record_id, owner_type, owner_id, file_name, file_url, file_type, mime_type)
     VALUES ($1, $2, $3, $4, $5, $6, $7)`,
    [recordId, ownerType, ownerId, fileName, fileUrl, fileType, file.mimetype || null]
  );
}

const getUploadedFiles = (req) => {
  const files = req.files && !Array.isArray(req.files) ? req.files : {};
  const testFiles = files.test_results || [];
  const prescriptionFiles = files.prescription_file || [];
  return { testFiles, prescriptionFiles, allFiles: [...testFiles, ...prescriptionFiles] };
};

exports.createMedicalRecord = async (req, res) => {
  const { testFiles, prescriptionFiles, allFiles } = getUploadedFiles(req);
  const body = req.body || {};
  const client = await pool.connect();
  let committed = false;

  try {
    const { petId, appointment } = await resolvePetAndAppointment(body, req.clinicId);

    if (appointment) {
      const existing = await pool.query(
        'SELECT id FROM medical_records WHERE appointment_id = $1',
        [appointment.id]
      );
      if (existing.rows[0]) {
        throw new AppError(
          409,
          'A medical record already exists for this appointment',
          'MEDICAL_RECORD_EXISTS'
        );
      }
    }

    const recordType = normalizeRecordType(pick(body, ['recordType', 'record_type']));
    const visitDate = pick(body, ['visitDate', 'visit_date']);
    if (visitDate !== undefined) requireDate(visitDate);

    const diagnosisValue = pick(body, ['diagnosis']);
    const diagnosis = diagnosisValue ? String(diagnosisValue).slice(0, 255) : null;
    const conditionStatus = pick(body, ['conditionStatus', 'condition_status']);
    const clinicalConclusion = pick(body, [
      'clinicalConclusion',
      'clinical_conclusion',
      'conclusion',
      'finalDiagnosis',
    ]);
    const treatmentValue =
      pick(body, ['treatment', 'clinicalConclusion', 'clinical_conclusion', 'conclusion', 'diagnosis']) ||
      'Clinic visit';
    const notes = pick(body, ['notes', 'clinicalNotes']) || null;
    const attendingVet = pick(body, ['attendingVet', 'attending_vet', 'veterinarian']) || null;
    const testNotes = pick(body, ['test_notes', 'testNotes', 'testSummary', 'test_summary']);

    await client.query('BEGIN');

    const recordInsert = await client.query(
      `INSERT INTO medical_records
         (pet_id, appointment_id, clinic_id, record_type, visit_date, treatment, notes,
          attending_vet, diagnosis, condition_status, test_notes)
       VALUES ($1, $2, $3, $4, COALESCE($5::date, CURRENT_DATE), $6, $7, $8, $9, $10, $11)
       RETURNING id, visit_date`,
      [
        petId,
        appointment ? appointment.id : null,
        req.clinicId,
        recordType,
        visitDate || null,
        String(treatmentValue),
        notes,
        attendingVet,
        diagnosis,
        conditionStatus ? String(conditionStatus).slice(0, 50) : null,
        testNotes ? String(testNotes).slice(0, 5000) : null,
      ]
    );

    const recordId = recordInsert.rows[0].id;
    const effectiveVisitDate = formatDateOnly(recordInsert.rows[0].visit_date);

    // Examinations (test results)
    let examinations = parseList(pick(body, ['examinations']));
    const singleExam = {
      testName: pick(body, ['testName', 'test_name']),
      testType: pick(body, ['testType', 'test_type']),
      testDate: pick(body, ['testDate', 'test_date']),
      resultSummary: pick(body, ['resultSummary', 'result_summary']),
    };
    if (singleExam.testName || singleExam.testType || singleExam.resultSummary) {
      examinations.push(singleExam);
    }

    const examinationIds = [];
    for (const item of examinations) {
      examinationIds.push(await insertExamination(client, recordId, item, effectiveVisitDate));
    }
    if (testFiles.length && !examinationIds.length) {
      examinationIds.push(
        await insertExamination(
          client,
          recordId,
          { testName: pick(body, ['testName', 'test_name']) || 'Test results' },
          effectiveVisitDate
        )
      );
    }
    for (const file of testFiles) {
      await insertAttachment(client, recordId, 'EXAMINATION', examinationIds[0], file);
    }

    // Medications (prescription)
    let medications = parseList(pick(body, ['medications', 'prescriptions']));
    const medicationIds = [];
    for (const item of medications) {
      medicationIds.push(await insertMedication(client, recordId, item));
    }
    if (prescriptionFiles.length && !medicationIds.length) {
      medicationIds.push(await insertMedication(client, recordId, { medicationName: 'Prescription' }));
    }
    for (const file of prescriptionFiles) {
      await insertAttachment(client, recordId, 'MEDICATION', medicationIds[0], file);
    }

    // Final diagnosis
    const finalDiagnosisText = diagnosisValue
      ? String(diagnosisValue)
      : clinicalConclusion
        ? String(clinicalConclusion)
        : undefined;
    if (finalDiagnosisText) {
      await syncFinalDiagnosis(client, recordId, {
        diagnosis: finalDiagnosisText,
        notes: clinicalConclusion ? String(clinicalConclusion) : undefined,
        doctorName: attendingVet || undefined,
        diagnosisDate: effectiveVisitDate,
      });
    }

    await client.query('COMMIT');
    committed = true;

    const data = await loadRecordDetail(recordId, req.clinicId);

    res.status(201).json({
      success: true,
      message: 'Medical record created successfully',
      data,
    });
  } catch (err) {
    if (!committed) {
      await client.query('ROLLBACK').catch(() => {});
      await cleanupFiles(allFiles);
    }
    throw err;
  } finally {
    client.release();
  }
};

exports.updateMedicalRecord = async (req, res) => {
  const recordId = requireUuid(
    req.params.recordId,
    'INVALID_MEDICAL_RECORD_ID',
    'Invalid medical record ID'
  );

  const existingResult = await pool.query(
    'SELECT * FROM medical_records WHERE id = $1 AND clinic_id = $2',
    [recordId, req.clinicId]
  );
  const existing = existingResult.rows[0];
  if (!existing) throw new AppError(404, 'Medical record not found', 'MEDICAL_RECORD_NOT_FOUND');

  const { testFiles, prescriptionFiles, allFiles } = getUploadedFiles(req);
  const body = req.body || {};
  const client = await pool.connect();
  let committed = false;

  try {
    await client.query('BEGIN');

    const sets = [];
    const values = [];
    const addSet = (column, value) => {
      values.push(value);
      sets.push(`${column} = $${values.length}`);
    };

    if (hasField(body, ['recordType', 'record_type'])) {
      addSet('record_type', normalizeRecordType(pick(body, ['recordType', 'record_type'])));
    }
    if (hasField(body, ['visitDate', 'visit_date'])) {
      const visitDate = pick(body, ['visitDate', 'visit_date']);
      addSet('visit_date', visitDate ? requireDate(visitDate) : existing.visit_date);
    }
    if (hasField(body, ['treatment'])) {
      addSet('treatment', String(body.treatment || existing.treatment));
    }
    if (hasField(body, ['notes', 'clinicalNotes'])) {
      addSet('notes', pick(body, ['notes', 'clinicalNotes']) || null);
    }
    if (hasField(body, ['attendingVet', 'attending_vet', 'veterinarian'])) {
      addSet(
        'attending_vet',
        pick(body, ['attendingVet', 'attending_vet', 'veterinarian']) || null
      );
    }
    if (hasField(body, ['diagnosis'])) {
      addSet('diagnosis', body.diagnosis ? String(body.diagnosis).slice(0, 255) : null);
    }
    if (hasField(body, ['test_notes', 'testNotes', 'testSummary', 'test_summary'])) {
      const testNotes = pick(body, ['test_notes', 'testNotes', 'testSummary', 'test_summary']);
      addSet('test_notes', testNotes ? String(testNotes).slice(0, 5000) : null);
    }
    if (hasField(body, ['conditionStatus', 'condition_status'])) {
      const condition = pick(body, ['conditionStatus', 'condition_status']);
      addSet('condition_status', condition ? String(condition).slice(0, 50) : null);
    }
    if (hasField(body, ['appointmentId', 'appointment_id'])) {
      const appointmentValue = pick(body, ['appointmentId', 'appointment_id']);
      if (!appointmentValue) {
        addSet('appointment_id', null);
      } else {
        const appointmentId = requireUuid(
          appointmentValue,
          'INVALID_APPOINTMENT_ID',
          'Invalid appointment ID'
        );
        const appointment = await client.query(
          'SELECT id, pet_id FROM appointments WHERE id = $1 AND clinic_id = $2',
          [appointmentId, req.clinicId]
        );
        if (!appointment.rows[0]) {
          throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
        }
        if (String(appointment.rows[0].pet_id) !== String(existing.pet_id)) {
          throw new AppError(
            400,
            'Appointment belongs to a different pet',
            'PET_APPOINTMENT_MISMATCH'
          );
        }
        addSet('appointment_id', appointmentId);
      }
    }

    if (sets.length) {
      values.push(recordId, req.clinicId);
      await client.query(
        `UPDATE medical_records SET ${sets.join(', ')}, updated_at = NOW()
         WHERE id = $${values.length - 1} AND clinic_id = $${values.length}`,
        values
      );
    }

    const fallbackDate = existing.visit_date ? formatDateOnly(existing.visit_date) : null;

    // Examinations
    let examinationIds = [];
    const examinationsProvided = hasField(body, ['examinations']);
    if (examinationsProvided) {
      for (const item of parseList(pick(body, ['examinations']))) {
        examinationIds.push(await updateExamination(client, recordId, item, fallbackDate));
      }
    }

    if (testFiles.length) {
      if (!examinationIds.length) {
        const existingExam = await client.query(
          'SELECT id FROM examinations WHERE record_id = $1 ORDER BY created_at ASC LIMIT 1',
          [recordId]
        );
        if (existingExam.rows[0]) {
          examinationIds.push(existingExam.rows[0].id);
        } else {
          examinationIds.push(
            await insertExamination(
              client,
              recordId,
              { testName: pick(body, ['testName', 'test_name']) || 'Test results' },
              fallbackDate
            )
          );
        }
      }
      for (const file of testFiles) {
        await insertAttachment(client, recordId, 'EXAMINATION', examinationIds[0], file);
      }
    }

    // Medications
    let medicationIds = [];
    const medicationsProvided = hasField(body, ['medications', 'prescriptions']);
    if (medicationsProvided) {
      for (const item of parseList(pick(body, ['medications', 'prescriptions']))) {
        medicationIds.push(await updateMedication(client, recordId, item));
      }
    }

    if (prescriptionFiles.length) {
      if (!medicationIds.length) {
        const existingMedication = await client.query(
          'SELECT id FROM medications WHERE record_id = $1 ORDER BY created_at ASC LIMIT 1',
          [recordId]
        );
        if (existingMedication.rows[0]) {
          medicationIds.push(existingMedication.rows[0].id);
        } else {
          medicationIds.push(
            await insertMedication(client, recordId, { medicationName: 'Prescription' })
          );
        }
      }
      for (const file of prescriptionFiles) {
        await insertAttachment(client, recordId, 'MEDICATION', medicationIds[0], file);
      }
    }

    // Final diagnosis
    const diagnosisProvided = hasField(body, ['diagnosis']);
    const conclusionProvided = hasField(body, [
      'clinicalConclusion',
      'clinical_conclusion',
      'conclusion',
      'finalDiagnosis',
    ]);
    const vetProvided = hasField(body, ['attendingVet', 'attending_vet', 'veterinarian']);

    if (diagnosisProvided || conclusionProvided || vetProvided) {
      const conclusion = pick(body, [
        'clinicalConclusion',
        'clinical_conclusion',
        'conclusion',
        'finalDiagnosis',
      ]);
      const diagnosisValue = pick(body, ['diagnosis']);
      await syncFinalDiagnosis(client, recordId, {
        diagnosis: diagnosisProvided
          ? diagnosisValue
            ? String(diagnosisValue)
            : 'Pending diagnosis'
          : conclusion !== undefined
            ? String(conclusion)
            : undefined,
        notes: conclusionProvided
          ? conclusion
            ? String(conclusion)
            : null
          : undefined,
        doctorName: vetProvided
          ? pick(body, ['attendingVet', 'attending_vet', 'veterinarian']) || null
          : undefined,
      });
    }

    await client.query('COMMIT');
    committed = true;

    const data = await loadRecordDetail(recordId, req.clinicId);

    res.json({
      success: true,
      message: 'Medical record updated successfully',
      data,
    });
  } catch (err) {
    if (!committed) {
      await client.query('ROLLBACK').catch(() => {});
      await cleanupFiles(allFiles);
    }
    throw err;
  } finally {
    client.release();
  }
};

/* ------------------------------------------------------------------ */
/* Clinic profile                                                     */
/* ------------------------------------------------------------------ */

async function loadClinic(clinicId) {
  const clinicResult = await pool.query(
    `SELECT id, name, address, phone_number, email, avatar_url, description,
            rating::float AS rating, review_count, latitude::float AS latitude,
            longitude::float AS longitude, max_slots_per_hour, created_at, updated_at
     FROM clinics
     WHERE id = $1`,
    [clinicId]
  );
  const clinic = clinicResult.rows[0];
  if (!clinic) throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');

  const hoursResult = await pool.query(
    `SELECT id, day_of_week, open_time, close_time, break_start, break_end, is_closed
     FROM clinic_opening_hours
     WHERE clinic_id = $1
     ORDER BY day_of_week ASC`,
    [clinicId]
  );

  const openingHours = hoursResult.rows.map((row) => ({
    id: row.id,
    day_of_week: row.day_of_week,
    dayOfWeek: row.day_of_week,
    open_time: formatTime(row.open_time),
    openTime: formatTime(row.open_time),
    close_time: formatTime(row.close_time),
    closeTime: formatTime(row.close_time),
    break_start: formatTime(row.break_start),
    breakStart: formatTime(row.break_start),
    break_end: formatTime(row.break_end),
    breakEnd: formatTime(row.break_end),
    is_closed: row.is_closed,
    isClosed: row.is_closed,
  }));

  return {
    ...clinic,
    rating: Number(clinic.rating) || 0,
    latitude: clinic.latitude != null ? Number(clinic.latitude) : null,
    longitude: clinic.longitude != null ? Number(clinic.longitude) : null,
    max_slots_per_hour: clinic.max_slots_per_hour,
    maxSlotsPerHour: clinic.max_slots_per_hour,
    opening_hours: openingHours,
    openingHours,
  };
}

exports.getClinic = async (req, res) => {
  const data = await loadClinic(req.clinicId);

  res.json({
    success: true,
    message: 'Retrieved clinic profile successfully',
    data,
  });
};

exports.updateClinic = async (req, res) => {
  const body = req.body || {};
  const sets = [];
  const values = [];

  const addSet = (column, value) => {
    values.push(value);
    sets.push(`${column} = $${values.length}`);
  };

  let updatedAddress = null;
  const latitudeProvided = hasField(body, ['latitude']);
  const longitudeProvided = hasField(body, ['longitude']);

  if (hasField(body, ['name'])) {
    const name = String(body.name || '').trim();
    if (!name) throw new AppError(400, 'Clinic name is required', 'CLINIC_NAME_REQUIRED');
    addSet('name', name);
  }
  if (hasField(body, ['address'])) {
    const address = String(body.address || '').trim();
    if (!address) throw new AppError(400, 'Address is required', 'CLINIC_ADDRESS_REQUIRED');
    addSet('address', address);
    updatedAddress = address;
  }
  if (hasField(body, ['phoneNumber', 'phone_number'])) {
    addSet('phone_number', pick(body, ['phoneNumber', 'phone_number']) || null);
  }
  if (hasField(body, ['email'])) {
    addSet('email', pick(body, ['email']) || null);
  }
  if (hasField(body, ['description'])) {
    addSet('description', pick(body, ['description']) || null);
  }
  if (hasField(body, ['maxSlotsPerHour', 'max_slots_per_hour'])) {
    const slots = toInt(pick(body, ['maxSlotsPerHour', 'max_slots_per_hour']), NaN);
    if (!Number.isFinite(slots) || slots < 1) {
      throw new AppError(400, 'Max slots per hour must be at least 1', 'INVALID_MAX_SLOTS');
    }
    addSet('max_slots_per_hour', slots);
  }
  if (latitudeProvided) {
    const latitude = toNumber(body.latitude, NaN);
    if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90) {
      throw new AppError(400, 'Invalid latitude', 'INVALID_LATITUDE');
    }
    addSet('latitude', latitude);
  }
  if (longitudeProvided) {
    const longitude = toNumber(body.longitude, NaN);
    if (!Number.isFinite(longitude) || longitude < -180 || longitude > 180) {
      throw new AppError(400, 'Invalid longitude', 'INVALID_LONGITUDE');
    }
    addSet('longitude', longitude);
  }

  // Auto-geocode when the address is updated but coordinates were not explicitly
  // provided (web admin does not send lat/lng). Only applies to real addresses.
  if (updatedAddress && !latitudeProvided && !longitudeProvided && updatedAddress.toLowerCase() !== 'updating') {
    const coords = await geocodeAddress(updatedAddress);
    if (coords) {
      addSet('latitude', coords.latitude);
      addSet('longitude', coords.longitude);
    }
  }

  const openingHours = parseList(
    pick(body, ['openingHours', 'opening_hours', 'schedule'])
  );

  if (!sets.length && !openingHours.length) {
    throw new AppError(400, 'No fields to update', 'NO_UPDATE_FIELDS');
  }

  const client = await pool.connect();
  try {
    await client.query('BEGIN');

    if (sets.length) {
      values.push(req.clinicId);
      await client.query(
        `UPDATE clinics SET ${sets.join(', ')}, updated_at = NOW() WHERE id = $${values.length}`,
        values
      );
    }

    for (const item of openingHours) {
      const day = toInt(pick(item, ['dayOfWeek', 'day_of_week', 'day']), NaN);
      if (!Number.isFinite(day) || day < 0 || day > 6) {
        throw new AppError(400, 'Day of week must be between 0 and 6', 'INVALID_DAY_OF_WEEK');
      }

      const openTime = pick(item, ['openTime', 'open_time']) || null;
      const closeTime = pick(item, ['closeTime', 'close_time']) || null;
      const breakStartRaw = pick(item, ['breakStart', 'break_start']);
      const breakEndRaw = pick(item, ['breakEnd', 'break_end']);
      const breakStart = breakStartRaw === '' || breakStartRaw === undefined ? null : breakStartRaw;
      const breakEnd = breakEndRaw === '' || breakEndRaw === undefined ? null : breakEndRaw;

      if ((breakStart && !breakEnd) || (!breakStart && breakEnd)) {
        throw new AppError(400, 'Both break start and break end are required when setting a break time', 'INVALID_BREAK_TIME');
      }
      if (breakStart && breakEnd) {
        const bs = String(breakStart).slice(0, 5);
        const be = String(breakEnd).slice(0, 5);
        if (bs >= be) {
          throw new AppError(400, 'Break start must be earlier than break end', 'INVALID_BREAK_TIME');
        }
      }

      const rawClosed = pick(item, ['isClosed', 'is_closed']);
      const isClosed =
        rawClosed === undefined
          ? false
          : rawClosed === true || String(rawClosed).toLowerCase() === 'true';

      await client.query(
        `INSERT INTO clinic_opening_hours
           (clinic_id, day_of_week, open_time, close_time, break_start, break_end, is_closed)
         VALUES ($1, $2, COALESCE($3::time, '08:00'), COALESCE($4::time, '20:00'),
                 $5::time, $6::time, $7)
         ON CONFLICT (clinic_id, day_of_week) DO UPDATE SET
           open_time = COALESCE(EXCLUDED.open_time, clinic_opening_hours.open_time),
           close_time = COALESCE(EXCLUDED.close_time, clinic_opening_hours.close_time),
           break_start = EXCLUDED.break_start,
           break_end = EXCLUDED.break_end,
           is_closed = EXCLUDED.is_closed`,
        [req.clinicId, day, openTime, closeTime, breakStart, breakEnd, isClosed]
      );
    }

    await client.query('COMMIT');
  } catch (err) {
    await client.query('ROLLBACK').catch(() => {});
    throw err;
  } finally {
    client.release();
  }

  const data = await loadClinic(req.clinicId);

  res.json({
    success: true,
    message: 'Clinic profile updated successfully',
    data,
  });
};

exports.uploadClinicAvatar = async (req, res) => {
  const file = flattenFiles(req)[0];
  if (!file) throw new AppError(400, 'Clinic avatar image is required', 'AVATAR_REQUIRED');

  const clinicResult = await pool.query('SELECT avatar_url FROM clinics WHERE id = $1', [
    req.clinicId,
  ]);
  if (!clinicResult.rows[0]) {
    await cleanupFiles([file]);
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }

  const oldAvatar = clinicResult.rows[0].avatar_url;
  const avatarUrl = `/uploads/clinics/${file.filename}`;

  try {
    await pool.query(
      'UPDATE clinics SET avatar_url = $1, updated_at = NOW() WHERE id = $2',
      [avatarUrl, req.clinicId]
    );
  } catch (err) {
    await cleanupFiles([file]);
    throw err;
  }

  await removeClinicAvatar(oldAvatar);

  res.json({
    success: true,
    message: 'Clinic avatar updated successfully',
    data: {
      avatar_url: avatarUrl,
      avatarUrl,
    },
  });
};

exports.changePassword = async (req, res) => {
  const currentPassword =
    pick(req.body, ['currentPassword', 'current_password', 'oldPassword', 'old_password']);
  const newPassword = pick(req.body, ['newPassword', 'new_password']);

  if (!currentPassword || !newPassword) {
    throw new AppError(
      400,
      'Current password and new password are required',
      'PASSWORD_FIELDS_REQUIRED'
    );
  }
  if (String(newPassword).length < 8) {
    throw new AppError(400, 'New password must be at least 8 characters', 'PASSWORD_TOO_SHORT');
  }

  const { rows } = await pool.query('SELECT password_hash FROM users WHERE id = $1', [req.userId]);
  if (!rows[0]) throw new AppError(404, 'Account not found', 'USER_NOT_FOUND');
  if (!rows[0].password_hash) {
    throw new AppError(400, 'This account has no password set', 'PASSWORD_NOT_SET');
  }

  const matches = await bcrypt.compare(String(currentPassword), rows[0].password_hash);
  if (!matches) {
    throw new AppError(400, 'Current password is incorrect', 'INVALID_CURRENT_PASSWORD');
  }

  const hash = await bcrypt.hash(String(newPassword), 10);
  await pool.query('UPDATE users SET password_hash = $1, updated_at = NOW() WHERE id = $2', [
    hash,
    req.userId,
  ]);

  res.json({
    success: true,
    message: 'Password changed successfully',
    data: null,
  });
};

/* ------------------------------------------------------------------ */
/* Pet lookup by QR token / Health ID                                 */
/* ------------------------------------------------------------------ */

exports.lookupPetByCode = async (req, res) => {
  const query = req.query || {};
  const rawCode = String(
    query.code || query.qr_token || query.qrToken || query.health_id || query.healthId || ''
  ).trim();

  if (!rawCode) {
    throw new AppError(
      400,
      'Pet code is required (#PT-XXXX Health ID or scanned QR token)',
      'PET_CODE_REQUIRED'
    );
  }

  // The Android QR payload is the pet qr_token (UUID). Scanned text may also be
  // a URL wrapping that token, so extract a UUID when one is present anywhere.
  let qrToken = null;
  let healthId = null;

  const uuidMatch = rawCode.match(
    /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i
  );
  if (uuidMatch) {
    qrToken = uuidMatch[0].toLowerCase();
  } else {
    const upper = rawCode.toUpperCase();
    const healthMatch =
      upper.match(/#PT-(\d+)/) || upper.match(/^PT-(\d+)$/) || rawCode.match(/^#?(\d{4,})$/);
    if (healthMatch) {
      healthId = '#PT-' + String(parseInt(healthMatch[1], 10)).padStart(4, '0');
    } else {
      // Typed exactly as stored (compared case-insensitively below).
      healthId = upper;
    }
  }

  const conditions = [];
  const values = [];
  if (qrToken) {
    values.push(qrToken);
    conditions.push(`p.qr_token = $${values.length}::uuid`);
  }
  if (healthId) {
    values.push(healthId);
    conditions.push(`UPPER(p.health_id) = $${values.length}`);
  }

  const petResult = await pool.query(
    `SELECT p.id, p.name, p.breed, p.gender, p.date_of_birth,
            p.weight_kg::float AS weight_kg, p.avatar_url, p.health_id, p.qr_token,
            p.last_vet_visit_date, p.created_at, p.updated_at,
            s.id AS species_id, s.code AS species_code, s.name AS species_name,
            u.id AS owner_id, u.full_name AS owner_name,
            u.phone_number AS owner_phone, u.email AS owner_email
     FROM pets p
     JOIN pet_species s ON s.id = p.species_id
     JOIN users u ON u.id = p.user_id
     WHERE p.deleted_at IS NULL AND (${conditions.join(' OR ')})
     LIMIT 1`,
    values
  );

  const petRow = petResult.rows[0];
  if (!petRow) {
    throw new AppError(
      404,
      'No pet found for the provided Health ID / QR code',
      'PET_NOT_FOUND'
    );
  }

  const petId = petRow.id;

  const [allergiesResult, vaccinationsResult, recordsResult] = await Promise.all([
    pool.query(
      `SELECT id, allergen
       FROM pet_allergies
       WHERE pet_id = $1
       ORDER BY LOWER(allergen) ASC`,
      [petId]
    ),
    pool.query(
      `SELECT v.id, v.vaccine_name, v.vaccination_date, v.next_due_date,
              v.status, v.dose_number, v.notes, v.clinic_id,
              c.name AS clinic_name
       FROM vaccinations v
       LEFT JOIN clinics c ON c.id = v.clinic_id
       WHERE v.pet_id = $1
       ORDER BY v.vaccination_date DESC, v.created_at DESC`,
      [petId]
    ),
    pool.query(
      `SELECT mr.id, mr.appointment_id, a.booking_code, mr.clinic_id,
              c.name AS clinic_name, mr.record_type, mr.visit_date,
              mr.diagnosis, mr.condition_status, mr.treatment, mr.notes,
              mr.attending_vet, mr.created_at, mr.updated_at
       FROM medical_records mr
       LEFT JOIN clinics c ON c.id = mr.clinic_id
       LEFT JOIN appointments a ON a.id = mr.appointment_id
       WHERE mr.pet_id = $1
       ORDER BY mr.visit_date DESC, mr.created_at DESC`,
      [petId]
    ),
  ]);

  const allergies = allergiesResult.rows.map((row) => ({
    id: row.id,
    allergen: row.allergen,
    name: row.allergen,
  }));

  const vaccinations = vaccinationsResult.rows.map((row) => ({
    id: row.id,
    vaccination_id: row.id,
    vaccinationId: row.id,
    vaccine_name: row.vaccine_name,
    vaccineName: row.vaccine_name,
    vaccination_date: formatDateOnly(row.vaccination_date),
    vaccinationDate: formatDateOnly(row.vaccination_date),
    next_due_date: formatDateOnly(row.next_due_date),
    nextDueDate: formatDateOnly(row.next_due_date),
    status: row.status,
    dose_number: row.dose_number,
    doseNumber: row.dose_number,
    clinic_id: row.clinic_id,
    clinicId: row.clinic_id,
    clinic_name: row.clinic_name,
    clinicName: row.clinic_name,
    notes: row.notes,
  }));

  const medicalRecords = recordsResult.rows.map((row) => ({
    id: row.id,
    record_id: row.id,
    recordId: row.id,
    appointment_id: row.appointment_id,
    appointmentId: row.appointment_id,
    booking_code: row.booking_code,
    bookingCode: row.booking_code,
    clinic_id: row.clinic_id,
    clinicId: row.clinic_id,
    clinic_name: row.clinic_name,
    clinicName: row.clinic_name,
    record_type: row.record_type,
    recordType: row.record_type,
    visit_date: formatDateOnly(row.visit_date),
    visitDate: formatDateOnly(row.visit_date),
    diagnosis: row.diagnosis,
    condition_status: row.condition_status,
    conditionStatus: row.condition_status,
    treatment: row.treatment,
    notes: row.notes,
    attending_vet: row.attending_vet,
    attendingVet: row.attending_vet,
    created_at: formatTimestamp(row.created_at),
    createdAt: formatTimestamp(row.created_at),
    updated_at: formatTimestamp(row.updated_at),
    updatedAt: formatTimestamp(row.updated_at),
  }));

  const pet = {
    id: petRow.id,
    pet_id: petRow.id,
    petId: petRow.id,
    name: petRow.name,
    pet_name: petRow.name,
    petName: petRow.name,
    species: petRow.species_name,
    species_name: petRow.species_name,
    speciesName: petRow.species_name,
    species_code: petRow.species_code,
    speciesCode: petRow.species_code,
    breed: petRow.breed,
    gender: petRow.gender,
    weight_kg: petRow.weight_kg !== null && petRow.weight_kg !== undefined ? Number(petRow.weight_kg) : null,
    weightKg: petRow.weight_kg !== null && petRow.weight_kg !== undefined ? Number(petRow.weight_kg) : null,
    date_of_birth: formatDateOnly(petRow.date_of_birth),
    dateOfBirth: formatDateOnly(petRow.date_of_birth),
    avatar_url: petRow.avatar_url,
    avatarUrl: petRow.avatar_url,
    health_id: petRow.health_id,
    healthId: petRow.health_id,
    qr_token: petRow.qr_token,
    qrToken: petRow.qr_token,
    last_vet_visit_date: formatDateOnly(petRow.last_vet_visit_date),
    lastVetVisitDate: formatDateOnly(petRow.last_vet_visit_date),
  };

  const owner = {
    id: petRow.owner_id,
    owner_id: petRow.owner_id,
    ownerId: petRow.owner_id,
    user_id: petRow.owner_id,
    userId: petRow.owner_id,
    full_name: petRow.owner_name,
    fullName: petRow.owner_name,
    owner_name: petRow.owner_name,
    ownerName: petRow.owner_name,
    name: petRow.owner_name,
    phone_number: petRow.owner_phone,
    phoneNumber: petRow.owner_phone,
    phone: petRow.owner_phone,
    email: petRow.owner_email,
    owner_email: petRow.owner_email,
    ownerEmail: petRow.owner_email,
  };

  res.json({
    success: true,
    message: 'Retrieved pet profile successfully',
    data: {
      pet,
      owner,
      allergies,
      pet_allergies: allergies,
      petAllergies: allergies,
      vaccinations,
      medical_records: medicalRecords,
      medicalRecords,
    },
  });
};
