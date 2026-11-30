require('dotenv').config();
const jwt = require('jsonwebtoken');
const userId = process.argv[2];
if (!userId) { console.error('Usage: node gen-token.js <userId>'); process.exit(1); }
const token = jwt.sign({ sub: userId }, process.env.JWT_SECRET, { expiresIn: '30d' });
console.log(token);
