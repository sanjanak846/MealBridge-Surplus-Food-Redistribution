# MealBridge: Surplus Food Redistribution Platform

MealBridge is a web platform that connects surplus-food donors (hotels, caterers, hostels) with NGOs and volunteers, managed by an admin. Donors post food, NGOs find the nearest donation using browser geolocation, and volunteers deliver it before it expires. An **AI image check** (Google Gemini) fills in donation details from a photo, and two scoring features rank food for NGOs.

Built as a Software Engineering course project with Spring Boot, MySQL (or H2) and a Bootstrap frontend.

---

## Screenshots

### 1. AI image check: photo in, food details out
The donor picks a food photo and the AI suggests the name and type.

![AI Suggestion](https://raw.githubusercontent.com/sanjanak846/MealBridge-Surplus-Food-Redistribution/main/screenshots/01-ai-suggestion.png)

### 2. Donation posted
The completed form and the donation listed under **My donations**.

![Donation Posted](https://raw.githubusercontent.com/sanjanak846/MealBridge-Surplus-Food-Redistribution/main/screenshots/02-donation-posted.png)

### 3. NGO view with the AI photo note
The NGO sees the donation card with the saved **AI photo note**.

![NGO AI Note](https://raw.githubusercontent.com/sanjanak846/MealBridge-Surplus-Food-Redistribution/main/screenshots/03-ngo-ai-note.png)

### 4. Non-food photo warning
If the photo may not be food, the donor sees an amber warning.

![Non Food Warning](https://raw.githubusercontent.com/sanjanak846/MealBridge-Surplus-Food-Redistribution/main/screenshots/04-non-food-warning.png)

### 5. NGO nearby food: match score and expiry risk
Each card shows distance, a 0 to 100 match score and a Low, Medium or High risk badge.

![NGO Match Score](https://raw.githubusercontent.com/sanjanak846/MealBridge-Surplus-Food-Redistribution/main/screenshots/06-ngo-match-score.png)

---

## Features

| Role | What they can do |
| --- | --- |
| **Donor** | Post surplus food with a photo, quantity, type, expiry and location. See expiry risk while posting. Approve or reject NGO requests. |
| **NGO** | Detect their location, browse nearby food sorted by match score, distance or expiry, request pickup, cancel, and confirm receipt. |
| **Volunteer** | See assigned pickups, open map links, mark picked up and delivered. |
| **Admin** | View live stats, assign volunteers to approved requests, view all donations and requests, and enable or disable users. |

Other details: expiry scheduler (marks unclaimed food as expired every minute), live impact stats (meals saved, estimated waste reduced), and XSS-safe rendering.

---

## AI features

| # | Feature | Where | How it works | Type |
| --- | --- | --- | --- | --- |
| 1 | **Image check** | Donor form | Sends the photo to the Gemini vision model, which returns whether it is food, a food name, a food type and a short note. The form fills in automatically. | Real AI (Google Gemini) |
| 2 | **Match score (0 to 100)** | NGO nearby list | `0.5 x closeness + 0.3 x urgency + 0.2 x quantity fit`. Food that cannot arrive before expiry scores 0. | Rule-based scoring |
| 3 | **Expiry risk** | Donor form and NGO list | Delivery time = 45 min handling + distance at 30 km/h, compared with the time left. A larger margin is required for cooked food. | Rule-based estimate |

Features 2 and 3 are explainable weighted rules, **not machine learning**.

### How the image check works

```
Donor page --> POST /api/ai/analyze-image --> ImageCheckService --> Gemini API
     ^                                                                  |
     +---------------- form auto-filled <---- JSON reply <--------------+
                         (on any failure: aiUsed = false, manual entry)
```

- `AiController` accepts the upload (Donor only, max 5 MB, JPG/PNG/WEBP/GIF).
- `ImageCheckService` Base64-encodes the image and sends it with a prompt that asks for **only** a JSON object: `{isFood, foodName, foodType, note}`.
- `parseAnswer()` extracts the JSON, even if the model wraps it in code fences.
- If there is no key, the call fails or the reply is unreadable, the service returns `aiUsed = false` and the donor types the details by hand, so posting never breaks.
- The AI note is saved with the donation and shown to NGOs.

> A photo cannot prove that food is safe to eat. The AI only assists the donor, and NGOs must inspect food at pickup.

---

## Tech stack

| Layer | Technology |
| --- | --- |
| Backend | Java 17 or 21, Spring Boot 3.3.5 (Web, Data JPA) |
| Database | MySQL 8 (main) or H2 (quick start) |
| Frontend | HTML, JavaScript, Bootstrap 5 |
| Auth | Session cookies, BCrypt password hashing |
| Location | Browser Geolocation API, Haversine distance |
| AI | Google Gemini API (image check) |
| Build | Apache Maven 3.9 |
| Tests | JUnit 5 |

---

## Getting started

### Prerequisites
- JDK 17 or 21 (`java -version`)
- Maven 3.9+ (`mvn -v`)
- MySQL 8 (optional: only for MySQL mode)
- Chrome, opened at **http://localhost:8080** (location only works on `localhost` or HTTPS)

### 1. Clone

```bash
git clone https://github.com/sanjanak846/mealbridge.git
cd mealbridge
```

### 2. Run (quick mode with H2, no MySQL needed)

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

H2 runs in file mode, so data is saved in a local `data/` folder (not committed to Git). Delete that folder to reset everything.

If port 8080 is busy:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2 -Dspring-boot.run.arguments=--server.port=8081
```

On Windows PowerShell, keep the quotes around each `-D` argument.

### 3. Run with MySQL

1. Create the database: `CREATE DATABASE mealbridge_db;`
2. Set `spring.datasource.password` in `src/main/resources/application.properties`.
3. Run `mvn spring-boot:run`. Tables are created automatically.

### 4. Turn on the AI image check (optional)

Get a free key at <https://aistudio.google.com/apikey>, then set it in the same terminal before starting the app:

```bash
# Windows PowerShell
$env:MEALBRIDGE_AI_KEY="your-key-here"

# Windows cmd
set MEALBRIDGE_AI_KEY=your-key-here

# Mac / Linux
export MEALBRIDGE_AI_KEY=your-key-here
```

The provider and model are set in `application.properties`:

```properties
mealbridge.ai.provider=gemini
mealbridge.ai.model=gemini-3.5-flash
mealbridge.ai.api-key=${MEALBRIDGE_AI_KEY:}
```

Never commit your key. Without a key, everything else works and donors fill in the form by hand. If a model name is rejected, pick a current Flash model from Google AI Studio.

---

## Demo

**Admin login** (created on first start): `admin@mealbridge.com` / `Admin@123`. Change this before showing it to anyone.

Register a Donor, an NGO and a Volunteer (click **Detect my location** and allow it). Use four browser windows, one per role.

| Role | Name | Email | Password |
| --- | --- | --- | --- |
| Donor | Hotel Annapoorna | hotel@test.com | Hotel@123 |
| NGO | Hope Foundation | ngo1@test.com | Ngo@1234 |
| Volunteer | Ravi Kumar | vol1@test.com | Vol@1111 |

**Flow:**
1. Donor uploads a food photo, checks the AI suggestion, and posts the donation.
2. NGO opens **Nearby food**, sees distance, match score and risk, and clicks **Request pickup**.
3. Donor approves the request.
4. Admin assigns a volunteer.
5. Volunteer marks **Picked up**, then **Delivered**.
6. NGO clicks **Confirm food received**. Admin stats update.

---

## Status flow

- **Donation:** AVAILABLE, REQUESTED, APPROVED, PICKED_UP, DELIVERED, COMPLETED (or EXPIRED)
- **Request:** PENDING, then APPROVED, REJECTED or CANCELLED
- **Delivery:** ASSIGNED, PICKED_UP, DELIVERED

---

## API summary

| Area | Endpoints |
| --- | --- |
| Auth | `POST /api/auth/register`, `login`, `logout`, `GET /api/auth/me`, `PUT /api/auth/location` |
| Donations | `POST /api/donations`, `GET /api/donations/mine`, `PUT` and `DELETE /api/donations/{id}`, `GET /api/donations/nearby` |
| AI | `POST /api/ai/analyze-image`, `GET /api/ai/risk` |
| Requests | `POST /api/requests`, `GET /api/requests/mine`, `GET /api/requests/incoming`, `PUT /api/requests/{id}/approve`, `reject`, `cancel` |
| Deliveries | `GET /api/deliveries/mine`, `PUT /api/deliveries/{id}/pickup`, `deliver`, `confirm` |
| Admin | `GET /api/admin/assignments/pending`, `volunteers`, `users`, `donations`, `requests`; `POST /api/admin/assign`; `PUT /api/admin/users/{id}/active` |
| Stats | `GET /api/stats` |

---

## Project structure

```
src/main/java/com/mealbridge
  model/        Entities (users, donations, ngo_requests, volunteers, deliveries) and enums
  repo/         Spring Data JPA repositories
  ai/           ImageCheckService, MatchScoreService, ExpiryRiskService
  controller/   Auth, Donation, Request, Delivery, Admin, Stats and AI controllers
  config/       Admin seeder, expiry scheduler, error handler, upload folder
  util/         GeoUtils (Haversine distance)
src/main/resources/static     donor.html, ngo.html, volunteer.html, admin.html, index.html, js/, css/
src/test/java                 JUnit tests for AI scoring, parsing and distance
```

---

## Testing

```bash
mvn test
```

Covers the match score, expiry risk, image-reply parsing and distance formula. Manual test cases for the Post Food Donation module and the AI image check are documented in the project report.

---

## Limitations

- The image check needs internet access and an API key. The free tier can be busy or rate-limited (HTTP 503 or 429), in which case the app falls back to manual entry.
- The model can misjudge a photo, so the donor reviews the suggestion.
- The match score and expiry risk are heuristics, not machine learning.
- There is no CSRF protection or rate limiting, which is acceptable for a course project but not for production.
- Times are stored without a timezone; the server uses **Asia/Kolkata** by default (`-Dmealbridge.tz=...` to change).

---

## Team

Software Engineering course project by **Sanjana** and **[teammate name]**.
