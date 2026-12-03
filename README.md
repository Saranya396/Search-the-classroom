# Smart Classroom Finder

Roomly is a responsive campus room availability app. Students can search without an account. University admins request approval, then manage their own buildings, classrooms, time slots and schedules.

## Repository layout

- frontend/ React 19, Vite, React Router and Axios
- backend/ Java 21, Spring Boot, Spring Data JPA and JDBC, REST API, BCrypt, JWT and Flyway
- PostgreSQL schema is created by Flyway. Production schema changes are versioned; Hibernate schema generation is disabled.

## Core availability rule

A search is scoped to the selected university and time slot. For each classroom, the API checks that date's override first; when none exists it checks the weekday timetable. A room is returned only when the latest applicable record explicitly says available. Missing schedule data is treated as unknown and is never returned as available.

## Run locally

Requirements: Node.js 20+, Java 21, Maven 3.9+, PostgreSQL 15+.

1. Create a PostgreSQL database named smart_classroom.
2. Copy backend/.env.example to backend/.env and set a unique JWT_SECRET (at least 32 bytes). Set DB_URL, DB_USERNAME, and DB_PASSWORD.
3. Start the API from backend/ with mvn spring-boot:run. Flyway applies the schema automatically.
4. Copy frontend/.env.example to frontend/.env, then set VITE_API_BASE_URL=http://localhost:8080/api.
5. From frontend/, run npm install and npm run dev.

The health check is GET /actuator/health.

## API overview

Public: GET /api/universities, GET /api/buildings/public?universityId=…, GET /api/time-slots/public?universityId=…, GET /api/classrooms/search?universityId=…&date=YYYY-MM-DD&timeSlotId=… (optional buildingId).

University admins: POST /api/auth/register, POST /api/auth/login, and authenticated /api/buildings, /api/classrooms, /api/time-slots, /api/schedules/weekly, /api/schedules/overrides.

Platform admin: configure SUPER_ADMIN_BOOTSTRAP_SECRET, then use POST /api/super-admin/bootstrap once with that secret, a name, email and 12+ character password. Sign in at /api/super-admin/login; review registrations at /api/super-admin/pending-registrations, then approve or reject with the matching PUT /api/super-admin/registrations/{id}/approve or reject endpoint. Disable bootstrap by removing the secret after creating the first platform admin.

## Production environment variables

Backend: DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET, FRONTEND_URL, SUPER_ADMIN_BOOTSTRAP_SECRET (only for initial bootstrap), and platform PORT. Use Neon's PostgreSQL connection string with sslmode=require.

Frontend: VITE_API_BASE_URL set to the deployed API base ending in /api.

Never commit .env files or production secrets.

## Deployment

### Neon

Create a PostgreSQL database and copy its connection string, username and password into Render environment variables. Use the pooled connection URL if available and preserve Neon SSL options. The service will run Flyway migrations on startup. Neon currently lists a free plan with 100 projects, 100 CU-hours per project monthly and 1 GB storage per project (up to 20 GB across projects); compute and transfer quotas apply ([Neon free plan update](https://neon.com/blog/how-to-make-the-most-of-neons-free-plan)).

### Render

Create a Docker web service from this repository with root directory backend and Dockerfile backend/Dockerfile, or create the Blueprint from render.yaml. Free web services sleep after 15 minutes idle and can take about a minute to wake ([Render free service limits](https://render.com/docs/free)). Set the backend variables above; use the Render service port supplied as PORT. Set FRONTEND_URL to the Vercel origin. Set health check path to /actuator/health.

### Vercel

Import this repository, set root directory frontend, framework preset to Vite, build command npm run build (output dist). The free Hobby plan is for personal, non-commercial use only; check that this project fits [Vercel's current terms](https://vercel.com/legal/terms). Add VITE_API_BASE_URL with the Render API URL ending in /api. frontend/vercel.json routes SPA paths to index.html.

Pushes to the connected main branch can trigger deployments through each provider's Git integration. Configure frontend/backend root directories so monorepo builds use the intended subprojects.

## First production setup

1. Deploy Neon and set Render database environment values.
2. Deploy the backend and wait for /actuator/health to report UP.
3. Temporarily set the super-admin bootstrap secret, call the bootstrap endpoint once over HTTPS, then remove that secret from Render.
4. Deploy Vercel with the API URL and configure Render CORS FRONTEND_URL to the Vercel origin.
5. Register a university, approve it through /super-admin, then add buildings, classrooms, time slots and schedule data before students search.

## Troubleshooting

- No available classrooms: add a weekly entry or date override marked available; missing schedule rows correctly remain unknown.
- Login says pending: a platform admin must approve the university.
- CORS errors: ensure FRONTEND_URL exactly matches the deployed frontend origin, with no route suffix.
- Flyway or database connection errors: check the JDBC URL, credentials, SSL query parameters, and that the database allows connections.
- Frontend API errors: confirm VITE_API_BASE_URL ends with /api and redeploy after changing it.
