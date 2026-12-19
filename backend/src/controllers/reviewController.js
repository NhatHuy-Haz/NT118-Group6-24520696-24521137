const pool = require('../config/db');
const AppError = require('../utils/AppError');

/**
 * Chuẩn hóa object review để trả về cả định dạng camelCase lẫn snake_case
 */
function formatReview(row) {
  let tags = row.tags;
  if (typeof tags === 'string') {
    try {
      tags = JSON.parse(tags);
    } catch {
      tags = [];
    }
  }
  if (!Array.isArray(tags)) tags = [];

  const userName = row.user_name || row.full_name || '';
  const userAvatar = row.user_avatar_url || row.avatar_url || null;

  return {
    id: row.id,
    appointment_id: row.appointment_id,
    appointmentId: row.appointment_id,
    user_id: row.user_id,
    userId: row.user_id,
    clinic_id: row.clinic_id,
    clinicId: row.clinic_id,
    rating: Number(row.rating),
    comment: row.comment || '',
    tags,
    created_at: row.created_at,
    createdAt: row.created_at,
    user_name: userName,
    userName: userName,
    full_name: userName,
    user_avatar_url: userAvatar,
    userAvatarUrl: userAvatar,
    avatar_url: userAvatar,
  };
}

/**
 * 1. POST /v1/reviews
 * Đánh giá phòng khám sau khi hoàn thành lịch hẹn
 */
exports.createReview = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  if (!userId) {
    throw new AppError(401, 'Please log in to submit a review', 'UNAUTHORIZED');
  }

  const body = req.body;
  const appointmentId = body.appointmentId || body.appointment_id;
  const rating = Number(body.rating);
  const comment = body.comment !== undefined && body.comment !== null ? String(body.comment).trim() : null;

  let tags = [];
  if (Array.isArray(body.tags)) {
    tags = body.tags;
  } else if (typeof body.tags === 'string' && body.tags.trim() !== '') {
    try {
      const parsed = JSON.parse(body.tags);
      tags = Array.isArray(parsed) ? parsed : [body.tags];
    } catch {
      tags = [body.tags];
    }
  }

  // 1. Kiểm tra lịch hẹn tồn tại và thuộc về user
  const apptRes = await pool.query(
    'SELECT id, user_id, clinic_id, status FROM appointments WHERE id = $1',
    [appointmentId]
  );
  const appointment = apptRes.rows[0];

  if (!appointment || appointment.user_id !== userId) {
    throw new AppError(404, 'Appointment not found or you do not have permission to access it', 'APPOINTMENT_NOT_FOUND');
  }

  // 2. Kiểm tra trạng thái lịch hẹn BẮT BUỘC phải là COMPLETED
  if (appointment.status !== 'COMPLETED') {
    throw new AppError(
      400,
      'Only completed appointments can be reviewed',
      'INVALID_APPOINTMENT_STATUS'
    );
  }

  // 3. Kiểm tra xem lịch hẹn đã được đánh giá chưa
  const existingReview = await pool.query(
    'SELECT id FROM clinic_reviews WHERE appointment_id = $1',
    [appointmentId]
  );
  if (existingReview.rowCount > 0) {
    throw new AppError(409, 'This appointment has already been reviewed', 'REVIEW_ALREADY_EXISTS');
  }

  // 4. Thực hiện Transaction: Lưu review và cập nhật rating / review_count của phòng khám
  const client = await pool.connect();
  try {
    await client.query('BEGIN');

    const insertQuery = `
      INSERT INTO clinic_reviews (
        appointment_id,
        user_id,
        clinic_id,
        rating,
        comment,
        tags
      ) VALUES ($1, $2, $3, $4, $5, $6::jsonb)
      RETURNING id, appointment_id, user_id, clinic_id, rating, comment, tags, created_at
    `;
    const insertRes = await client.query(insertQuery, [
      appointmentId,
      userId,
      appointment.clinic_id,
      rating,
      comment,
      JSON.stringify(tags),
    ]);

    // Cập nhật lại rating trung bình và review_count trong bảng clinics
    const updateClinicQuery = `
      UPDATE clinics
      SET
        rating = (
          SELECT COALESCE(ROUND(AVG(rating)::numeric, 1), 5.0)
          FROM clinic_reviews
          WHERE clinic_id = $1
        ),
        review_count = (
          SELECT COUNT(*)::int
          FROM clinic_reviews
          WHERE clinic_id = $1
        ),
        updated_at = NOW()
      WHERE id = $1
      RETURNING id, rating, review_count
    `;
    await client.query(updateClinicQuery, [appointment.clinic_id]);

    await client.query('COMMIT');

    const createdReview = insertRes.rows[0];

    // Lấy thông tin user để trả về đầy đủ
    const userRes = await pool.query('SELECT full_name, avatar_url FROM users WHERE id = $1', [userId]);
    const user = userRes.rows[0] || {};
    createdReview.full_name = user.full_name;
    createdReview.avatar_url = user.avatar_url;

    res.status(201).json({
      success: true,
      message: 'Review submitted successfully',
      data: formatReview(createdReview),
    });
  } catch (err) {
    await client.query('ROLLBACK');
    if (err.code === '23505') {
      throw new AppError(409, 'This appointment has already been reviewed', 'REVIEW_ALREADY_EXISTS');
    }
    throw err;
  } finally {
    client.release();
  }
};

/**
 * 2. GET /v1/clinics/:clinicId/reviews
 * Lấy danh sách đánh giá của phòng khám kèm thông tin người đánh giá và bảng thống kê số liệu
 */
exports.getClinicReviews = async (req, res) => {
  const { clinicId } = req.params;

  // Kiểm tra phòng khám tồn tại
  const clinicCheck = await pool.query(
    'SELECT id, name, rating::float, review_count FROM clinics WHERE id = $1',
    [clinicId]
  );
  if (!clinicCheck.rows[0]) {
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }

  const query = `
    SELECT
      r.id,
      r.appointment_id,
      r.user_id,
      r.clinic_id,
      r.rating,
      r.comment,
      r.tags,
      r.created_at,
      u.full_name AS user_name,
      u.avatar_url AS user_avatar_url
    FROM clinic_reviews r
    JOIN users u ON r.user_id = u.id
    WHERE r.clinic_id = $1
    ORDER BY r.created_at DESC
  `;

  const { rows } = await pool.query(query, [clinicId]);
  const total = rows.length;

  // Đếm số lượng cho từng mức sao từ 1 đến 5
  const counts = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 };
  let ratingSum = 0;
  for (const r of rows) {
    const star = Math.min(5, Math.max(1, Math.round(Number(r.rating))));
    counts[star] = (counts[star] || 0) + 1;
    ratingSum += Number(r.rating);
  }

  // Tính phần trăm cho từng mức sao (0-100%)
  const breakdown = {};
  for (let s = 1; s <= 5; s++) {
    const c = counts[s] || 0;
    const p = total > 0 ? Math.round((c / total) * 100) : 0;
    breakdown[s] = { count: c, percentage: p };
    breakdown['star' + s] = { count: c, percentage: p };
  }

  const averageRating = total > 0
    ? Math.round((ratingSum / total) * 10) / 10
    : (clinicCheck.rows[0].rating !== null && clinicCheck.rows[0].rating !== undefined
        ? Number(clinicCheck.rows[0].rating)
        : 0.0);

  const summary = {
    average_rating: averageRating,
    averageRating: averageRating,
    total_reviews: total,
    totalReviews: total,
    breakdown,
  };

  res.json({
    success: true,
    message: 'Retrieved reviews successfully',
    clinic: {
      id: clinicCheck.rows[0].id,
      name: clinicCheck.rows[0].name,
      rating: averageRating,
      reviewCount: total,
      review_count: total,
    },
    summary,
    data: rows.map(formatReview),
  });
};
