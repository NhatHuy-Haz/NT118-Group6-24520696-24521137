const { occursOn } = require('./taskRecurrence');
const keywords = require('../config/chat/chatCategories.json');

const normalize = value => value.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '')
  .replace(/đ/g, 'd').replace(/[^a-z0-9]+/g, ' ').trim();
const escapeRegex = value => value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const rules = Object.entries(keywords).map(([category,list]) => {
  const [words,...phrases] = list.split('|');
  const exact = [...words.split(' ').filter(Boolean), ...phrases.filter(Boolean)]
    .map(word => word.toLowerCase().normalize('NFC'));
  // Strip diacritics only for 4+ char keywords so short Vietnamese words (ăn, dạy, dại) never collide unaccented.
  const folded = [...new Set(exact.filter(word => word.length >= 4).map(normalize).filter(Boolean))];
  return {category, exact, folded};
});
function classify(title) {
  const exact = ' ' + title.toLowerCase().normalize('NFC').replace(/[^\p{L}\p{N}]+/gu,' ') + ' ';
  const folded = ' ' + normalize(title) + ' ';
  return rules.find(rule => rule.exact.some(word=>exact.includes(' '+word+' '))
    || rule.folded.some(word=>folded.includes(' '+word+' ')))?.category || 'other';
}

const { TASK_WINDOW_DAYS, QUERY_TIMEOUT_MS, rowLimits, noteCharacters } = require('../config/chat/chatLimits');
const dateAt = (offset, now = Date.now()) => new Date(now + (7 + 24 * offset) * 3600000).toISOString().slice(0, 10);
const toolWindow = name => {
  if (['get_tasks_by_date', 'get_recent_completions', 'summarize_activities'].includes(name)) {
    return `last 7 days: ${dateAt(1 - TASK_WINDOW_DAYS)} to ${dateAt(0)}`;
  }
  if (name === 'get_vaccinations') return 'all vaccinations recorded in the app';
  if (name === 'get_last_vet_visit') return 'most recent visit recorded in the app';
  if (name === 'get_appointments') return 'upcoming confirmed paid appointments recorded in the app';
  if (name === 'get_pet_profile') return 'current pet profile recorded in the app';
  return `last 7 days: ${dateAt(1 - TASK_WINDOW_DAYS)} to ${dateAt(0)}`;
};
const todaySQL = "(now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date";
const taskWindow = date => date + ' BETWEEN ' + todaySQL + '-' + (TASK_WINDOW_DAYS-1) + ' AND ' + todaySQL;
const active = 'p.user_id=$1 AND p.deleted_at IS NULL AND ($2::text IS NULL OR p.id::text=$2)';
const profileFrom = ' FROM pets p JOIN pet_species s ON s.id=p.species_id WHERE ' + active;
const petAge = `age(${todaySQL},p.date_of_birth)`;
const profileFields = `p.name,s.name AS species,p.breed,p.date_of_birth::text AS date_of_birth,
  extract(year from ${petAge}) AS age_years,
  (extract(year from ${petAge}) * 12 + extract(month from ${petAge})) AS age_months`;
const taskFrom = ' FROM tasks t JOIN task_pets tp ON tp.task_id=t.id JOIN pets p ON p.id=tp.pet_id ';
const completed = taskFrom + ' JOIN task_completions c ON c.task_id=t.id WHERE t.user_id=$1 AND ' + active
  + ' AND ' + taskWindow('c.occurrence_date');

async function live(tool, user, args, pool) {
  const params = [user, args.petId || null];
  let sql;
  switch (tool) {
    case 'roster':
      sql = 'SELECT p.id,count(*) OVER() AS total,' + profileFields + profileFrom + ' ORDER BY p.name,p.id LIMIT ' + rowLimits.roster;
      break;
    case 'get_pet_profile':
      sql = 'SELECT ' + profileFields + ',p.weight_kg,ARRAY(SELECT allergen FROM pet_allergies WHERE pet_id=p.id ORDER BY allergen LIMIT ' + rowLimits.pet_allergies + ') AS allergies' + profileFrom + ' LIMIT ' + rowLimits.get_pet_profile;
      break;
    case 'get_tasks_by_date':
      params.push(args.date || dateAt(0));
      sql = 'SELECT p.name,t.title,left(t.notes,' + noteCharacters + ') AS notes,c.completed_at IS NOT NULL AS done,c.completed_at,$3::date::text AS date' + taskFrom
        + ' LEFT JOIN task_completions c ON c.task_id=t.id AND c.occurrence_date=$3::date WHERE t.user_id=$1 AND ' + active
        + ' AND ' + taskWindow('$3::date')
        + ` AND t.start_date <= $3::date AND (t.repeat_until IS NULL OR t.repeat_until >= $3::date)
            AND ${occursOn('$3::date')}
            ORDER BY t.task_time,t.title,p.name LIMIT ${rowLimits.get_tasks_by_date}`;
      break;
    case 'get_recent_completions': {
      sql = 'SELECT p.name,t.title,left(t.notes,' + noteCharacters + ') AS notes,c.completed_at,c.occurrence_date::text AS date' + completed;
      if (args.category) {
        // Apply the same ordered keyword rules before LIMIT so other activities cannot crowd out a match.
        const accented = 'àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ';
        params.push(accented, normalize(accented));
        const title = "(' ' || regexp_replace(translate(lower(t.title),$3,$4),'[^a-z0-9]+',' ','g') || ' ')";
        const exactTitle = "(' ' || regexp_replace(lower(t.title),'[^[:alnum:]]+',' ','g') || ' ')";
        const clauses = rules.map(({category,exact,folded}) => {
          params.push(' (' + exact.map(escapeRegex).join('|') + ') ', category);
          const exactClause = exactTitle + ' ~ $' + (params.length - 1);
          if (folded.length > 0) {
            params.push(' (' + folded.map(escapeRegex).join('|') + ') ');
            return 'WHEN ' + exactClause + ' OR ' + title + ' ~ $' + params.length + ' THEN $' + (params.length - 1) + '::text';
          }
          return 'WHEN ' + exactClause + ' THEN $' + params.length + '::text';
        });
        params.push(args.category);
        sql += ' AND (CASE ' + clauses.join(' ') + " ELSE 'other' END) IN ('other','grooming?', $" + params.length + ')';
      }
      if (args.title_contains) {
        params.push(args.title_contains);
        sql += ' AND strpos(lower(t.title),lower($' + params.length + ')) > 0';
      }
      sql += ' ORDER BY c.completed_at DESC,t.title,p.name LIMIT ' + rowLimits.get_recent_completions;
      break;
    }
    case 'summarize_activities':
      sql = 'SELECT p.name,t.title,count(*) AS count,min(c.occurrence_date)::text AS first_in_window,max(c.occurrence_date)::text AS last_in_window,'
        + '(max(c.occurrence_date)-min(c.occurrence_date))::numeric/nullif(count(*)-1,0) AS average_gap_days'
        + completed + ' GROUP BY p.id,p.name,t.title ORDER BY max(c.occurrence_date) DESC,t.title LIMIT ' + rowLimits.summarize_activities;
      break;
    case 'get_appointments':
      return require('./appointmentService').appointments(user,args.petId,args.date,pool);
    case 'get_vaccinations': {
      sql = 'SELECT p.name,v.vaccine_name,v.vaccination_date::text,v.next_due_date::text,v.dose_number FROM vaccinations v JOIN pets p ON p.id=v.pet_id WHERE '
        + active + ' ORDER BY v.vaccination_date DESC NULLS LAST,v.id LIMIT ' + rowLimits.get_vaccinations;
      break;
    }
    case 'get_last_vet_visit': {
      const { visitDate } = require('./petVisit');
      sql = `SELECT visit::text AS visit_date, (${todaySQL} - visit) AS days_ago
        FROM (SELECT ${visitDate} AS visit FROM pets WHERE user_id=$1 AND deleted_at IS NULL
          AND id=$2::uuid) dates WHERE visit IS NOT NULL LIMIT 1`;
      break;
    }
    default: throw Error('Unknown lookup');
  }
  return (await pool.query({ text: sql, values: params, query_timeout: QUERY_TIMEOUT_MS })).rows;
}


async function lookup(tool, user, args = {}, pool = require('../config/db')) {
  let petId = null;
  if (args.pet_name) {
    const target = args.pet_name.normalize('NFD').replace(/\p{M}/gu,'').toLowerCase().replace(/\u0111/g,'d');
    const { rows } = await pool.query({
      text: `WITH names AS (
      SELECT p.id,p.name,translate(lower(regexp_replace(normalize(p.name,NFD),'[\u0300-\u036f]','','g')),'\u0111','d') AS normalized
      FROM pets p WHERE p.user_id=$1 AND p.deleted_at IS NULL
    ) SELECT id,name,normalized=$2 AS exact FROM names WHERE starts_with(normalized,$2)
      ORDER BY (normalized=$2) DESC,name,id LIMIT ${rowLimits.pet_lookup}`,
      values: [user, target],
      query_timeout: QUERY_TIMEOUT_MS,
    });
    const matches = rows[0]?.exact ? rows.filter(row=>row.exact) : rows;
    if (matches.length !== 1) {
      return [{resolution: matches.length ? 'ambiguous' : 'no match', candidates: matches.map(row => row.name)}];
    }
    petId = matches[0].id;
  }
  const rows = await live(tool, user, {...args, petId}, pool);
  for (const row of rows) {
    delete row.id;
    if (row.title) row.category = classify(row.title);
  }
  return rows;
}
module.exports = { lookup, classify, dateAt, toolWindow, TASK_WINDOW_DAYS, categories: [...Object.keys(keywords), 'other'] };
