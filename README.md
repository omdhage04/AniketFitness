# ANIKETFITNESS
## Complete Software Development Blueprint & Master README

**Project Type:** Fitness Management Platform  
**Product:** AniketFitness  
**Architecture:** Responsive Web Application + Progressive Web App (PWA) + Android TWA  
**Development Approach:** Modular, API-driven architecture  
**Primary Users:** Fitness Trainer and Clients  
**Target Platform:** Desktop, Android Mobile, iOS Browser  
**Backend:** Java Spring Boot  
**Database:** MySQL  
**Frontend:** HTML5, CSS3, Bootstrap 5.3, JavaScript

---

# 1. PROJECT OVERVIEW

## 1.1 Introduction

AniketFitness is a complete Personal Training and Fitness Management Platform designed to help fitness trainers manage clients, create workout plans, schedule training sessions, monitor fitness progress, track strength improvements, manage attendance and share exercise demonstration videos.

The application will provide two primary interfaces:

1. **Trainer Dashboard:** A desktop-friendly management interface where the trainer can manage clients, create workout plans, monitor performance, schedule sessions and manage fitness content.
2. **Client Dashboard:** A mobile-first interface where clients can view workout schedules, perform exercises, record performance, upload fitness progress and receive notifications.

The application will be developed as a responsive web application.

It will also support PWA installation, allowing clients to install it on their mobile phones without downloading a separate native application.

In a future phase, the same application will be packaged as an Android application using Trusted Web Activity (TWA) and published through Google Play Store, subject to Google Play policies.

## 1.2 Main Objectives

- Provide a centralized fitness management platform.
- Reduce the trainer's manual administrative work.
- Create workout plans for multiple clients simultaneously.
- Schedule workouts for an entire week in advance.
- Automatically unlock workouts according to scheduled dates.
- Track body measurements and fitness improvements.
- Track exercise performance, weight, repetitions and training volume.
- Monitor client attendance confirmations.
- Provide automatic workout reminders.
- Maintain an exercise demonstration video library.
- Provide a professional and easy-to-use mobile experience.

## 1.3 User Roles

### Trainer
The trainer has access to:

- Trainer dashboard.
- Client management.
- Workout creation.
- Exercise library.
- Workout scheduling.
- Fitness progress monitoring.
- Workout performance analytics.
- Video library.
- Attendance management.
- Notifications.
- Client reports.

### Client
The client has access to:

- Personal dashboard.
- Assigned workout schedules.
- Daily workout sessions.
- Exercise performance entry.
- Previous workout history.
- Fitness progress.
- Body measurements.
- Progress photographs.
- Health reports.
- Shared exercise videos.
- Workout reminders.
- Attendance confirmation.

### Administrator (Optional Future Role)

An administrator can manage trainer accounts, application settings, subscription plans and system-level configurations.

For the initial release, the application can operate with one trainer account and multiple client accounts.

---

# 2. TECHNOLOGY STACK

## 2.1 Frontend Technologies

| Technology | Purpose |
|---|---|
| HTML5 | Application structure |
| CSS3 | Custom styling |
| Bootstrap 5.3 | Responsive UI framework |
| JavaScript ES6+ | Frontend functionality |
| Bootstrap Icons | UI icons |
| Chart.js | Progress graphs and analytics |
| Fetch API | Backend communication |
| PWA | Installable web application |

### Frontend Design Requirements

- Mobile-first responsive design.
- Professional fitness application appearance.
- Clean dashboard.
- Consistent navigation.
- Reusable UI components.
- Loading indicators.
- Form validation.
- Confirmation dialogs.
- Success and error notifications.
- Empty-state screens.
- Responsive tables.
- Accessible form controls.

Suggested visual theme:

- Primary: Deep Navy Blue.
- Secondary: Midnight Black.
- Background: Light Grey / White.
- Accent: Green for progress and success.
- Text: Dark Graphite.

The interface should look professional rather than overly decorative.

## 2.2 Backend Technologies

| Technology | Purpose |
|---|---|
| Java 21 LTS | Backend programming |
| Spring Boot 3.x | Application framework |
| Spring Web | REST APIs |
| Spring Security | Authentication and authorization |
| Spring Data JPA | Database operations |
| Hibernate | ORM |
| MySQL | Relational database |
| Jakarta Validation | Input validation |
| Maven | Dependency management |
| Jackson | JSON processing |

Use a supported Spring Boot release compatible with Java 21 and pin the selected version in `pom.xml`.

### Backend Architecture

Use a layered architecture:

Controller → Service → Repository → Database

Responsibilities:

- Controller: Handle HTTP requests and responses.
- Service: Business logic and validation.
- Repository: Database operations.
- Entity: Database mapping.
- DTO: Request and response objects.
- Security: Authentication and authorization.
- Exception: Centralized exception handling.

Business logic must never be placed directly inside JSP pages or frontend JavaScript.

## 2.3 Database

**Database:** MySQL 8.x

Database name:

`aniketfitness`

Requirements:

- Proper primary keys.
- Foreign key relationships.
- Unique constraints.
- Indexes for frequently searched fields.
- Created and updated timestamps.
- Transaction management.
- Persistent data storage.
- Database backups.

Use Flyway for database schema migrations.

## 2.4 Additional Services

| Service | Purpose |
|---|---|
| Firebase Cloud Messaging | Push notifications |
| Cloudinary / S3-compatible storage | Images and reports |
| YouTube Embed | Initial exercise video playback |
| Chart.js | Analytics |
| Bubblewrap | Android TWA packaging |
| VPS / Cloud Hosting | Production deployment |
| Nginx | Reverse proxy and HTTPS |
| Let's Encrypt | SSL certificate |

Important: YouTube embedding is suitable for demonstration videos that can be publicly or unlistedly accessed. It does not provide private per-client video access or guaranteed download prevention. If strict 24-hour access and restricted distribution are required, use controlled video hosting with signed playback URLs and expiry enforcement.

---

# 3. SYSTEM ARCHITECTURE

## 3.1 Overall Architecture

The application should follow this architecture:

```text
                 USERS
                   |
        +----------+----------+
        |                     |
   TRAINER                 CLIENT
   Desktop                 Mobile
        |                     |
        +----------+----------+
                   |
             FRONTEND
        HTML / CSS / Bootstrap
              JavaScript
                   |
             HTTPS / REST
                   |
          SPRING BOOT BACKEND
                   |
     +-------------+-------------+
     |             |             |
 Controllers    Services     Security
     |             |             |
     +-------------+-------------+
                   |
             REPOSITORIES
                   |
               MYSQL
                   |
       +-----------+-----------+
       |           |           |
   File Storage  FCM       Scheduler
       |           |           |
    Images     Push Alerts  Reminders
    Reports
    Videos
```

## 3.2 Application Access

Public access:

- Coach profile.
- Fitness mindset.
- Contact details.
- Personal training advertisement.

Private access:

- Trainer dashboard.
- Client dashboard.
- Workout schedules.
- Fitness records.
- Performance history.
- Reports.
- Exercise videos.

All private operations must require authentication.

## 3.3 Authentication

Implement:

- Login.
- Logout.
- Password hashing using BCrypt.
- Role-based authorization.
- Session management.
- Secure cookies.
- CSRF protection for session-based authentication.
- Login validation.
- Account activation/deactivation.
- Password reset.

Use server-side sessions for the initial same-origin web application. Avoid storing authentication tokens in localStorage.

---

# 4. COMPLETE MODULE REQUIREMENTS

# MODULE 1: PUBLIC COACH PROFILE

**Access:** Public, no login required.

## A. Coach Introduction

Display:

- Coach Name.
- Professional Title.
- Fitness Industry Experience.
- Short Introduction.
- Professional Photograph (optional).

## B. Fitness Mindset

Create a separate Fitness Mindset page.

Include:

- Fitness Philosophy.
- Diet and Nutrition Approach.
- Lifestyle Recommendations.
- Overall Health.
- Training Philosophy.

The trainer should be able to update the content from the admin interface in a future CMS enhancement.

## C. Contact Details

Display:

- WhatsApp Number.
- Instagram ID.
- Email Address.
- Website.

Links should open their corresponding applications or websites where supported.

## D. Personal Training Advertisement

Display a CTA:

"Looking for Personal Training?

Get proper fitness guidance with personalized workout plans, diet guidance and professional support."

Button: Contact for Personal Training.

---

# MODULE 2: CLIENT MANAGEMENT AND LOGIN

## Trainer Features

- Add Client.
- Update Client Profile.
- View Client Details.
- Activate / Deactivate Client.
- Assign Login Credentials.
- Reset Client Password.
- Search Clients.
- Filter Clients.

Client information:

- Client Name.
- Email.
- Phone Number.
- Gender (if required).
- Date of Birth (optional).
- Joining Date.
- Profile Photo.
- Account Status.

## Client Features

- Login.
- Logout.
- View Personal Information.
- Update permitted profile information.
- Change Password.

Only the trainer should have access to trainer management functions.

A client must never access another client's private information by changing an ID in the URL or API request.

---

# MODULE 3: MY PROGRESS – SELF PROGRESS TRACKING

**Purpose:** Allow clients to maintain their monthly fitness records.

## 3.1 Body Weight

- Monthly body weight entry in KG.
- Month-wise weight history.
- Weight progress graph.
- Monthly weight loss/gain.
- Starting versus current weight.

## 3.2 Body Measurements

Allow monthly entries for:

- Arm.
- Chest.
- Belly / Waist.
- Hips.
- Thighs.

Requirements:

- Measurements in CM.
- Separate graph for each measurement.
- Month-wise history.
- Previous versus current comparison.

## 3.3 Monthly Progress Photos

Allow three photographs per month:

- Front View.
- Side View.
- Back View.

Requirements:

- Monthly photo upload.
- Previous photo history.
- View previous months.
- Compare progress photographs.
- Secure private image storage.

## 3.4 Health Reports

Allow clients to upload health reports.

Supported file types:

- PDF.
- JPG.
- JPEG.
- PNG.

Requirements:

- Upload date.
- Report name.
- View previous reports.
- Download if permitted.
- Secure file access.

Health reports must not be publicly accessible. Apply file-size limits, file-type validation and private storage.

## 3.5 Progress Dashboard

Display:

- Body Weight Graph.
- Measurement Graphs.
- Monthly Progress Photos.
- Health Reports.
- Starting vs Current Progress.
- Monthly Comparison.

Historical records must be retained for as long as the account and data-retention policy permit.

---

# MODULE 4: WORKOUT PLAN DESIGN AND EXERCISE LIBRARY

## 4.1 Muscle Group Selection

Create a grid of anatomical muscle group cards.

Muscle groups:

1. Chest.
2. Back.
3. Shoulder.
4. Biceps.
5. Triceps.
6. Legs.
7. Forearms.
8. Core / Abs.
9. Cardio.

Each card must contain:

- Anatomical muscle image.
- Muscle group name.
- Clickable interaction.

## 4.2 Exercise Library

When the trainer selects a muscle group, display its exercises.

Example: Chest

- Barbell Bench Press.
- Incline Dumbbell Press.
- Decline Bench Press.
- Pec Deck Fly.
- Cable Crossover.
- Dumbbell Fly.
- Push Ups.
- Machine Chest Press.

Each exercise should support:

- Exercise Name.
- Muscle Group.
- Demonstration Image (optional).
- Demonstration Video (optional).
- Description.
- Exercise Instructions.
- Active/Inactive Status.

The trainer must be able to:

- Add Exercises.
- Update Exercises.
- Delete or deactivate Exercises.
- Search Exercises.
- Select Exercises.
- Deselect Exercises.

Exercise library must be database-driven, not hardcoded into HTML.

## 4.3 Multiple Muscle Group Selection

The trainer can select exercises from different muscle groups in one workout.

Example:

Chest + Triceps + Cardio.

- Chest: 5 exercises.
- Triceps: 3 exercises.
- Cardio: 1 activity.

Selected exercises must be combined into one workout plan.

## 4.4 Workout Plan Review

Provide a summary containing:

- Selected Muscle Groups.
- Selected Exercises.
- Exercise Order.
- Sets.
- Repetitions.
- Weight.
- Rest Time.
- Duration for Cardio.
- Trainer Notes.

Trainer actions:

- Remove Exercise.
- Replace Exercise.
- Reorder Exercise.
- Edit Exercise Details.

## 4.5 Save Workout Template

Allow the trainer to save reusable workout templates.

Examples:

- Chest + Triceps.
- Back + Biceps.
- Legs.
- Shoulder + Abs.
- Full Body.

Templates should be reusable for different clients and dates.

---

# MODULE 5: MULTIPLE CLIENT ASSIGNMENT AND WORKOUT SCHEDULING

## 5.1 Multiple Client Selection

Provide a WhatsApp-style client selection interface.

Trainer can:

- Select One Client.
- Select Multiple Clients.
- Search Clients.
- Select All Filtered Clients.
- Remove Selected Clients.

One workout plan can be assigned to multiple clients.

Each assignment must have its own independent schedule and completion status.

## 5.2 Scheduling Options

Two main options:

**Option 1: Today**

Assign and activate today's workout.

**Option 2: Schedule for Later**

Select a future date using a calendar.

## 5.3 Weekly Scheduling

Trainer can prepare a complete weekly workout schedule.

Example:

| Day | Workout |
|---|---|
| Monday | Back + Biceps |
| Tuesday | Chest + Triceps |
| Wednesday | Legs |
| Thursday | Shoulder + Abs |
| Friday | Chest + Triceps |
| Saturday | CrossFit |
| Sunday | Rest |

Trainer should be able to:

- Schedule multiple days.
- Assign multiple clients.
- Reuse templates.
- Review weekly schedules.
- Edit schedules.
- Reschedule workouts.
- Cancel workouts.

## 5.4 Client Scheduled Workout Visibility

Clients can see future workout schedules.

Example:

On Tuesday, the client can view Friday's workout.

However, future workouts must remain locked.

Future workouts must not allow:

- Exercise Completion.
- Set Entry.
- Repetition Entry.
- Workout Submission.

## 5.5 Automatic Date-wise Unlocking

A scheduled workout must automatically become active on its assigned date.

Example:

- Tuesday workout: Active Tuesday.
- Wednesday workout: Active Wednesday.
- Friday workout: Active Friday.

Implement date validation on the backend.

Do not depend on the client's device clock.

Use Asia/Kolkata as the default business timezone, with a configurable timezone setting.

## 5.6 Workout Status

Maintain these statuses:

- SCHEDULED.
- ACTIVE.
- IN_PROGRESS.
- COMPLETED.
- CANCELLED.

A workout can be edited or rescheduled by the trainer according to the client's original requirements.

Maintain schedule change history where practical.

## 5.7 Notifications

Send notifications when:

- A workout is assigned.
- A future workout is scheduled.
- A schedule is updated.
- A workout becomes active.
- A workout is cancelled.

Example messages:

"Your Workout Schedule Has Been Updated."

"Your Workout Plan for Tuesday is Ready."

"Your Scheduled Workout is Now Active. Start Your Session!"

---

# MODULE 6: WORKOUT SESSION AND PERFORMANCE TRACKING

This is one of the most important modules.

## 6.1 Exercise Session Screen

When the client opens an active workout:

Display the exercise list.

Example:

Chest Workout:

- Bench Press.
- Incline Dumbbell Press.
- Chest Fly.
- Cable Crossover.

Clicking an exercise opens its dedicated performance screen.

## 6.2 Previous Two Workout Sessions

At the top of the exercise screen, show the last two recorded sessions.

Example:

Previous Session 1 – 01 November

- Set 1: 30 KG × 12 Reps.
- Set 2: 30 KG × 10 Reps.
- Set 3: 35 KG × 8 Reps.

Previous Session 2 – 08 November

- Set 1: 35 KG × 12 Reps.
- Set 2: 35 KG × 10 Reps.
- Set 3: 40 KG × 8 Reps.

Display both sessions together.

## 6.3 Current Workout Entry

Provide a maximum of four set-entry blocks per exercise for the initial release.

Each block contains:

- Weight (KG).
- Repetitions.

Example:

| Set | Weight | Reps |
|---|---:|---:|
| Set 1 | 40 KG | 10 |
| Set 2 | 40 KG | 10 |
| Set 3 | 45 KG | 8 |
| Set 4 | 45 KG | 6 |

After each set:

1. Validate the input.
2. Submit the set.
3. Save it immediately in the database.
4. Show confirmation.
5. Unlock the next set-entry block.

## 6.4 Permanent Set Entry

Important client requirement:

Once a set has been saved:

- Weight cannot be edited.
- Repetitions cannot be edited.
- Client cannot delete the saved set.
- Trainer cannot edit the saved set.
- Saved entries remain available in future workout history.

Implement immutable set-entry records at the application level.

Do not provide edit or delete endpoints for submitted sets.

Validate duplicate submissions to prevent accidental double entries.

## 6.5 Workout Completion

Once the client completes the assigned exercises:

- Submit Workout.
- Mark Workout Completed.
- Save Completion Timestamp.
- Update Trainer Dashboard.
- Calculate Workout Volume.

Do not allow future scheduled workouts to be submitted.

---

# MODULE 7: WORKOUT PROGRESS AND TRAINING VOLUME ANALYSIS

## 7.1 Training Volume Formula

Training Volume = Weight × Repetitions.

For a complete workout:

Total Workout Volume = Sum of all set volumes.

Example:

| Set | Weight | Reps | Volume |
|---|---:|---:|---:|
| Set 1 | 20 KG | 10 | 200 KG |
| Set 2 | 25 KG | 10 | 250 KG |
| Set 3 | 30 KG | 8 | 240 KG |
| **Total** | | | **690 KG** |

Calculate:

- Set-wise Volume.
- Exercise-wise Volume.
- Workout-wise Volume.
- Muscle Group-wise Volume.

Cardio duration should be tracked separately and should not be included in weightlifting volume.

## 7.2 Workout Progress Navigation

Navigation:

Workout Progress → Muscle Group → Exercise → Workout History.

Example:

Chest → Bench Press → Previous Sessions.

## 7.3 Exercise-wise History Table

Example:

| Date | Set 1 | Set 2 | Set 3 | Set 4 | Volume |
|---|---|---|---|---|---:|
| 01 Nov | 20×10 | 25×8 | 25×8 | — | 600 |
| 08 Nov | 20×12 | 25×10 | 30×8 | — | 730 |
| 15 Nov | 25×10 | 30×8 | 30×8 | 35×6 | 990 |

Requirements:

- Display the latest 8–10 sessions.
- Keep a consistent table format.
- Support additional historical records through pagination or date filters.
- Display missing sets as blank.
- Show total volume.

## 7.4 Muscle Group Volume

Track independent muscle group performance.

Example:

| Date | Muscle Group | Volume |
|---|---|---:|
| 01 Nov | Chest | 2,000 KG |
| 08 Nov | Chest | 2,200 KG |
| 15 Nov | Chest | 2,350 KG |

## 7.5 Progressive Overload

Compare previous and current performance.

Track:

- Weight improvement.
- Repetition improvement.
- Total exercise volume.
- Session-to-session improvement.
- Muscle group volume.

Display simple graphs using Chart.js.

Important: Show the actual recorded progress. Do not automatically recommend unsafe weight increases.

---

# MODULE 8: WORKOUT REMINDER AND ATTENDANCE

## 8.1 Automatic Reminder

Trainer defines:

- Workout Date.
- Workout Time.
- Client.
- Workout Plan.

System generates a reminder 30 minutes before the session.

Example:

Workout Time: 2:00 PM.

Reminder Time: 1:30 PM.

Message:

"Sir, Get Ready for Workout! तुमचे आजचे Workout Session दुपारी 2 वाजता आहे."

## 8.2 Client Confirmation

Provide two options:

**Option 1: I'm Ready / I'll Be There**

Client confirms attendance.

**Option 2: Not Available Today**

Client indicates unavailability.

## 8.3 Trainer Dashboard

Show:

- Client Name.
- Workout Date.
- Workout Time.
- Confirmation Status.
- Confirmation Time.

Status:

- CONFIRMED.
- NOT_AVAILABLE.
- PENDING.

## 8.4 Reminder Technology

Use:

- Spring Scheduler.
- Database-backed scheduled jobs or a reliable scheduled-job mechanism.
- Firebase Cloud Messaging.

The reminder system must survive application restarts.

Avoid relying exclusively on browser timers or a client's phone being open.

Push notifications require permission and a supported browser/device.

If push delivery is unavailable, provide in-app notification history.

---

# MODULE 9: EXERCISE VIDEO LIBRARY

## 9.1 Trainer Video Library

Trainer can:

- Add Exercise Video.
- Assign Video Name.
- Search Videos.
- Categorize Videos.
- Assign Video to Exercise.
- Manage Video Availability.

Examples:

- Bench Press.
- Leg Press.
- Squats.
- Shoulder Press.

## 9.2 Video Sharing

Trainer can share a selected video with selected clients.

The client should see only videos shared with that account.

## 9.3 Temporary Video Access

The client requests 24-hour access.

Example:

Trainer schedules a video for Wednesday.

- Wednesday: Video becomes available.
- Thursday: Video access expires.

Define the exact expiry as 24 hours from the scheduled activation timestamp, using server time.

Store:

- Client ID.
- Video ID.
- Share Date.
- Activation Date.
- Expiration Date.
- Access Status.

The server must verify access on every playback request.

## 9.4 Video Security

Preferred implementation:

- Private video storage.
- Signed playback URLs.
- Short-lived playback tokens.
- Access validation.
- Expiry enforcement.
- No permanent public video URLs.

Screen recording and external recording cannot be completely prevented on all devices. Do not promise absolute protection.

YouTube can be used initially for general demonstration content, but it is not suitable for guaranteed private, client-specific 24-hour video sharing.

---

# 5. DATABASE DESIGN

Database name: `aniketfitness`

Use normalized relational tables.

## 5.1 Authentication and User Tables

### users

| Column | Type |
|---|---|
| id | BIGINT PK |
| full_name | VARCHAR(150) |
| email | VARCHAR(150) UNIQUE |
| phone | VARCHAR(20) |
| password_hash | VARCHAR(255) |
| role | VARCHAR(30) |
| status | VARCHAR(30) |
| created_at | DATETIME |
| updated_at | DATETIME |

### client_profiles

| Column | Type |
|---|---|
| id | BIGINT PK |
| user_id | BIGINT FK |
| date_of_birth | DATE |
| gender | VARCHAR(20) |
| joining_date | DATE |
| profile_photo_url | VARCHAR(500) |

### coach_profiles

| Column | Type |
|---|---|
| id | BIGINT PK |
| coach_name | VARCHAR(150) |
| profession | VARCHAR(150) |
| experience | VARCHAR(100) |
| introduction | TEXT |
| fitness_mindset | LONGTEXT |
| whatsapp | VARCHAR(30) |
| instagram | VARCHAR(255) |
| email | VARCHAR(150) |
| website | VARCHAR(255) |

## 5.2 Progress Tables

### body_progress

- id.
- client_id.
- record_month.
- body_weight.
- arm.
- chest.
- waist.
- hips.
- thighs.
- created_at.

Use a unique constraint on client_id and record_month for one monthly record.

### progress_photos

- id.
- client_id.
- record_month.
- photo_type.
- image_url.
- created_at.

Photo types:

FRONT, SIDE, BACK.

### health_reports

- id.
- client_id.
- report_name.
- file_url.
- file_type.
- uploaded_at.

## 5.3 Exercise Tables

### muscle_groups

- id.
- name.
- image_url.
- status.

### exercises

- id.
- muscle_group_id.
- exercise_name.
- description.
- demonstration_image.
- demonstration_video.
- status.

### exercise_media

- id.
- exercise_id.
- media_type.
- media_url.
- description.

## 5.4 Workout Tables

### workout_templates

- id.
- trainer_id.
- template_name.
- description.
- created_at.

### workout_template_exercises

- id.
- template_id.
- exercise_id.
- sequence_number.
- prescribed_sets.
- prescribed_reps.
- prescribed_weight.
- rest_seconds.
- duration_minutes.
- trainer_notes.

### workout_assignments

- id.
- template_id (nullable for custom plans).
- client_id.
- assigned_by.
- workout_date.
- workout_time.
- status.
- created_at.

### workout_assignment_exercises

- id.
- workout_assignment_id.
- exercise_id.
- sequence_number.
- prescribed_sets.
- prescribed_reps.
- prescribed_weight.
- rest_seconds.
- duration_minutes.
- trainer_notes.

These assignment details must be independent of later template edits.

## 5.5 Workout Performance Tables

### workout_sessions

- id.
- workout_assignment_id.
- client_id.
- started_at.
- completed_at.
- status.
- total_volume.

### workout_exercise_sessions

- id.
- workout_session_id.
- exercise_id.
- sequence_number.
- total_volume.

### workout_sets

- id.
- workout_exercise_session_id.
- set_number.
- weight_kg.
- repetitions.
- volume.
- submitted_at.

Saved sets are immutable after submission.

## 5.6 Attendance Tables

### attendance_confirmations

- id.
- workout_assignment_id.
- client_id.
- response_status.
- response_time.

### notification_logs

- id.
- user_id.
- notification_type.
- title.
- message.
- scheduled_at.
- sent_at.
- delivery_status.
- read_at.

## 5.7 Video Tables

### exercise_videos

- id.
- trainer_id.
- exercise_id.
- video_name.
- storage_type.
- video_reference.
- created_at.

### video_shares

- id.
- video_id.
- client_id.
- scheduled_at.
- activated_at.
- expires_at.
- access_status.

All video access must be checked against the client ID and expiry date.

## 5.8 Database Relationship Overview

```text
USERS
 |
 +---- CLIENT_PROFILES
 |
 +---- BODY_PROGRESS
 |
 +---- PROGRESS_PHOTOS
 |
 +---- HEALTH_REPORTS
 |
 +---- WORKOUT_ASSIGNMENTS
             |
             +---- WORKOUT_ASSIGNMENT_EXERCISES
             |
             +---- WORKOUT_SESSIONS
                         |
                         +---- WORKOUT_EXERCISE_SESSIONS
                                     |
                                     +---- WORKOUT_SETS

MUSCLE_GROUPS
 |
 +---- EXERCISES
          |
          +---- EXERCISE_MEDIA
          |
          +---- EXERCISE_VIDEOS
                       |
                       +---- VIDEO_SHARES
```

This is the initial logical database design. Exact data types, indexes, constraints and additional join tables should be finalized before migrations are generated.

---

# 6. COMPLETE PROJECT FOLDER STRUCTURE

Use a single Maven-based Spring Boot project.

Recommended project name:

`aniketfitness`

```text
aniketfitness/
│
├── pom.xml
├── mvnw
├── mvnw.cmd
├── README.md
├── .gitignore
├── .env.example
│
├── docs/
│   ├── REQUIREMENTS.md
│   ├── DATABASE_DESIGN.md
│   ├── API_DOCUMENTATION.md
│   ├── DEPLOYMENT.md
│   └── TESTING.md
│
├── src/
│   │
│   ├── main/
│   │   │
│   │   ├── java/com/aniketfitness/
│   │   │   │
│   │   │   ├── AniketFitnessApplication.java
│   │   │   │
│   │   │   ├── config/
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   ├── WebConfig.java
│   │   │   │   ├── StorageConfig.java
│   │   │   │   └── SchedulerConfig.java
│   │   │   │
│   │   │   ├── controller/
│   │   │   │   ├── AuthController.java
│   │   │   │   ├── PublicController.java
│   │   │   │   ├── ClientController.java
│   │   │   │   ├── ProfileController.java
│   │   │   │   ├── ProgressController.java
│   │   │   │   ├── ExerciseController.java
│   │   │   │   ├── WorkoutController.java
│   │   │   │   ├── SchedulingController.java
│   │   │   │   ├── SessionController.java
│   │   │   │   ├── AnalyticsController.java
│   │   │   │   ├── AttendanceController.java
│   │   │   │   ├── NotificationController.java
│   │   │   │   └── VideoController.java
│   │   │   │
│   │   │   ├── service/
│   │   │   │   ├── AuthService.java
│   │   │   │   ├── ClientService.java
│   │   │   │   ├── ProfileService.java
│   │   │   │   ├── ProgressService.java
│   │   │   │   ├── ExerciseService.java
│   │   │   │   ├── WorkoutService.java
│   │   │   │   ├── SchedulingService.java
│   │   │   │   ├── SessionService.java
│   │   │   │   ├── VolumeCalculationService.java
│   │   │   │   ├── AnalyticsService.java
│   │   │   │   ├── AttendanceService.java
│   │   │   │   ├── NotificationService.java
│   │   │   │   └── VideoService.java
│   │   │   │
│   │   │   ├── repository/
│   │   │   │   ├── UserRepository.java
│   │   │   │   ├── ClientRepository.java
│   │   │   │   ├── ProgressRepository.java
│   │   │   │   ├── ExerciseRepository.java
│   │   │   │   ├── WorkoutRepository.java
│   │   │   │   ├── SessionRepository.java
│   │   │   │   ├── AttendanceRepository.java
│   │   │   │   ├── NotificationRepository.java
│   │   │   │   └── VideoRepository.java
│   │   │   │
│   │   │   ├── entity/
│   │   │   │   ├── User.java
│   │   │   │   ├── ClientProfile.java
│   │   │   │   ├── CoachProfile.java
│   │   │   │   ├── BodyProgress.java
│   │   │   │   ├── ProgressPhoto.java
│   │   │   │   ├── HealthReport.java
│   │   │   │   ├── MuscleGroup.java
│   │   │   │   ├── Exercise.java
│   │   │   │   ├── WorkoutTemplate.java
│   │   │   │   ├── WorkoutAssignment.java
│   │   │   │   ├── WorkoutSession.java
│   │   │   │   ├── WorkoutExerciseSession.java
│   │   │   │   ├── WorkoutSet.java
│   │   │   │   ├── AttendanceConfirmation.java
│   │   │   │   ├── NotificationLog.java
│   │   │   │   ├── ExerciseVideo.java
│   │   │   │   └── VideoShare.java
│   │   │   │
│   │   │   ├── dto/
│   │   │   │   ├── LoginRequest.java
│   │   │   │   ├── LoginResponse.java
│   │   │   │   ├── ClientRequest.java
│   │   │   │   ├── ProgressRequest.java
│   │   │   │   ├── WorkoutRequest.java
│   │   │   │   ├── SetEntryRequest.java
│   │   │   │   ├── AttendanceRequest.java
│   │   │   │   └── ApiResponse.java
│   │   │   │
│   │   │   ├── scheduler/
│   │   │   │   ├── WorkoutReminderScheduler.java
│   │   │   │   ├── WorkoutActivationScheduler.java
│   │   │   │   ├── VideoExpiryScheduler.java
│   │   │   │   └── NotificationScheduler.java
│   │   │   │
│   │   │   ├── security/
│   │   │   │   ├── CustomUserDetailsService.java
│   │   │   │   ├── CustomAuthenticationSuccessHandler.java
│   │   │   │   └── AccessDeniedHandler.java
│   │   │   │
│   │   │   ├── exception/
│   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   ├── ResourceNotFoundException.java
│   │   │   │   └── BusinessRuleException.java
│   │   │   │
│   │   │   └── util/
│   │   │       ├── DateTimeUtil.java
│   │   │       ├── FileValidationUtil.java
│   │   │       └── VolumeCalculator.java
│   │   │
│   │   └── resources/
│   │       │
│   │       ├── application.properties
│   │       ├── application-dev.properties
│   │       ├── application-prod.properties
│   │       │
│   │       ├── db/migration/
│   │       │   ├── V1__create_users.sql
│   │       │   ├── V2__create_profiles.sql
│   │       │   ├── V3__create_progress_tables.sql
│   │       │   ├── V4__create_exercise_tables.sql
│   │       │   ├── V5__create_workout_tables.sql
│   │       │   ├── V6__create_performance_tables.sql
│   │       │   ├── V7__create_attendance_tables.sql
│   │       │   └── V8__create_video_tables.sql
│   │       │
│   │       └── static/
│   │           │
│   │           ├── index.html
│   │           ├── login.html
│   │           ├── manifest.json
│   │           ├── service-worker.js
│   │           ├── offline.html
│   │           │
│   │           ├── trainer/
│   │           │   ├── dashboard.html
│   │           │   ├── clients.html
│   │           │   ├── client-details.html
│   │           │   ├── workout-builder.html
│   │           │   ├── exercise-library.html
│   │           │   ├── workout-schedule.html
│   │           │   ├── attendance.html
│   │           │   ├── analytics.html
│   │           │   └── video-library.html
│   │           │
│   │           ├── client/
│   │           │   ├── dashboard.html
│   │           │   ├── my-progress.html
│   │           │   ├── measurements.html
│   │           │   ├── progress-photos.html
│   │           │   ├── health-reports.html
│   │           │   ├── workout-schedule.html
│   │           │   ├── workout-session.html
│   │           │   ├── exercise-performance.html
│   │           │   ├── workout-history.html
│   │           │   └── shared-videos.html
│   │           │
│   │           ├── public/
│   │           │   ├── about.html
│   │           │   ├── fitness-mindset.html
│   │           │   └── contact.html
│   │           │
│   │           ├── css/
│   │           │   ├── style.css
│   │           │   ├── dashboard.css
│   │           │   ├── responsive.css
│   │           │   ├── trainer.css
│   │           │   └── client.css
│   │           │
│   │           ├── js/
│   │           │   ├── api.js
│   │           │   ├── auth.js
│   │           │   ├── validation.js
│   │           │   ├── notifications.js
│   │           │   ├── trainer.js
│   │           │   ├── client.js
│   │           │   ├── progress.js
│   │           │   ├── workout.js
│   │           │   ├── analytics.js
│   │           │   └── pwa.js
│   │           │
│   │           └── assets/
│   │               ├── images/
│   │               ├── icons/
│   │               ├── muscle-groups/
│   │               └── exercises/
│   │
│   └── test/
│       └── java/com/aniketfitness/
│           ├── AuthServiceTest.java
│           ├── WorkoutServiceTest.java
│           ├── VolumeCalculationTest.java
│           ├── SchedulingServiceTest.java
│           └── ProgressServiceTest.java
│
└── android-twa/
    ├── README.md
    └── twa configuration files
```

This is the proposed logical structure. Create files as the corresponding modules are implemented rather than creating hundreds of empty files on day one.

---

# 7. REST API DEVELOPMENT PLAN

Use the base path:

`/api/v1`

All endpoints must validate user roles and record ownership.

## 7.1 Authentication

```http
POST /api/v1/auth/login
POST /api/v1/auth/logout
GET  /api/v1/auth/me
POST /api/v1/auth/change-password
```

## 7.2 Client Management

```http
POST   /api/v1/clients
GET    /api/v1/clients
GET    /api/v1/clients/{id}
PUT    /api/v1/clients/{id}
PATCH  /api/v1/clients/{id}/status
```

## 7.3 Progress

```http
POST /api/v1/progress/monthly
GET  /api/v1/progress/history
GET  /api/v1/progress/comparison
POST /api/v1/progress/photos
GET  /api/v1/progress/photos
POST /api/v1/progress/reports
GET  /api/v1/progress/reports
```

## 7.4 Exercise Library

```http
POST /api/v1/muscle-groups
GET  /api/v1/muscle-groups
POST /api/v1/exercises
GET  /api/v1/exercises
GET  /api/v1/exercises/{id}
PUT  /api/v1/exercises/{id}
```

## 7.5 Workout Builder

```http
POST /api/v1/workouts/templates
GET  /api/v1/workouts/templates
GET  /api/v1/workouts/templates/{id}
PUT  /api/v1/workouts/templates/{id}
POST /api/v1/workouts/assignments
GET  /api/v1/workouts/assignments
PUT  /api/v1/workouts/assignments/{id}
```

## 7.6 Scheduling

```http
POST /api/v1/schedules
GET  /api/v1/schedules
GET  /api/v1/schedules/calendar
PUT  /api/v1/schedules/{id}/reschedule
POST /api/v1/schedules/{id}/cancel
```

## 7.7 Workout Sessions

```http
POST /api/v1/sessions/{assignmentId}/start
GET  /api/v1/sessions/{sessionId}
POST /api/v1/sessions/{sessionId}/sets
POST /api/v1/sessions/{sessionId}/complete
GET  /api/v1/sessions/{sessionId}/history
```

There must be no update or delete API for saved set records.

## 7.8 Analytics

```http
GET /api/v1/analytics/exercise/{exerciseId}
GET /api/v1/analytics/muscle-group/{id}
GET /api/v1/analytics/workout-volume
GET /api/v1/analytics/strength-progress
```

## 7.9 Attendance

```http
POST /api/v1/attendance/confirm
GET  /api/v1/attendance/daily
GET  /api/v1/attendance/pending
```

## 7.10 Notifications

```http
GET  /api/v1/notifications
POST /api/v1/notifications/register-device
PATCH /api/v1/notifications/{id}/read
```

## 7.11 Video Library

```http
POST /api/v1/videos
GET  /api/v1/videos
POST /api/v1/videos/share
GET  /api/v1/videos/shared
GET  /api/v1/videos/{id}/playback
```

All private video playback requests must validate the sharing record and expiration time.

---

# 8. PWA DEVELOPMENT

The web application must support installation as a Progressive Web Application.

## Required Files

```text
static/
    manifest.json
    service-worker.js
    offline.html
    icons/
        icon-192.png
        icon-512.png
        maskable-icon.png
```

## PWA Features

- Installable on Android.
- Application icon.
- Application name.
- Standalone display mode.
- Theme color.
- Offline fallback page.
- Responsive layout.
- Push notification support on compatible browsers.

## Offline Strategy

Only cache safe public resources and static assets.

Do not cache:

- Private client reports.
- Progress photographs.
- Authentication responses.
- Private workout data.
- Private video content.

Offline mode should never permit a future workout to be unlocked or a workout to be submitted without server verification.

---

# 9. ANDROID APPLICATION PACKAGING

Use Trusted Web Activity (TWA).

Tool:

Bubblewrap.

## Development Process

1. Complete the responsive web application.
2. Deploy it on an HTTPS domain.
3. Configure PWA manifest.
4. Configure application icons.
5. Configure Digital Asset Links.
6. Initialize the TWA project.
7. Generate the Android application.
8. Build the signed Android App Bundle.
9. Test on physical Android devices.
10. Upload the AAB to Google Play Console.
11. Complete Play Store policy and testing requirements.
12. Publish after approval.

The Android application will use the same web application and backend.

No separate Android business logic is required for the initial release.

---

# 10. SECURITY REQUIREMENTS

Security is mandatory because the platform stores personal fitness records and potentially sensitive health reports.

Implement:

1. BCrypt password hashing.
2. HTTPS everywhere.
3. Spring Security.
4. Role-based access.
5. Client data ownership checks.
6. Secure session cookies.
7. CSRF protection.
8. Server-side validation.
9. File upload validation.
10. File size restrictions.
11. Private storage for health reports.
12. Private storage for progress photographs.
13. Rate limiting for login and sensitive endpoints.
14. Secure error handling.
15. Database backups.
16. Audit logs for important administrative actions.
17. Protection against SQL injection.
18. Protection against XSS.
19. No hardcoded production credentials.
20. Environment-based configuration.

Important business rules:

- A client cannot access another client's information.
- A client cannot access trainer-only endpoints.
- Future workouts cannot be submitted early.
- Saved workout sets cannot be edited.
- Expired video shares cannot be accessed.
- File URLs must not expose private records.

---

# 11. TESTING REQUIREMENTS

Use JUnit 5 and Spring Boot testing support.

Test all important modules.

## Authentication Tests

- Correct login.
- Incorrect password.
- Invalid account.
- Session expiry.
- Unauthorized access.

## Progress Tests

- Save monthly weight.
- Save measurements.
- Upload photos.
- Upload health reports.
- Compare historical records.

## Workout Tests

- Create workout template.
- Select multiple muscle groups.
- Assign multiple clients.
- Schedule weekly workouts.
- Edit workout schedule.
- Cancel workout.
- Verify future workout lock.

## Performance Tests

- Save Set 1.
- Save Set 2.
- Prevent duplicate set submission.
- Prevent editing saved sets.
- Calculate exercise volume.
- Calculate session volume.
- Retrieve previous two sessions.

## Notification Tests

- Reminder at 30 minutes before workout.
- Attendance confirmation.
- Pending confirmation.
- Schedule update notification.
- Workout activation notification.

## Video Tests

- Share video.
- Schedule video.
- Activate video.
- Expire after 24 hours.
- Prevent unauthorized playback.

## Device Testing

Test on:

- Android Chrome.
- Desktop Chrome.
- Desktop Edge.
- iPhone Safari.
- Android installed PWA.
- Android TWA application.

---

# 12. DEPLOYMENT PLAN

## Production Infrastructure

Recommended initial setup:

- Linux VPS.
- Java 21.
- Spring Boot application.
- MySQL database.
- Nginx.
- HTTPS certificate.
- Object storage for media.
- Automated database backup.

## Production Configuration

Use:

`application-prod.properties`

Keep the following in environment variables:

- Database URL.
- Database username.
- Database password.
- Storage credentials.
- Firebase credentials.
- Application secrets.

Never commit production credentials to GitHub.

## Deployment Steps

1. Purchase/configure domain.
2. Configure VPS.
3. Install Java.
4. Install MySQL.
5. Configure Nginx.
6. Configure HTTPS.
7. Build Spring Boot JAR.
8. Run database migrations.
9. Deploy application.
10. Configure file storage.
11. Configure notifications.
12. Test all production workflows.
13. Configure backups.
14. Deploy PWA.
15. Package Android TWA.

---

# 13. DEVELOPMENT ROADMAP

Estimated timeline for one developer.

| Phase | Development | Estimated Days |
|---|---|---:|
| 1 | Architecture, database and setup | 4 |
| 2 | Login and client management | 5 |
| 3 | Public profile | 2 |
| 4 | My Progress | 6 |
| 5 | Exercise library and workout builder | 8 |
| 6 | Scheduling and client assignments | 7 |
| 7 | Workout session and set tracking | 6 |
| 8 | Training volume and analytics | 4 |
| 9 | Reminders and attendance | 5 |
| 10 | Video library | 3 |
| 11 | PWA and deployment | 4 |
| 12 | Testing and final corrections | 5 |

**Estimated total: 59 working days.**

This is a planning estimate, not a guaranteed deadline. Actual time depends on UI revisions, hosting integration, media infrastructure and client feedback.

---

# 14. DEVELOPMENT RULES

These rules must be followed throughout the project.

1. Never write the entire application in one large file.
2. Maintain separate Controller, Service, Repository, Entity and DTO layers.
3. Use reusable frontend components.
4. Keep database credentials outside source code.
5. Use Flyway migrations for schema changes.
6. Never hardcode exercise lists.
7. Never trust client-side date validation.
8. Validate every important operation on the backend.
9. Do not allow clients to access another client's data.
10. Keep historical workout records available.
11. Do not modify saved set entries.
12. Calculate training volume automatically.
13. Make every page mobile responsive.
14. Use transactions for important database operations.
15. Test every module before integrating the next.
16. Maintain Git commits after completing each feature.
17. Do not change existing working functionality unnecessarily.
18. Maintain API documentation.
19. Keep application logs and error handling consistent.
20. Never deploy untested database changes directly to production.

---

# 15. IMPLEMENTATION ORDER

Follow this exact development sequence.

### STEP 1: Project Initialization

- Create Spring Boot project.
- Configure Maven.
- Configure MySQL.
- Configure JPA/Hibernate.
- Configure Flyway.
- Create base folder structure.
- Initialize Git repository.

### STEP 2: Authentication

- Create user entity.
- Create login.
- Configure Spring Security.
- Implement roles.
- Implement logout.
- Test private routes.

### STEP 3: Client Management

- Add client.
- Edit client.
- View client.
- Assign credentials.
- Activate/deactivate client.

### STEP 4: Public Profile

- About page.
- Fitness mindset.
- Contact details.
- Personal training CTA.

### STEP 5: Progress Tracking

- Monthly body weight.
- Body measurements.
- Progress photos.
- Health reports.
- Dashboard graphs.

### STEP 6: Exercise Library

- Muscle group cards.
- Exercise management.
- Exercise images.
- Exercise demonstration videos.

### STEP 7: Workout Builder

- Select muscle groups.
- Select exercises.
- Configure sets and repetitions.
- Reorder exercises.
- Save templates.

### STEP 8: Workout Scheduling

- Multiple client selection.
- Assign workout.
- Calendar.
- Weekly planning.
- Date-wise activation.
- Client future workout visibility.

### STEP 9: Workout Execution

- Today's workout.
- Previous two sessions.
- Set-wise entry.
- Immediate saving.
- Workout completion.

### STEP 10: Analytics

- Set volume.
- Exercise volume.
- Session volume.
- Muscle group volume.
- Strength comparison.
- Charts.

### STEP 11: Reminders and Attendance

- Automatic reminder scheduling.
- Push notifications.
- Client confirmation.
- Trainer attendance dashboard.

### STEP 12: Video Sharing

- Trainer video library.
- Client assignment.
- Scheduled sharing.
- 24-hour expiry.
- Secure playback.

### STEP 13: PWA

- Manifest.
- Icons.
- Service worker.
- Installability.
- Push notifications.
- Offline fallback.

### STEP 14: Production Deployment

- VPS.
- Domain.
- SSL.
- MySQL backup.
- Production testing.

### STEP 15: Android TWA

- Bubblewrap.
- Digital Asset Links.
- Android build.
- AAB generation.
- Play Store submission.

---

# 16. FINAL PROJECT ACCEPTANCE CHECKLIST

The project will be considered ready for the initial production release when the following functionality works.

## Public and Authentication

- [ ] Public About section.
- [ ] Fitness Mindset.
- [ ] Contact links.
- [ ] Personal Training CTA.
- [ ] Secure trainer login.
- [ ] Secure client login.
- [ ] Role-based access.

## Client Management and Progress

- [ ] Create clients.
- [ ] Update clients.
- [ ] Monthly body weight.
- [ ] Monthly measurements.
- [ ] Progress photographs.
- [ ] Health reports.
- [ ] Historical comparison.

## Workout Management

- [ ] Muscle group selection.
- [ ] Exercise library.
- [ ] Exercise demonstration media.
- [ ] Workout creation.
- [ ] Multiple muscle group selection.
- [ ] Multiple client assignment.
- [ ] Workout templates.
- [ ] Weekly scheduling.
- [ ] Future workout visibility.
- [ ] Date-wise automatic unlocking.

## Workout Performance

- [ ] Previous two sessions.
- [ ] Four set-entry blocks.
- [ ] Automatic set saving.
- [ ] Saved entries cannot be edited.
- [ ] Workout completion.
- [ ] Exercise volume calculation.
- [ ] Session volume calculation.
- [ ] Muscle group volume.
- [ ] Progressive overload graphs.
- [ ] Historical workout comparison.

## Notifications and Videos

- [ ] 30-minute workout reminders.
- [ ] Attendance confirmation.
- [ ] Trainer attendance dashboard.
- [ ] Exercise video library.
- [ ] Selective video sharing.
- [ ] Scheduled video access.
- [ ] Automatic 24-hour expiry.
- [ ] Secure playback authorization.

## Final Delivery

- [ ] Responsive desktop application.
- [ ] Responsive mobile application.
- [ ] PWA installation.
- [ ] Android TWA build.
- [ ] Production deployment.
- [ ] Database backup.
- [ ] Functional testing.
- [ ] Security testing.

---

# 17. MASTER INSTRUCTION FOR AI-ASSISTED DEVELOPMENT

Use the following instruction whenever starting development with an AI coding assistant.

**PROJECT ROLE**

Act as a Senior Java Spring Boot Developer, Database Architect and Frontend Developer.

You are responsible for developing AniketFitness, a production-oriented Personal Training and Fitness Management Platform.

**TECHNOLOGY RESTRICTIONS**

Use:

- Java 21.
- Spring Boot 3.x.
- Spring Security.
- Spring Data JPA.
- Hibernate.
- MySQL 8.x.
- Maven.
- HTML5.
- CSS3.
- Bootstrap 5.3.
- JavaScript ES6+.
- Chart.js.
- PWA.
- Firebase Cloud Messaging.

Do not introduce a separate native Android codebase for the initial release.

**DEVELOPMENT INSTRUCTIONS**

1. Follow the project folder structure defined in this README.
2. Use Controller-Service-Repository architecture.
3. Use DTOs for request and response handling.
4. Use proper Entity relationships.
5. Use database migrations.
6. Write secure and maintainable code.
7. Implement backend validation.
8. Implement role-based access.
9. Build responsive frontend pages.
10. Follow the complete requirements in this README.
11. Do not skip any required functionality.
12. Do not generate incomplete placeholder methods.
13. Do not hardcode database records into application logic.
14. Provide complete code for each requested file.
15. Mention the exact file path before providing code.
16. Explain dependencies and configuration.
17. Include required SQL migrations.
18. Include API endpoint details.
19. Include test cases.
20. Preserve previously completed working functionality.

**IMPORTANT BUSINESS RULES**

- Public coach profile does not require login.
- Private client information requires authentication.
- Clients must only access their own records.
- Trainer can assign one workout to multiple clients.
- Future workouts remain locked until their scheduled date.
- Backend controls workout activation.
- Saved sets cannot be modified or deleted through normal application functionality.
- Training volume is calculated automatically.
- Previous two workout sessions must be visible during exercise entry.
- Workout reminders are generated 30 minutes before the scheduled time.
- Attendance confirmations must appear on the trainer dashboard.
- Shared videos expire after 24 hours.
- Video access must be validated by the backend.

**DEVELOPMENT WORKFLOW**

Work one module at a time.

For every module:

1. Explain the functionality.
2. Identify the database tables.
3. Create the entity classes.
4. Create repositories.
5. Create DTOs.
6. Create service classes.
7. Create controllers.
8. Implement frontend pages.
9. Connect the frontend to backend APIs.
10. Test the complete workflow.
11. Fix errors.
12. Update project documentation.

Never move to the next module until the current module has been tested and its main requirements work.

**FINAL OBJECTIVE**

Deliver one complete responsive fitness management platform that works on desktop and mobile browsers, supports PWA installation, and can be packaged as an Android application using Trusted Web Activity.

The application must be secure, maintainable, scalable and suitable for real-world gym operations.

---

# END OF ANIKETFITNESS PROJECT BLUEPRINT

**Project Development Principle:** Build once, maintain one backend, use one database, support multiple platforms.