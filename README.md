# AniketFitness

Personal training, workout tracking, body progress, attendance, and membership management platform built with **Spring Boot 4.2.0**, **Java 21**, **Thymeleaf**, and **MySQL 8.0**.

## Key Features

- **Minimalist UI & Local-First Performance**
  - Warm Ivory (`#F4F1EA`), Neutral Matte Charcoal (`#1C1E21`), and Matte Gold (`#BA9A5E`) design system with **Light Mode** as the default and an optimized neutral Dark Mode.
  - 100% local CSS and JS assets ([app.css](aniketfitness/src/main/resources/static/css/app.css), [utilities.css](aniketfitness/src/main/resources/static/css/utilities.css), [lucide.min.js](aniketfitness/src/main/resources/static/js/vendor/lucide.min.js), [chart.umd.min.js](aniketfitness/src/main/resources/static/js/vendor/chart.umd.min.js)) — zero external CDN or font latency.
- **Unified Authentication**
  - Minimalist landing page ([index.html](aniketfitness/src/main/resources/templates/index.html)) with unified **Login** and **Create account** flows designed for role-based routing (`CLIENT`, `TRAINER`, `ADMIN`) and 2-step OTP onboarding.
- **Membership Activation & Renewal**
  - Client profile ([profile.html](aniketfitness/src/main/resources/templates/client/profile.html)) displays active **Membership Activation** status, remaining days, and last payment date.
  - **Renew** modal shows the **₹499 / 30 Days** renewal summary and a **Pay Now** action revealing icon-only UPI app launchers (PhonePe, Google Pay, Paytm, UPI) pre-filled for `7410173005@kotakbank` with `am=499&cu=INR`.
- **Client & Trainer Workspaces**
  - **Client**: Dashboard, workout sessions & set logging, exercise history, body progress & measurements, attendance, 24h shared form videos, and notifications.
  - **Trainer**: Dashboard, client directory, exercise library, workout builder & schedules, daily attendance, analytics, and video sharing.

## Database Setup (MySQL 8.0)

Run the schema script to create the `aniket` database and all 16 tables (including BCrypt `password_hash` support, memberships, UPI payments, workouts, set logs, measurements, attendance, shared videos, and notifications):

```sql
SOURCE aniketfitness/src/main/resources/schema/mysql.sql;
```

## Running & Testing

```powershell
cd aniketfitness
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The application runs on `http://localhost:6060` (configured in [application.properties](aniketfitness/src/main/resources/application.properties)).
