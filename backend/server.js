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
const { errorHandler, notFound } = require('./src/middlewares/errorHandler');

const app = express();
app.set('trust proxy', 1);
app.use(helmet());
app.use(cors());

// Stripe webhook cần raw body để xác thực chữ ký, phải đứng trước express.json().
app.use('/v1/payments/stripe/webhook', express.raw({ type: 'application/json' }));

app.use(express.json());
app.use(express.urlencoded({ extended: true }));

// Static phải đứng TRƯỚC notFound
app.use('/uploads', express.static(path.join(process.cwd(), 'uploads')));

app.get('/health', (req, res) => res.json({ success: true, data: { status: 'ok' } }));

const v1 = express.Router();
v1.use('/auth', authRoutes);
v1.use('/payments', paymentRoutes); // Đưa lên trên cùng trước các router có requireAuth toàn cục
v1.use('/users', userRoutes);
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
