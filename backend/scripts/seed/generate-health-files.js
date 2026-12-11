/**
 * Generate the 12 physical attachment files referenced by the `attachments` table.
 * - PDF files are produced with a tiny, valid PDF writer (no external deps).
 * - JPG files are produced with Windows System.Drawing (GDI+) so they contain
 *   readable, attachment-specific content.
 *
 * Usage: node scripts/generate-health-files.js
 */

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const HEALTH_DIR = path.join(__dirname, '..', '..', 'uploads', 'health');
const JPG_SCRIPT = path.join(__dirname, 'generate-health-jpg.ps1');

const escapePdfText = (value) =>
  String(value).replace(/\\/g, '\\\\').replace(/\(/g, '\\(').replace(/\)/g, '\\)');

function makePdf(title, subtitle, lines) {
  const content =
    'BT\n' +
    '/F1 20 Tf\n' +
    '72 740 Td\n' +
    `(${escapePdfText(title)}) Tj\n` +
    '/F1 12 Tf\n' +
    `0 -24 Td\n(${escapePdfText(subtitle)}) Tj\n` +
    lines.map((line) => `0 -22 Td\n(${escapePdfText(line)}) Tj\n`).join('') +
    'ET\n';

  const objects = {
    1: '<< /Type /Catalog /Pages 2 0 R >>',
    2: '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    3: '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
    4: '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
    5: `<< /Length ${Buffer.byteLength(content, 'ascii')} >>\nstream\n${content}endstream`,
  };

  let pdf = '%PDF-1.4\n';
  const offsets = [0];
  for (let i = 1; i <= 5; i += 1) {
    offsets[i] = Buffer.byteLength(pdf, 'ascii');
    pdf += `${i} 0 obj\n${objects[i]}\nendobj\n`;
  }
  const xrefOffset = Buffer.byteLength(pdf, 'ascii');
  pdf += 'xref\n0 6\n0000000000 65535 f \n';
  for (let i = 1; i <= 5; i += 1) {
    pdf += `${String(offsets[i]).padStart(10, '0')} 00000 n \n`;
  }
  pdf += `trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`;
  return Buffer.from(pdf, 'ascii');
}

const PDF_FILES = [
  {
    name: 'buddy-cbc-results.pdf',
    title: 'Complete Blood Count (CBC)',
    subtitle: 'Patient: Buddy - Corgi - Test date: 12 days ago',
    lines: [
      'WBC ............ 9.2 x10^9/L   (reference 6.0 - 17.0)',
      'RBC ............ 7.1 x10^12/L  (reference 5.5 - 8.5)',
      'Hemoglobin ..... 15.4 g/dL     (reference 12.0 - 18.0)',
      'Platelets ...... 310 x10^9/L   (reference 200 - 500)',
      '',
      'Result: All values within the normal reference range.',
    ],
  },
  {
    name: 'buddy-biochemistry.pdf',
    title: 'Biochemistry Panel',
    subtitle: 'Patient: Buddy - Corgi - Test date: 30 days ago',
    lines: [
      'ALT ............ 45 U/L    (reference 10 - 100)',
      'AST ............ 28 U/L    (reference 10 - 50)',
      'BUN ............ 18 mg/dL  (reference 7 - 27)',
      'Creatinine ..... 1.1 mg/dL (reference 0.5 - 1.8)',
      '',
      'Result: Liver and kidney values are normal.',
    ],
  },
  {
    name: 'whisker-felv-test.pdf',
    title: 'Feline Leukemia Virus (FeLV) Test',
    subtitle: 'Patient: Whisker - Munchkin - Test date: 14 days ago',
    lines: [
      'Sample ......... Whole blood / serum',
      'Method ......... Rapid immunochromatographic test',
      'FeLV antigen ... Negative',
      'FIV antibody ... Negative',
      '',
      'Result: Negative for Feline Leukemia Virus.',
    ],
  },
  {
    name: 'whisker-urinalysis.pdf',
    title: 'Urinalysis',
    subtitle: 'Patient: Whisker - Munchkin - Test date: 45 days ago',
    lines: [
      'Color .......... Pale yellow',
      'Specific gravity 1.045  (reference 1.015 - 1.060)',
      'pH ............. 6.5      (reference 5.5 - 7.5)',
      'Protein ........ Negative',
      'Glucose ........ Negative',
      '',
      'Result: Specific gravity and pH are within normal limits.',
    ],
  },
  {
    name: 'buddy-prescription.pdf',
    title: 'Prescription - Amoxicillin',
    subtitle: 'Patient: Buddy - Corgi - Prescribed by Dr. Sophie Nguyen',
    lines: [
      'Medication ..... Amoxicillin 250 mg',
      'Dosage ......... 1 tablet twice daily',
      'Duration ....... 7 days',
      'Instructions ... Give with food. Complete the full course.',
      '',
      'Diagnosis: Mild bacterial skin infection.',
    ],
  },
  {
    name: 'buddy-followup-prescription.pdf',
    title: 'Prescription - Omega-3 Fish Oil',
    subtitle: 'Patient: Buddy - Corgi - Prescribed by Dr. Michael Tran',
    lines: [
      'Medication ..... Omega-3 Fish Oil 500 mg',
      'Dosage ......... 1 capsule once daily',
      'Duration ....... 30 days',
      'Instructions ... Mix with the regular meal.',
      '',
      'Diagnosis: Seasonal allergic dermatitis.',
    ],
  },
  {
    name: 'buddy-pain-relief-prescription.pdf',
    title: 'Prescription - Carprofen',
    subtitle: 'Patient: Buddy - Corgi - Prescribed by Dr. Emily Pham',
    lines: [
      'Medication ..... Carprofen 75 mg',
      'Dosage ......... 1 tablet once daily',
      'Duration ....... 14 days',
      'Instructions ... Give after food. Monitor appetite.',
      '',
      'Diagnosis: Age-related joint stiffness.',
    ],
  },
  {
    name: 'whisker-prescription.pdf',
    title: 'Prescription - Metronidazole',
    subtitle: 'Patient: Whisker - Munchkin - Prescribed by Dr. Laura Nguyen',
    lines: [
      'Medication ..... Metronidazole 125 mg',
      'Dosage ......... 1 tablet twice daily',
      'Duration ....... 5 days',
      'Instructions ... Give with food.',
      '',
      'Diagnosis: Mild gastrointestinal upset.',
    ],
  },
  {
    name: 'whisker-dental-prescription.pdf',
    title: 'Prescription - Dental Care Tablets',
    subtitle: 'Patient: Whisker - Munchkin - Prescribed by Dr. Daniel Vo',
    lines: [
      'Medication ..... Dental Care Tablets',
      'Dosage ......... 1 tablet once daily',
      'Duration ....... 30 days',
      'Instructions ... Offer as a treat after brushing.',
      '',
      'Diagnosis: Mild dental tartar accumulation.',
    ],
  },
  {
    name: 'buddy-diagnosis-summary.pdf',
    title: 'Diagnosis Summary',
    subtitle: 'Patient: Buddy - Corgi - Finalized by Dr. Sophie Nguyen',
    lines: [
      'Diagnosis ...... Mild bacterial skin infection',
      'Location ....... Dorsal area',
      'Notes .......... Lesion localized to the dorsal area; full recovery expected.',
      'Treatment ...... Oral antibiotics for 7 days and daily wound cleaning.',
      '',
      'Follow-up: Review in 7 days or sooner if the lesion worsens.',
    ],
  },
];

const JPG_FILES = [
  {
    name: 'buddy-skin-cytology.jpg',
    title: 'Skin Cytology',
    subtitle: 'Patient: Buddy - Corgi - Test date: 12 days ago',
    body: 'Microscopy: small number of cocci.\nNo signs of fungal infection.\nDiagnosis: mild bacterial skin infection.',
  },
  {
    name: 'buddy-radiography.jpg',
    title: 'Digital Radiography',
    subtitle: 'Patient: Buddy - Corgi - Test date: 55 days ago',
    body: 'Thorax and hind limbs: no fractures.\nMild age-related joint changes observed.\nDiagnosis: age-related joint stiffness.',
  },
];

function writePdf(file, spec) {
  fs.writeFileSync(file, makePdf(spec.title, spec.subtitle, spec.lines));
}

function writeJpg(file, spec) {
  execFileSync(
    'powershell.exe',
    [
      '-NoProfile',
      '-ExecutionPolicy',
      'Bypass',
      '-File',
      JPG_SCRIPT,
      '-Out',
      file,
      '-Title',
      spec.title,
      '-Subtitle',
      spec.subtitle,
      '-Body',
      spec.body,
    ],
    { stdio: 'pipe' }
  );
}

function verifyFile(file, expectedType) {
  const buf = fs.readFileSync(file);
  if (expectedType === 'pdf') {
    if (buf.slice(0, 5).toString('ascii') !== '%PDF-') {
      throw new Error(`${path.basename(file)} is not a valid PDF`);
    }
    if (!buf.toString('ascii').includes('%%EOF')) {
      throw new Error(`${path.basename(file)} is missing %%EOF`);
    }
  } else {
    if (buf[0] !== 0xff || buf[1] !== 0xd8) {
      throw new Error(`${path.basename(file)} is not a valid JPEG (missing SOI)`);
    }
    if (buf[buf.length - 2] !== 0xff || buf[buf.length - 1] !== 0xd9) {
      throw new Error(`${path.basename(file)} is not a valid JPEG (missing EOI)`);
    }
  }
  return buf.length;
}

function generateHealthFiles() {
  fs.mkdirSync(HEALTH_DIR, { recursive: true });

  const report = [];
  for (const spec of PDF_FILES) {
    const file = path.join(HEALTH_DIR, spec.name);
    writePdf(file, spec);
    report.push({ file: spec.name, type: 'pdf', bytes: verifyFile(file, 'pdf') });
  }
  for (const spec of JPG_FILES) {
    const file = path.join(HEALTH_DIR, spec.name);
    writeJpg(file, spec);
    report.push({ file: spec.name, type: 'jpg', bytes: verifyFile(file, 'jpg') });
  }

  // Remove stale files that are not referenced by the attachments seed.
  const expected = new Set([...PDF_FILES, ...JPG_FILES].map((s) => s.name));
  for (const entry of fs.readdirSync(HEALTH_DIR)) {
    if (!expected.has(entry)) {
      fs.unlinkSync(path.join(HEALTH_DIR, entry));
      report.push({ file: entry, type: 'removed', bytes: 0 });
    }
  }

  return report;
}

if (require.main === module) {
  const report = generateHealthFiles();
  console.log(`[FILES] Generated ${report.filter((r) => r.type !== 'removed').length} health attachment files in ${HEALTH_DIR}`);
  for (const row of report) {
    console.log(`  - ${row.file} (${row.type}, ${row.bytes} bytes)`);
  }
}

module.exports = { generateHealthFiles, HEALTH_DIR, PDF_FILES, JPG_FILES };
