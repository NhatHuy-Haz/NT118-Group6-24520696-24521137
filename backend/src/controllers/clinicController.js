const pool = require('../config/db');
const AppError = require('../utils/AppErorr');
const { loadEligibility } = require('../services/clinicBooking');

/**
 * 1. GET /v1/clinics
 * Tìm kiếm/lọc danh sách phòng khám
 * Query params: search, categoryId, lat, lng, radius
 */
exports.listClinics = async (req, res) => {
  const { search, categoryId, lat, lng, radius } = req.validatedQuery || req.query;

  const hasLocation =
    lat !== undefined &&
    lat !== null &&
    lng !== undefined &&
    lng !== null &&
    !isNaN(Number(lat)) &&
    !isNaN(Number(lng));

  const values = [];
  const conditions = [];

  let distanceSelect = 'NULL::float AS distance_km';
  let distanceFormula = '';

  if (hasLocation) {
    values.push(Number(lat), Number(lng));
    const latIdx = values.length - 1;
    const lngIdx = values.length;

    distanceFormula = `(6371 * 2 * asin(sqrt(
      power(sin(radians((c.latitude - $${latIdx}) / 2)), 2) +
      cos(radians($${latIdx})) * cos(radians(c.latitude)) *
      power(sin(radians((c.longitude - $${lngIdx}) / 2)), 2)
    )))`;

    distanceSelect = `ROUND(${distanceFormula}::numeric, 1)::float AS distance_km`;

    if (radius && Number(radius) > 0) {
      values.push(Number(radius));
      conditions.push(`${distanceFormula} <= $${values.length}`);
    }
  }

  if (search && search.trim() !== '') {
    values.push(`%${search.trim()}%`);
    const searchIdx = values.length;
    conditions.push(`(c.name ILIKE $${searchIdx} OR c.address ILIKE $${searchIdx})`);
  }

  if (categoryId) {
    values.push(Number(categoryId));
    const catIdx = values.length;
    conditions.push(
      `EXISTS (SELECT 1 FROM clinic_services cs WHERE cs.clinic_id = c.id AND cs.category_id = $${catIdx})`
    );
  }

  const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
  const orderByClause = hasLocation
    ? 'ORDER BY distance_km ASC NULLS LAST, c.rating DESC, c.name ASC'
    : 'ORDER BY c.rating DESC, c.name ASC';

  const query = `
    SELECT
      c.id,
      c.name,
      c.address,
      c.phone_number,
      c.phone_number AS phone,
      c.email,
      c.avatar_url,
      c.avatar_url AS image_url,
      c.avatar_url AS "imageUrl",
      c.description,
      COALESCE(rev_stats.avg_rating, c.rating)::float AS rating,
      COALESCE(rev_stats.review_count, c.review_count, 0)::int AS review_count,
      COALESCE(rev_stats.review_count, c.review_count, 0)::int AS "reviewCount",
      c.latitude::float,
      c.longitude::float,
      COALESCE(to_char(cur_oh.open_time, 'HH24:MI'), '08:00') AS open_time,
      COALESCE(to_char(cur_oh.open_time, 'HH24:MI'), '08:00') AS "openTime",
      COALESCE(to_char(cur_oh.close_time, 'HH24:MI'), '20:00') AS close_time,
      COALESCE(to_char(cur_oh.close_time, 'HH24:MI'), '20:00') AS "closeTime",
      c.created_at,
      c.updated_at,
      ${distanceSelect},
      COALESCE(
        cur_oh.is_closed = false
        AND (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time BETWEEN cur_oh.open_time AND cur_oh.close_time
        AND (cur_oh.break_start IS NULL OR (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time NOT BETWEEN cur_oh.break_start AND cur_oh.break_end),
        true
      ) AS is_open,
      COALESCE(
        cur_oh.is_closed = false
        AND (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time BETWEEN cur_oh.open_time AND cur_oh.close_time
        AND (cur_oh.break_start IS NULL OR (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time NOT BETWEEN cur_oh.break_start AND cur_oh.break_end),
        true
      ) AS "isOpen"
    FROM clinics c
    LEFT JOIN LATERAL (
      SELECT
        ROUND(AVG(cr.rating)::numeric, 1) AS avg_rating,
        COUNT(*)::int AS review_count
      FROM clinic_reviews cr
      WHERE cr.clinic_id = c.id
    ) rev_stats ON true
    LEFT JOIN LATERAL (
      SELECT
        today_oh.open_time,
        today_oh.close_time,
        today_oh.break_start,
        today_oh.break_end,
        today_oh.is_closed
      FROM clinic_opening_hours today_oh
      WHERE today_oh.clinic_id = c.id
        AND today_oh.day_of_week = EXTRACT(DOW FROM NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')
      LIMIT 1
    ) cur_oh ON true
    ${whereClause}
    ${orderByClause}
  `;

  const { rows } = await pool.query(query, values);

  // Attach the shared booking-eligibility flags to every clinic. Still-configuring
  // clinics stay in discovery, but the app disables their booking action.
  const eligibilityByClinic = await loadEligibility(rows.map((row) => row.id));

  const formattedRows = rows.map((r) => ({
    ...r,
    ...(eligibilityByClinic.get(String(r.id)) || {}),
    id: r.id,
    name: r.name,
    address: r.address,
    phone: r.phone_number || r.phone || '',
    phone_number: r.phone_number || r.phone || '',
    phoneNumber: r.phone_number || r.phone || '',
    rating: Number(r.rating != null ? r.rating : 5.0),
    review_count: Number(r.review_count != null ? r.review_count : 0),
    reviewCount: Number(r.review_count != null ? r.review_count : 0),
    image_url: r.avatar_url || '',
    imageUrl: r.avatar_url || '',
    avatar_url: r.avatar_url || '',
    avatarUrl: r.avatar_url || '',
    latitude: r.latitude != null ? Number(r.latitude) : null,
    longitude: r.longitude != null ? Number(r.longitude) : null,
    open_time: r.open_time || '08:00',
    openTime: r.open_time || '08:00',
    close_time: r.close_time || '20:00',
    closeTime: r.close_time || '20:00',
    distance_km: r.distance_km != null ? Number(r.distance_km) : null,
    distanceKm: r.distance_km != null ? Number(r.distance_km) : null,
    is_open: Boolean(r.is_open),
    isOpen: Boolean(r.is_open),
  }));

  res.json({
    success: true,
    message: 'Retrieved clinic list successfully',
    data: formattedRows,
  });
};

/**
 * 2. GET /v1/clinics/:clinicId
 * Chi tiết phòng khám kèm giờ mở cửa
 */
exports.getClinic = async (req, res) => {
  const { clinicId } = req.params;
  const { lat, lng } = req.query;

  const hasLocation =
    lat !== undefined &&
    lat !== null &&
    lng !== undefined &&
    lng !== null &&
    !isNaN(Number(lat)) &&
    !isNaN(Number(lng));

  const values = [clinicId];
  let distanceSelect = 'NULL::float AS distance_km';

  if (hasLocation) {
    values.push(Number(lat), Number(lng));
    const latIdx = 2;
    const lngIdx = 3;

    const distanceFormula = `(6371 * 2 * asin(sqrt(
      power(sin(radians((c.latitude - $${latIdx}) / 2)), 2) +
      cos(radians($${latIdx})) * cos(radians(c.latitude)) *
      power(sin(radians((c.longitude - $${lngIdx}) / 2)), 2)
    )))`;

    distanceSelect = `ROUND(${distanceFormula}::numeric, 1)::float AS distance_km`;
  }

  const clinicQuery = `
    SELECT
      c.id,
      c.name,
      c.address,
      c.phone_number,
      c.phone_number AS phone,
      c.email,
      c.avatar_url,
      c.avatar_url AS image_url,
      c.avatar_url AS "imageUrl",
      c.description,
      COALESCE(rev_stats.avg_rating, c.rating)::float AS rating,
      COALESCE(rev_stats.review_count, c.review_count, 0)::int AS review_count,
      COALESCE(rev_stats.review_count, c.review_count, 0)::int AS "reviewCount",
      c.latitude::float,
      c.longitude::float,
      COALESCE(to_char(cur_oh.open_time, 'HH24:MI'), '08:00') AS open_time,
      COALESCE(to_char(cur_oh.open_time, 'HH24:MI'), '08:00') AS "openTime",
      COALESCE(to_char(cur_oh.close_time, 'HH24:MI'), '20:00') AS close_time,
      COALESCE(to_char(cur_oh.close_time, 'HH24:MI'), '20:00') AS "closeTime",
      c.created_at,
      c.updated_at,
      ${distanceSelect},
      COALESCE(
        cur_oh.is_closed = false
        AND (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time BETWEEN cur_oh.open_time AND cur_oh.close_time
        AND (cur_oh.break_start IS NULL OR (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time NOT BETWEEN cur_oh.break_start AND cur_oh.break_end),
        true
      ) AS is_open,
      COALESCE(
        cur_oh.is_closed = false
        AND (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time BETWEEN cur_oh.open_time AND cur_oh.close_time
        AND (cur_oh.break_start IS NULL OR (NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')::time NOT BETWEEN cur_oh.break_start AND cur_oh.break_end),
        true
      ) AS "isOpen"
    FROM clinics c
    LEFT JOIN LATERAL (
      SELECT
        ROUND(AVG(cr.rating)::numeric, 1) AS avg_rating,
        COUNT(*)::int AS review_count
      FROM clinic_reviews cr
      WHERE cr.clinic_id = c.id
    ) rev_stats ON true
    LEFT JOIN LATERAL (
      SELECT
        today_oh.open_time,
        today_oh.close_time,
        today_oh.break_start,
        today_oh.break_end,
        today_oh.is_closed
      FROM clinic_opening_hours today_oh
      WHERE today_oh.clinic_id = c.id
        AND today_oh.day_of_week = EXTRACT(DOW FROM NOW() AT TIME ZONE 'Asia/Ho_Chi_Minh')
      LIMIT 1
    ) cur_oh ON true
    WHERE c.id = $1
  `;

  const { rows } = await pool.query(clinicQuery, values);
  if (!rows[0]) {
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }

  const hoursQuery = `
    SELECT
      id,
      day_of_week,
      open_time,
      close_time,
      break_start,
      break_end,
      is_closed
    FROM clinic_opening_hours
    WHERE clinic_id = $1
    ORDER BY day_of_week ASC
  `;
  const { rows: openingHours } = await pool.query(hoursQuery, [clinicId]);

  const formattedHours = openingHours.map((h) => ({
    id: h.id,
    day_of_week: h.day_of_week,
    dayOfWeek: h.day_of_week,
    open_time: h.open_time,
    openTime: h.open_time,
    close_time: h.close_time,
    closeTime: h.close_time,
    break_start: h.break_start,
    breakStart: h.break_start,
    break_end: h.break_end,
    breakEnd: h.break_end,
    is_closed: h.is_closed,
    isClosed: h.is_closed,
  }));

  const r = rows[0];
  const eligibilityByClinic = await loadEligibility([r.id]);
  const clinicData = {
    ...r,
    ...(eligibilityByClinic.get(String(r.id)) || {}),
    id: r.id,
    name: r.name,
    address: r.address,
    phone: r.phone_number || r.phone || '',
    phone_number: r.phone_number || r.phone || '',
    phoneNumber: r.phone_number || r.phone || '',
    rating: Number(r.rating != null ? r.rating : 5.0),
    review_count: Number(r.review_count != null ? r.review_count : 0),
    reviewCount: Number(r.review_count != null ? r.review_count : 0),
    image_url: r.avatar_url || '',
    imageUrl: r.avatar_url || '',
    avatar_url: r.avatar_url || '',
    avatarUrl: r.avatar_url || '',
    latitude: r.latitude != null ? Number(r.latitude) : null,
    longitude: r.longitude != null ? Number(r.longitude) : null,
    open_time: r.open_time || '08:00',
    openTime: r.open_time || '08:00',
    close_time: r.close_time || '20:00',
    closeTime: r.close_time || '20:00',
    distance_km: r.distance_km != null ? Number(r.distance_km) : null,
    distanceKm: r.distance_km != null ? Number(r.distance_km) : null,
    is_open: Boolean(r.is_open),
    isOpen: Boolean(r.is_open),
    opening_hours: formattedHours,
    openingHours: formattedHours,
  };

  res.json({
    success: true,
    message: 'Retrieved clinic details successfully',
    data: clinicData,
  });
};

/**
 * 3. GET /v1/clinics/:clinicId/services
 * Danh sách dịch vụ và giá của phòng khám
 */
exports.listClinicServices = async (req, res) => {
  const { clinicId } = req.params;

  const clinicCheck = await pool.query('SELECT id FROM clinics WHERE id = $1', [clinicId]);
  if (!clinicCheck.rows[0]) {
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }

  const query = `
    SELECT
      cs.id,
      cs.clinic_id,
      cs.category_id,
      sc.name AS category_name,
      sc.icon_url AS category_icon_url,
      cs.name,
      cs.description,
      cs.price::float,
      cs.duration_minutes,
      cs.created_at,
      cs.updated_at
    FROM clinic_services cs
    LEFT JOIN service_categories sc ON cs.category_id = sc.id
    WHERE cs.clinic_id = $1 AND cs.status = 'Active'
    ORDER BY cs.category_id ASC, cs.price ASC
  `;

  const { rows } = await pool.query(query, [clinicId]);

  res.json({
    success: true,
    message: 'Retrieved clinic services successfully',
    data: rows,
  });
};

/**
 * 4. GET /v1/service-categories
 * Danh mục dịch vụ phòng khám
 */
exports.listServiceCategories = async (req, res) => {
  const query = `
    SELECT
      id,
      name,
      icon_url,
      created_at
    FROM service_categories
    ORDER BY id ASC
  `;

  const { rows } = await pool.query(query);

  res.json({
    success: true,
    message: 'Retrieved service categories successfully',
    data: rows,
  });
};

exports.listCategories = exports.listServiceCategories;

