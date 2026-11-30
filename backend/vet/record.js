const element = id => document.getElementById(id);
const endpoint = '/v1/vet/records/' + encodeURIComponent(decodeURIComponent(location.hash.slice(1)));
let token;
async function request(url, body) {
  const response = await fetch(url, {
    method: body ? 'POST' : 'GET',
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
    body: body && JSON.stringify(body)
  });
  const json = await response.json();
  if (!response.ok) throw Error(json.error?.message || json.message || 'Request failed');
  return json.data;
}
async function refresh() {
  const pet = await request(endpoint);
  element('pet').textContent = pet.name + ' (' + pet.health_id + ')';
  const lines = ['Owner: ' + pet.owner, [pet.breed, pet.gender, pet.date_of_birth].filter(Boolean).join(' / '),
    'Health history', ...(pet.history || []).map(r => [r.date, r.treatment, r.notes].filter(Boolean).join(' - ')),
    'Vaccinations', ...(pet.vaccinations || []).map(v => [v.date, v.vaccine, v.status, v.due].filter(Boolean).join(' - '))];
  element('history').replaceChildren(...lines.map(line => {
    const paragraph = document.createElement('p');
    paragraph.textContent = line;
    return paragraph;
  }));
  element('record').hidden = false;
}
for (const id of ['login', 'entry']) {
  element(id).onsubmit = async event => {
    event.preventDefault();
    const form = event.target;
    const button = form.querySelector('button');
    button.disabled = true;
    const body = Object.fromEntries(new FormData(form));
    try {
      if (id === 'login') {
        token = (await request('/v1/auth/login', body)).token;
        await refresh();
        form.hidden = true;
      } else {
        await request(endpoint, body);
        await refresh();
      }
      form.reset();
      element('status').textContent = id === 'entry' ? 'Entry saved' : '';
    } catch (error) {
      element('status').textContent = error.message;
    } finally {
      button.disabled = false;
    }
  };
}
