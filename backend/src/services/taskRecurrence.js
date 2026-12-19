// Both arguments in the generated predicate are internal SQL expressions.
exports.occursOn = date => `(t.repeat_type='daily'
  OR (t.repeat_type='once' AND t.start_date=${date})
  OR (t.repeat_type='weekly' AND (${date}-t.start_date)%7=0)
  OR (t.repeat_type::text='monthly' AND extract(day from t.start_date)=extract(day from ${date})))`;
