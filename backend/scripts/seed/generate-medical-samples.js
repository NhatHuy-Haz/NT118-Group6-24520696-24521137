const fs = require('fs');
const path = require('path');

const outDir = path.join(__dirname, '..', '..', 'uploads', 'medical');
fs.mkdirSync(outDir, { recursive: true });

function pdf(lines) {
    const content = lines.map((line, i) => {
        const y = 760 - i * 16;
        const safe = String(line).replace(/\\/g, '\\\\').replace(/\(/g, '\\(').replace(/\)/g, '\\)');
        return `BT /F1 11 Tf 50 ${y} Td (${safe}) Tj ET`;
    }).join('\n');
    const objects = [];
    objects.push('1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj');
    objects.push('2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj');
    objects.push('3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj');
    objects.push('4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj');
    objects.push(`5 0 obj\n<< /Length ${Buffer.byteLength(content, 'latin1')} >>\nstream\n${content}\nendstream\nendobj`);
    let pdf = '%PDF-1.4\n';
    const offsets = [0];
    for (const obj of objects) {
        offsets.push(Buffer.byteLength(pdf, 'latin1'));
        pdf += obj + '\n';
    }
    const xrefOffset = Buffer.byteLength(pdf, 'latin1');
    pdf += `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
    for (let i = 1; i <= objects.length; i++) {
        pdf += `${String(offsets[i]).padStart(10, '0')} 00000 n \n`;
    }
    pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`;
    return pdf;
}

const cbc = [
    'PETTIE VETERINARY CLINIC - LABORATORY REPORT',
    '',
    'Pet: Jiufen (Cat)            Owner: Current User',
    'Date: 2026-10-20            Sample: Whole Blood',
    '',
    'COMPLETE BLOOD COUNT (CBC) - FOLLOW UP',
    '----------------------------------------',
    'WBC        12.4 x10^9/L     (ref 5.5-19.5)   Normal',
    'RBC         7.8 x10^12/L    (ref 5.0-10.0)   Normal',
    'HGB        13.2 g/dL        (ref 8.0-15.0)   Normal',
    'HCT        38.5 %           (ref 24-45)      Normal',
    'PLT       285  x10^9/L     (ref 150-450)    Normal',
    '',
    'Interpretation: Values within normal limits. Mild dehydration resolved.',
    'No signs of infection. Continue bland diet and monitor.',
    '',
    'Reviewed by: Dr. Maya Chen, DVM'
];
fs.writeFileSync(path.join(outDir, 'Jiufen_CBC_Followup.pdf'), pdf(cbc), 'latin1');

const rx = [
    'PETTIE VETERINARY CLINIC - PRESCRIPTION',
    '',
    'Pet: Jiufen (Cat)            Date: 2026-10-28',
    'Diagnosis: Acute gastroenteritis secondary to dietary indiscretion',
    '',
    'MEDICATIONS',
    '-----------',
    '1. Metronidazole 50mg - 1 tablet every 12 hours for 5 days',
    '2. Probiotic paste - 1ml orally once daily for 7 days',
    '3. Bland diet (boiled chicken + rice) for 5 days',
    '',
    'Instructions: Give with food. Complete full course. Recheck if vomiting persists.',
    '',
    'Prescribed by: Dr. Maya Chen, DVM'
];
fs.writeFileSync(path.join(outDir, 'Jiufen_Prescription.pdf'), pdf(rx), 'latin1');

console.log('Generated PDFs in', outDir);
console.log(fs.readdirSync(outDir));
