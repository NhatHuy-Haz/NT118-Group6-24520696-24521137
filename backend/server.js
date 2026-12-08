require('dotenv').config({ path: require('path').resolve(__dirname, '.env') });
const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const path = require('path');
const network = require('./network.json');

const weakSecrets = ['JWT_SECRET', 'OTP_SECRET'].filter(
  (name) => !process.env[name] || Buffer.byteLength(process.env[name], 'utf8') < 32
);

const authRoutes = require('./src/routes/authRoutes');
const clinicRoutes = require('./src/routes/clinicRoutes');
const userRoutes = require('./src/routes/userRoutes');
const petRoutes = require('./src/routes/petRoutes');
const taskRoutes = require('./src/routes/taskRoutes');
const appointmentRoutes = require('./src/routes/appointmentRoutes');
const paymentRoutes = require('./src/routes/paymentRoutes');
const reviewRoutes = require('./src/routes/reviewRoutes');
const homeRoutes = require('./src/routes/homeRoutes');
const healthRoutes = require('./src/routes/healthRoutes');
const healthAliasRoutes = require('./src/routes/healthAliasRoutes');
const clinicAdminRoutes = require('./src/routes/clinicAdminRoutes');
const { errorHandler, notFound } = require('./src/middlewares/errorHandler');

const app = express();
app.set('trust proxy', 1);
// Cho phép inline script của trang web admin (startbootstrap demo) chạy được.
app.use(helmet({
  contentSecurityPolicy: {
    directives: {
      ...(helmet.contentSecurityPolicy && helmet.contentSecurityPolicy.directives) || {},
      scriptSrc: ["'self'", "'unsafe-inline'", 'https://cdnjs.cloudflare.com'],
      imgSrc: ["'self'", 'data:', 'blob:', 'https:'],
      mediaSrc: ["'self'", 'blob:', 'mediastream:'],
      connectSrc: ["'self'", 'https:', 'blob:'],
      workerSrc: ["'self'", 'blob:'],
    },
  },
}));
app.use(cors({
  origin(origin, callback) {
    // Allow requests with no Origin (curl/server-to-server) and file:// pages (Origin: "null")
    if (!origin || origin === 'null') return callback(null, true);
    // Allow localhost / 127.0.0.1 on any port (web admin dev)
    if (/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/i.test(origin)) return callback(null, true);
    // Allow other origins (mobile/web clients) in this project
    return callback(null, true);
  },
  methods: ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'],
  allowedHeaders: ['Content-Type', 'Authorization'],
}));

// Stripe webhook cần raw body để xác thực chữ ký, phải đứng trước express.json().
app.use('/v1/payments/stripe/webhook', express.raw({ type: 'application/json' }));

app.use(express.json());
app.use(express.urlencoded({ extended: true }));

// Static phải đứng TRƯỚC notFound
app.use('/uploads', express.static(path.join(process.cwd(), 'uploads')));
app.use('/admin', express.static(path.join(__dirname, '..', 'web_admin', 'startbootstrap-sb-admin-2-gh-pages')));

app.get('/health', (req, res) => res.json({ success: true, data: { status: 'ok' } }));

const v1 = express.Router();
v1.use('/auth', authRoutes);
v1.use('/payments', paymentRoutes); // Đưa lên trên cùng trước các router có requireAuth toàn cục
v1.use('/users', userRoutes);
v1.use('/clinic-admin', clinicAdminRoutes);
v1.use('/health', healthRoutes);
v1.use(clinicRoutes);
v1.use(reviewRoutes);
v1.use(healthAliasRoutes);
v1.use(petRoutes);
v1.use(taskRoutes);
v1.use(appointmentRoutes);
v1.use(homeRoutes);
v1.use(require('./src/routes/chatRoutes'));
v1.use('/health', healthRoutes);
app.use('/v1', v1);

app.use(notFound);
app.use(errorHandler);

process.on('unhandledRejection', (err) => {
  console.error('[ERROR] Unhandled rejection:', err);
});
process.on('uncaughtException', (err) => {
  console.error('[ERROR] Uncaught exception:', err);
});

const PORT = process.env.PORT || network.LISTEN_PORT;
app.listen(PORT, network.LISTEN_HOST, () => {
  console.log(`[SERVER] Server is running on port ${PORT}`);
});
