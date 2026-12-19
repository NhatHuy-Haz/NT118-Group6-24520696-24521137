# PETTIE Web Admin

Static admin dashboard for the PETTIE clinic management system. It is served by the
backend under the `/admin` path (see `backend/server.js`).

## Pages

| Page | Purpose |
| --- | --- |
| `index.html` | Dashboard overview |
| `appointments.html` | Appointment list and status handling |
| `clinic-settings.html` | Clinic profile, hours and services |
| `medical-records.html` | Medical record list |
| `medical-record-detail.html` | Medical record detail |
| `medical-record-edit.html` | Medical record editing |
| `services.html` | Clinic service management |
| `login.html` | Admin sign-in |
| `register.html` | Admin registration |
| `forgot-password.html` | Password reset request |

## Structure

```text
web_admin/
|-- *.html            Application pages
|-- css/              Compiled dashboard styles
|-- js/               Application scripts (admin-auth.js) and theme runtime
|   `-- demo/         Dashboard chart helpers used by index.html
|-- img/              Brand and profile images
|-- scss/             Theme source (build-time only, not loaded by the browser)
|-- vendor/           Third-party libraries (Bootstrap, jQuery, Chart.js, Font Awesome)
|-- gulpfile.js       Theme asset build
`-- README.md
```

## Running

The admin pages are plain static files. Start the backend and open
`http://localhost:3000/admin/`, or serve this directory with any static file server.

> The theme scaffolding (`scss/`, `gulpfile.js`, `.browserslistrc`, `package.json`) is
> only needed to rebuild `css/`; it is not required at runtime.
