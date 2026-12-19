const pool = require('../config/db');
const AppError = require('../utils/AppError');

/**
 * Shared clinic booking-eligibility rule.
 *
 * A clinic can accept a NEW booking only when ALL of the following hold:
 *   1. It has a non-blank address and phone number.
 *   2. It has at least one valid opening-hours row (open < close, day not closed).
 *   3. It has at least one bookable (Active) service.
 *   4. There is at least one future date/time that can still be booked under the
 *      app's existing availability model (opening hours + break + per-hour capacity)
 *      in the Asia/Ho_Chi_Minh time zone.
 *
 * Opening hours alone are NOT enough to enable booking.
 *
 * This module is used by the owner-facing clinic API (list/detail) and by every
 * appointment-creation endpoint so the rule can never drift between screens.
 */

const TIME_ZONE = 'Asia/Ho_Chi_Minh';
const DEFAULT_MAX_SLOTS_PER_HOUR = 3;
// How far ahead we look for a free slot. Keeps eligibility deterministic and cheap.
const FUTURE_WINDOW_DAYS = 60;

function hasText(value) {
  if (value === null || value === undefined) return false;
  // Treat whitespace (incl. non-breaking spaces) and BOM as blank.
  return String(value).replace(/[\s\uFEFF]/g, '').length > 0;
}

function toMinutes(value) {
  if (value === null || value === undefined) return null;
  const parts = String(value).trim().split(':');
  const hours = parseInt(parts[0], 10);
  const minutes = parseInt(parts[1], 10);
  if (!Number.isFinite(hours) || !Number.isFinite(minutes)) return null;
  if (hours < 0 || hours > 24 || minutes < 0 || minutes > 59) return null;
  return hours * 60 + minutes;
}

function zonedParts() {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date());
  const map = {};
  for (const part of parts) {
    if (part.type !== 'literal') map[part.type] = part.value;
  }
  return {
    dateKey: `${map.year}-${map.month}-${map.day}`,
    minutes: parseInt(map.hour, 10) * 60 + parseInt(map.minute, 10),
  };
}

function addDays(dateKey, days) {
  const base = new Date(`${dateKey}T00:00:00Z`);
  base.setUTCDate(base.getUTCDate() + days);
  const year = base.getUTCFullYear();
  const month = String(base.getUTCMonth() + 1).padStart(2, '0');
  const day = String(base.getUTCDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function dayOfWeek(dateKey) {
  return new Date(`${dateKey}T00:00:00Z`).getUTCDay();
}

/**
 * Returns true when the given (date, hour) still has a bookable minute inside the
 * opening range, outside the break, and within the per-hour capacity.
 */
function hasRoomInHour(dateKey, hour, range, earliestMinute, maxSlots, bookedMap) {
  const hourStart = hour * 60;
  const hourEnd = hour * 60 + 59;

  const low = Math.max(earliestMinute, hourStart, range.open);
  const high = Math.min(range.close - 1, hourEnd);
  if (low > high) return false;

  let candidate = low;
  if (
    range.breakStart !== null &&
    range.breakEnd !== null &&
    range.breakEnd > range.breakStart &&
    candidate >= range.breakStart &&
    candidate < range.breakEnd
  ) {
    candidate = range.breakEnd;
  }
  if (candidate > high) return false;

  const booked = bookedMap.get(`${dateKey}|${hour}`) || 0;
  return booked < maxSlots;
}

function computeEligibility(clinic, hours, activeServiceCount, bookedMap) {
  const hasAddress = hasText(clinic.address);
  const hasPhone = hasText(clinic.phone_number);
  const hasBookableService = activeServiceCount > 0;
  const maxSlots = Number(clinic.max_slots_per_hour) || DEFAULT_MAX_SLOTS_PER_HOUR;

  // Group valid opening-hour rows by day of week.
  const rangesByDay = new Map();
  for (const row of hours) {
    if (row.is_closed) continue;
    const open = toMinutes(row.open_time);
    const close = toMinutes(row.close_time);
    if (open === null || close === null || close <= open) continue;

    const day = Number(row.day_of_week);
    const list = rangesByDay.get(day) || [];
    list.push({
      open,
      close,
      breakStart: toMinutes(row.break_start),
      breakEnd: toMinutes(row.break_end),
    });
    rangesByDay.set(day, list);
  }
  const hasValidHours = rangesByDay.size > 0;

  const { dateKey: todayKey, minutes: nowMinutes } = zonedParts();
  let hasFutureSlot = false;

  if (hasValidHours) {
    for (let offset = 0; offset <= FUTURE_WINDOW_DAYS && !hasFutureSlot; offset += 1) {
      const dateKey = addDays(todayKey, offset);
      const ranges = rangesByDay.get(dayOfWeek(dateKey));
      if (!ranges || ranges.length === 0) continue;

      const isToday = offset === 0;
      for (const range of ranges) {
        const earliestMinute = isToday ? Math.max(range.open, nowMinutes + 1) : range.open;
        if (earliestMinute >= range.close) continue;

        const startHour = Math.floor(earliestMinute / 60);
        const endHour = Math.floor((range.close - 1) / 60);
        for (let hour = startHour; hour <= endHour; hour += 1) {
          if (hasRoomInHour(dateKey, hour, range, earliestMinute, maxSlots, bookedMap)) {
            hasFutureSlot = true;
            break;
          }
        }
        if (hasFutureSlot) break;
      }
    }
  }

  const missing = [];
  if (!hasAddress) missing.push('address');
  if (!hasPhone) missing.push('phone');
  if (!hasValidHours) missing.push('opening_hours');
  if (!hasBookableService) missing.push('service');
  if (!hasFutureSlot) missing.push('availability');

  const eligible = missing.length === 0;

  return {
    is_bookable: eligible,
    isBookable: eligible,
    booking_eligible: eligible,
    bookingEligible: eligible,
    booking_ready: eligible,
    bookingReady: eligible,
    booking_missing: missing,
    bookingMissing: missing,
    has_address: hasAddress,
    hasAddress,
    has_phone: hasPhone,
    hasPhone,
    has_valid_opening_hours: hasValidHours,
    hasValidOpeningHours: hasValidHours,
    has_bookable_service: hasBookableService,
    hasBookableService,
    has_future_slot: hasFutureSlot,
    hasFutureSlot,
    bookable_service_count: activeServiceCount,
    bookableServiceCount: activeServiceCount,
    max_slots_per_hour: maxSlots,
    maxSlotsPerHour: maxSlots,
  };
}

/**
 * Loads eligibility for one or more clinics using a few batched queries.
 * Returns a Map keyed by clinic id (string) -> eligibility payload.
 */
async function loadEligibility(clinicIds, db = pool) {
  const ids = [...new Set((clinicIds || []).filter(Boolean).map(String))];
  const result = new Map();
  if (ids.length === 0) return result;

  const clinicsResult = await db.query(
    `SELECT id, address, phone_number, max_slots_per_hour
     FROM clinics
     WHERE id = ANY($1::uuid[])`,
    [ids]
  );
  if (clinicsResult.rows.length === 0) return result;

  const foundIds = clinicsResult.rows.map((row) => row.id);

  const hoursResult = await db.query(
    `SELECT clinic_id, day_of_week, open_time, close_time, break_start, break_end, is_closed
     FROM clinic_opening_hours
     WHERE clinic_id = ANY($1::uuid[])`,
    [foundIds]
  );

  const servicesResult = await db.query(
    `SELECT clinic_id, COUNT(*)::int AS active_services
     FROM clinic_services
     WHERE clinic_id = ANY($1::uuid[]) AND status = 'Active'
     GROUP BY clinic_id`,
    [foundIds]
  );

  const { dateKey: todayKey } = zonedParts();
  const windowEndKey = addDays(todayKey, FUTURE_WINDOW_DAYS);
  const bookedResult = await db.query(
    `SELECT clinic_id,
            appointment_date::text AS date_key,
            EXTRACT(HOUR FROM appointment_time::time)::int AS hour_slot,
            COUNT(*)::int AS booked
     FROM appointments
     WHERE clinic_id = ANY($1::uuid[])
       AND appointment_date BETWEEN $2::date AND $3::date
       AND UPPER(status) <> 'CANCELLED'
     GROUP BY clinic_id, appointment_date, hour_slot`,
    [foundIds, todayKey, windowEndKey]
  );

  const hoursByClinic = new Map();
  for (const row of hoursResult.rows) {
    const key = String(row.clinic_id);
    const list = hoursByClinic.get(key) || [];
    list.push(row);
    hoursByClinic.set(key, list);
  }

  const servicesByClinic = new Map();
  for (const row of servicesResult.rows) {
    servicesByClinic.set(String(row.clinic_id), Number(row.active_services) || 0);
  }

  const bookedByClinic = new Map();
  for (const row of bookedResult.rows) {
    const key = String(row.clinic_id);
    let map = bookedByClinic.get(key);
    if (!map) {
      map = new Map();
      bookedByClinic.set(key, map);
    }
    map.set(`${row.date_key}|${Number(row.hour_slot)}`, Number(row.booked) || 0);
  }

  for (const clinic of clinicsResult.rows) {
    const key = String(clinic.id);
    result.set(
      key,
      computeEligibility(
        clinic,
        hoursByClinic.get(key) || [],
        servicesByClinic.get(key) || 0,
        bookedByClinic.get(key) || new Map()
      )
    );
  }

  return result;
}

const REASON_LABELS = {
  address: 'a clinic address',
  phone: 'a phone number',
  opening_hours: 'valid opening hours',
  service: 'a bookable service',
  availability: 'a future bookable time slot',
};

function describeMissing(missing) {
  const labels = (missing || []).map((reason) => REASON_LABELS[reason] || reason);
  if (labels.length === 0) return 'the clinic is still being set up';
  if (labels.length === 1) return `the clinic still needs ${labels[0]}`;
  return `the clinic still needs ${labels.slice(0, -1).join(', ')} and ${labels[labels.length - 1]}`;
}

/**
 * Throws a clear 409 error when the clinic cannot accept a new booking.
 * Returns the eligibility payload when it can.
 *
 * `hasValidatedSlot` may be set to true by a creation endpoint that has just
 * validated the specific requested date/time and capacity. In that case the
 * "future availability" requirement is already proven for that request, even if
 * the slot falls outside the look-ahead window used for discovery.
 */
async function assertClinicBookable(clinicId, { hasValidatedSlot = false, db = pool } = {}) {
  const eligibility = await loadEligibility([clinicId], db);
  const payload = eligibility.get(String(clinicId));
  if (!payload) {
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }
  const blockingMissing = hasValidatedSlot
    ? payload.booking_missing.filter((reason) => reason !== 'availability')
    : payload.booking_missing;
  if (blockingMissing.length > 0) {
    throw new AppError(
      409,
      `This clinic is not ready to accept bookings yet because ${describeMissing(blockingMissing)}. Please choose another clinic.`,
      'CLINIC_NOT_READY'
    );
  }
  return payload;
}

/**
 * Backwards-compatible contact-only check. Prefer assertClinicBookable for any
 * path that creates a new booking.
 */
function requireBookingContact(clinic) {
  if (!hasText(clinic && clinic.address) || !hasText(clinic && clinic.phone_number)) {
    throw new AppError(
      409,
      'This clinic is not ready to accept bookings yet.',
      'CLINIC_NOT_READY'
    );
  }
}

module.exports = {
  loadEligibility,
  assertClinicBookable,
  requireBookingContact,
  hasText,
  TIME_ZONE,
  FUTURE_WINDOW_DAYS,
  DEFAULT_MAX_SLOTS_PER_HOUR,
};
