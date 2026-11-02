require('dotenv').config({ path: require('path').resolve(__dirname, '.env') });
const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const path = require('path');
const weakSecrets = ['JWT_SECRET', 'OTP_SECRET'].filter(
  (name) => !process.env[name] || Buffer.byteLength(process.env[name], 'utf8') < 32
);
const authRoutes = require('./src/routes/authRoutes');
const userRoutes = require('./src/routes/userRoutes');
const { errorHandler, notFound } = require('./src/middlewares/errorHandler');

const app = express();
app.set('trust proxy', 1); // cần khi đứng sau Nginx để rate limit đọc đúng IP
app.use(helmet());
app.use(cors());
app.use(express.json());

app.get('/health', (req, res) => res.json({ success: true, data: { status: 'ok' } }));

const v1 = express.Router();
v1.use('/auth', authRoutes);
v1.use('/users', userRoutes);
// sau này: v1.use('/vet', vetRoutes);
app.use('/v1', v1);

app.use(notFound);
app.use(errorHandler);
app.use('/uploads', express.static(path.join(__dirname, '../uploads')));
process.on('unhandledRejection', (err) => console.error('Unhandled rejection:', err));
process.on('uncaughtException', (err) => console.error('Uncaught exception:', err));

const PORT = process.env.PORT || 3000;
app.listen(PORT, '0.0.0.0', () => console.log(`Server chạy tại cổng ${PORT}`));