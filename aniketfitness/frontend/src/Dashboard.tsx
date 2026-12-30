import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import BrandLogo from "./BrandLogo";
import Icon from "./components/Icon";
import {
  clearAllOfflineData,
  enqueueMutation,
  flushOfflineQueue,
  isNetworkError,
  loadSnapshot,
  onOfflineQueueChange,
  saveSnapshot,
  SNAPSHOT_KEYS,
} from "./utils/offlineStore";
import { canShowIosInstallGuide } from "./utils/iosPwa";
import {
  calculateAgeFromDob,
  loadExtendedProfile,
  saveExtendedProfile,
} from "./utils/profileStorage";

type ExerciseItem = {
  exerciseId: string;
  name: string;
  muscleGroup?: string;
  targetSets: number;
  targetReps: number;
  targetRepsLabel?: string;
  targetWeightKg: number;
  restSeconds?: number;
  coachNotes?: string;
  loggedToday?: boolean;
  loggedSets?: number;
  loggedReps?: number;
  loggedWeightKg?: number;
  photoUrl?: string | null;
};

type SharedVideo = {
  shareId: string;
  videoId: string;
  title: string;
  muscleGroup: string | null;
  youtubeId?: string;
  youtubeVideoId?: string;
  sharedAt: string;
  expiresAt: string;
  active: boolean;
};

type ScheduleItem = {
  scheduleId: string;
  planTitle: string;
  dateLabel: string;
  timeLabel: string;
  durationMin: number;
  status: string;
  clientNote: string;
  isToday: number | boolean;
  isFuture: number | boolean;
};

type WorkoutHistoryItem = {
  sessionId: string;
  title: string;
  dateLabel: string;
  exerciseCount: number;
  totalSets: number;
  totalVolumeKg: number;
  exercises?: {
    name: string;
    sets: number;
    reps: number;
    weightKg: number;
  }[];
};

type MeasurementItem = {
  id: string;
  weightKg: number | null;
  armsCm: number | null;
  chestCm: number | null;
  waistCm: number | null;
  hipsCm: number | null;
  thighsCm: number | null;
  dateLabel: string;
};

type AssetItem = {
  id: string;
  label: string;
  fileName: string;
  dateLabel: string;
  downloadUrl: string;
};

type NotificationItem = {
  id: string;
  kind: string;
  title: string;
  body: string;
  targetUrl?: string;
  isRead: number | boolean;
  createdAtLabel: string;
};

type DashboardData = {
  user: {
    id: string;
    fullName: string;
    firstName: string;
    email: string;
    phone?: string;
    whatsappNumber?: string;
    dob?: string;
    houseNo?: string;
    buildingName?: string;
    street?: string;
    area?: string;
    city?: string;
    age: number | null;
    heightCm?: number | null;
    sex?: string;
    goals?: string;
    medicalNotes?: string;
    initials: string;
    memberCode: string;
    avatarUrl: string | null;
    role: string;
  };
  today: {
    dateLabel: string;
    greeting: string;
    readiness: string;
  };
  membership: {
    active: boolean;
    state?: string;
    planName: string;
    badge: string;
    daysLeft?: number | null;
    inGracePeriod?: boolean;
    overdueDays?: number;
    graceDays?: number;
    graceDaysLeft?: number;
    delayedPayment?: boolean;
    delayDays?: number;
    delayNote?: string;
    endDateLabel?: string | null;
    baseEndDateLabel?: string | null;
    graceEndDateLabel?: string | null;
    delayUntilLabel?: string | null;
    lastPaidLabel: string;
    validUntilLabel: string;
  };
  coach: {
    name: string;
    handle: string;
    email?: string;
    phone?: string;
    avatarUrl?: string | null;
    initials: string;
  };
  todayWorkout: {
    scheduleId: string;
    planId: string;
    title: string;
    subtitle: string;
    durationMin: number;
    scheduleTime: string;
    status: string;
    alreadySubmitted: boolean;
    completedExercises: number;
    totalExercises: number;
    exercises: ExerciseItem[];
    upcomingWorkout?: {
      scheduleId: string;
      title: string;
      dateLabel: string;
      durationMin: number;
      status: string;
      notes?: string;
      exercises?: { name: string; targetSets: number; targetRepsLabel: string }[];
    } | null;
  };
  progress: {
    goalPercent: number;
    todayVolumeKg: number;
    todaySets: number;
    streakDays: number;
    currentWeightKg: number | null;
    weightDeltaKg: number | null;
    weightHistory: { id: string; weightKg: number; dateLabel: string }[];
    totalSessions: number;
    totalVolumeKg: number;
    measurementCount: number;
    lastMeasurementLabel: string;
    photoCount: number;
    reportCount: number;
    lastReportLabel: string;
    monthAttendanceDays?: number;
    daysElapsedInMonth?: number;
    attendancePct?: number;
  };
  videos: SharedVideo[];
  schedule: ScheduleItem[];
  workoutHistory: WorkoutHistoryItem[];
  measurements: MeasurementItem[];
  photos: AssetItem[];
  reports: AssetItem[];
  notifications: NotificationItem[];
  windowOpen: boolean;
  nextWindowOpenLabel?: string;
};

type ModalType =
  | null
  | "notifications"
  | "schedule"
  | "history"
  | "measurements"
  | "photos"
  | "reports"
  | "coach"
  | "memberInfo"
  | "payments"
  | "videoPlayer";

const quickActions = [
  { label: "Schedule", icon: "calendar", modal: "schedule" as ModalType },
  { label: "Measure", icon: "ruler", modal: "measurements" as ModalType },
  { label: "Photos", icon: "image", modal: "photos" as ModalType },
  { label: "Reports", icon: "chart", modal: "reports" as ModalType },
];

const navItems = [
  { label: "Home", icon: "home" },
  { label: "Workout", icon: "dumbbell" },
  { label: "Progress", icon: "trend" },
  { label: "Videos", icon: "play" },
  { label: "Profile", icon: "user" },
];

async function getCsrfToken(): Promise<string> {
  const csrfRes = await fetch("/auth/csrf-token", { credentials: "same-origin" });
  const csrf = (await csrfRes.json()) as { token?: string };
  if (!csrfRes.ok || !csrf.token) throw new Error("Session expired. Please sign in again.");
  return csrf.token;
}

async function postJson(url: string, body?: unknown, label = "Update") {
  const allowQueue = url !== "/api/client/logout";
  if (allowQueue && !navigator.onLine) {
    await enqueueMutation({ url, method: "POST", body, label });
    return {
      queued: true,
      message: "Saved offline — will sync automatically when you're online.",
    } as Record<string, unknown>;
  }
  try {
    const token = await getCsrfToken();
    const res = await fetch(url, {
      method: "POST",
      credentials: "same-origin",
      headers: {
        "Content-Type": "application/json",
        "X-CSRF-TOKEN": token,
      },
      body: body !== undefined ? JSON.stringify(body) : "{}",
    });
    const data = (await res.json().catch(() => ({}))) as Record<string, unknown>;
    if (!res.ok) {
      throw new Error((data.message as string) || "Request failed.");
    }
    return data;
  } catch (err) {
    if (allowQueue && isNetworkError(err)) {
      await enqueueMutation({ url, method: "POST", body, label });
      return {
        queued: true,
        message: "Saved offline — will sync automatically when you're online.",
      } as Record<string, unknown>;
    }
    throw err;
  }
}

async function postForm(url: string, formData: FormData) {
  const token = await getCsrfToken();
  const res = await fetch(url, {
    method: "POST",
    credentials: "same-origin",
    headers: {
      "X-CSRF-TOKEN": token,
    },
    body: formData,
  });
  const data = (await res.json().catch(() => ({}))) as Record<string, unknown>;
  if (!res.ok) {
    throw new Error((data.message as string) || "Upload failed.");
  }
  return data;
}

async function compressImageFile(
  file: File,
  maxDim = 1600,
  targetMaxBytes = 180 * 1024
): Promise<File> {
  if (!file.type.startsWith("image/")) return file;
  try {
    const bitmap = await createImageBitmap(file);
    let { width, height } = bitmap;
    if (width > maxDim || height > maxDim) {
      const ratio = Math.min(maxDim / width, maxDim / height);
      width = Math.max(1, Math.round(width * ratio));
      height = Math.max(1, Math.round(height * ratio));
    }
    const canvas = document.createElement("canvas");
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext("2d");
    if (!ctx) {
      bitmap.close();
      return file;
    }
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(0, 0, width, height);
    ctx.drawImage(bitmap, 0, 0, width, height);
    bitmap.close();

    const toBlob = (q: number) =>
      new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, "image/jpeg", q));

    let bestBlob = await toBlob(0.8);
    for (let q = 0.72; q >= 0.54 && bestBlob && bestBlob.size > targetMaxBytes; q -= 0.08) {
      const candidate = await toBlob(q);
      if (candidate && candidate.size < bestBlob.size) {
        bestBlob = candidate;
      }
    }
    if (bestBlob && bestBlob.size > 0 && bestBlob.size < file.size) {
      const outName = file.name.replace(/\.[^.]+$/, "") + ".jpg";
      return new File([bestBlob], outName, { type: "image/jpeg" });
    }
  } catch {
    // Fall back to original file if browser cannot decode it
  }
  return file;
}

function resolveInitialRoute(): { nav: string; modal: ModalType } {
  const path = window.location.pathname;
  if (path === "/client/workout-session") return { nav: "Workout", modal: null };
  if (path === "/client/workout-schedule") return { nav: "Home", modal: "schedule" };
  if (path === "/client/my-progress" || path === "/client/attendance") return { nav: "Progress", modal: null };
  if (path === "/client/measurements") return { nav: "Progress", modal: "measurements" };
  if (path === "/client/progress-photos") return { nav: "Progress", modal: "photos" };
  if (path === "/client/health-reports") return { nav: "Progress", modal: "reports" };
  if (path === "/client/shared-videos") return { nav: "Videos", modal: null };
  if (path === "/client/profile") return { nav: "Profile", modal: null };
  return { nav: "Home", modal: null };
}

export default function Dashboard({
  dark,
  onToggleDark,
  onLogout,
  canInstall,
  onInstall,
}: {
  dark: boolean;
  onToggleDark: () => void;
  onLogout: () => void;
  canInstall: boolean;
  onInstall: () => Promise<boolean>;
}) {
  const initialRoute = resolveInitialRoute();
  const [activeNav, setActiveNav] = useState(initialRoute.nav);
  const [toast, setToast] = useState("");
  const [data, setData] = useState<DashboardData | null>(() =>
    loadSnapshot<DashboardData>(SNAPSHOT_KEYS.CLIENT_DASHBOARD)
  );
  const [loading, setLoading] = useState(() => !loadSnapshot(SNAPSHOT_KEYS.CLIENT_DASHBOARD));
  const [isOnline, setIsOnline] = useState<boolean>(() => navigator.onLine);
  const [queuedCount, setQueuedCount] = useState(0);
  const [syncingQueue, setSyncingQueue] = useState(false);
  const [error, setError] = useState("");
  const [completed, setCompleted] = useState<number[]>([]);
  const [exerciseInputs, setExerciseInputs] = useState<
    Record<string, { sets: string; reps: string; weightKg: string }>
  >({});
  const [submittingWorkout, setSubmittingWorkout] = useState(false);
  const [modal, setModal] = useState<ModalType>(initialRoute.modal);
  const [lightboxPhoto, setLightboxPhoto] = useState<{ url: string; label: string; dateLabel?: string } | null>(null);

  const modalRef = useRef(modal);
  modalRef.current = modal;
  const lightboxRef = useRef(lightboxPhoto);
  lightboxRef.current = lightboxPhoto;

  const openLightbox = (photo: { url: string; label: string; dateLabel?: string }) => {
    setLightboxPhoto(photo);
    window.history.pushState({ aniketOverlay: "photo" }, "");
  };

  const closeLightbox = () => {
    if (window.history.state?.aniketOverlay === "photo") {
      window.history.back();
    } else {
      setLightboxPhoto(null);
    }
  };

  const closeModal = () => {
    if (window.history.state?.aniketOverlay === "modal") {
      window.history.back();
    } else {
      setModal(null);
    }
  };

  useEffect(() => {
    if (modal && window.history.state?.aniketOverlay !== "modal" && window.history.state?.aniketOverlay !== "photo") {
      window.history.pushState({ aniketOverlay: "modal" }, "");
    }
  }, [modal]);

  useEffect(() => {
    const onPopState = () => {
      if (lightboxRef.current) {
        setLightboxPhoto(null);
        return;
      }
      if (modalRef.current) {
        setModal(null);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      if (lightboxRef.current) {
        closeLightbox();
      } else if (modalRef.current) {
        closeModal();
      }
    };
    window.addEventListener("popstate", onPopState);
    window.addEventListener("keydown", onKeyDown);
    return () => {
      window.removeEventListener("popstate", onPopState);
      window.removeEventListener("keydown", onKeyDown);
    };
  }, []);
  const [playingVideo, setPlayingVideo] = useState<{ title: string; youtubeId: string } | null>(null);

  // Forms inside Progress & Modals
  const [weightInput, setWeightInput] = useState("");
  const [savingWeight, setSavingWeight] = useState(false);

  const [measForm, setMeasForm] = useState({
    chestCm: "",
    waistCm: "",
    armsCm: "",
    hipsCm: "",
    thighsCm: "",
  });
  const [savingMeas, setSavingMeas] = useState(false);

  const [reportFile, setReportFile] = useState<File | null>(null);
  const [reportNote, setReportNote] = useState("");
  const [uploadingReport, setUploadingReport] = useState(false);
  const reportInputRef = useRef<HTMLInputElement | null>(null);

  const [photoFile, setPhotoFile] = useState<File | null>(null);
  const [photoPreviewUrl, setPhotoPreviewUrl] = useState<string | null>(null);
  const [photoView, setPhotoView] = useState("Front View");
  const [uploadingPhoto, setUploadingPhoto] = useState(false);
  const photoInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (!photoFile) {
      setPhotoPreviewUrl(null);
      return;
    }
    const url = URL.createObjectURL(photoFile);
    setPhotoPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [photoFile]);

  const [profileForm, setProfileForm] = useState({
    fullName: "",
    dob: "",
    age: "",
    phone: "",
    whatsappNumber: "",
    heightCm: "",
    sex: "",
    houseNo: "",
    buildingName: "",
    street: "",
    area: "",
    city: "",
    goals: "",
    medicalNotes: "",
  });
  const [savingProfile, setSavingProfile] = useState(false);

  const [payAmount, setPayAmount] = useState("");
  const [showQr, setShowQr] = useState(false);
  const [dueBannerDismissed, setDueBannerDismissed] = useState(false);
  const [uploadingAvatar, setUploadingAvatar] = useState(false);
  const avatarInputRef = useRef<HTMLInputElement | null>(null);
  const [pushStatus, setPushStatus] = useState<"unsupported" | "default" | "granted" | "denied">(() => {
    if (typeof window === "undefined" || !("Notification" in window) || !("serviceWorker" in navigator)) {
      return "unsupported";
    }
    return Notification.permission;
  });
  const [subscribingPush, setSubscribingPush] = useState(false);

  const toastTimerRef = useRef<number | null>(null);

  const announce = useCallback((message: string) => {
    setToast(message);
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    toastTimerRef.current = window.setTimeout(() => {
      setToast("");
      toastTimerRef.current = null;
    }, 2600);
  }, []);

  const fetchDashboard = useCallback(async () => {
    try {
      const res = await fetch("/api/client/dashboard", { credentials: "same-origin" });
      if (res.status === 401) {
        onLogout();
        return;
      }
      if (!res.ok) {
        throw new Error("Could not load dashboard data.");
      }
      const json = (await res.json()) as DashboardData;
      saveSnapshot(SNAPSHOT_KEYS.CLIENT_DASHBOARD, json);
      setData(json);
      setExerciseInputs((prev) => {
        const next: Record<string, { sets: string; reps: string; weightKg: string }> = {};
        for (const ex of json.todayWorkout.exercises) {
          next[ex.exerciseId] = prev[ex.exerciseId] ?? {
            sets: String(ex.loggedSets ?? ex.targetSets ?? 3),
            reps: String(ex.loggedReps ?? ex.targetReps ?? 10),
            weightKg: String(ex.loggedWeightKg ?? ex.targetWeightKg ?? 0),
          };
        }
        return next;
      });
      const savedExt = loadExtendedProfile(json.user.email || "");
      setProfileForm({
        fullName: json.user.fullName || "",
        dob: json.user.dob || savedExt.dob || "",
        age: json.user.age != null ? String(json.user.age) : "",
        phone: json.user.phone || savedExt.contactNumber || "",
        whatsappNumber: json.user.whatsappNumber || savedExt.whatsappNumber || json.user.phone || "",
        heightCm: json.user.heightCm != null ? String(json.user.heightCm) : "",
        sex: json.user.sex || savedExt.gender || "",
        houseNo: json.user.houseNo || savedExt.houseNo || "",
        buildingName: json.user.buildingName || savedExt.buildingName || "",
        street: json.user.street || savedExt.street || "",
        area: json.user.area || savedExt.area || "",
        city: json.user.city || savedExt.city || "",
        goals: json.user.goals || "",
        medicalNotes: json.user.medicalNotes || "",
      });
      setError("");
    } catch (err) {
      const cached = loadSnapshot<DashboardData>(SNAPSHOT_KEYS.CLIENT_DASHBOARD);
      if (cached) {
        setData(cached);
        setError("");
      } else {
        setError(err instanceof Error ? err.message : "Network error loading dashboard.");
      }
    } finally {
      setLoading(false);
    }
  }, [onLogout]);

  useEffect(() => {
    fetchDashboard();
  }, [fetchDashboard]);

  useEffect(() => {
    const unsub = onOfflineQueueChange((count, syncing) => {
      setQueuedCount(count);
      setSyncingQueue(syncing);
    });
    const runSync = async () => {
      const result = await flushOfflineQueue();
      if (result.synced > 0) {
        announce(`Synced ${result.synced} offline change${result.synced === 1 ? "" : "s"}!`);
        await fetchDashboard();
      }
    };
    const handleOnline = () => {
      setIsOnline(true);
      void runSync();
    };
    const handleOffline = () => setIsOnline(false);
    const handleSwMsg = (e: MessageEvent) => {
      if (e.data?.type === "AF_FLUSH_QUEUE") void runSync();
    };
    window.addEventListener("online", handleOnline);
    window.addEventListener("offline", handleOffline);
    navigator.serviceWorker?.addEventListener("message", handleSwMsg);
    if (navigator.onLine) {
      void runSync();
    }
    return () => {
      unsub();
      window.removeEventListener("online", handleOnline);
      window.removeEventListener("offline", handleOffline);
      navigator.serviceWorker?.removeEventListener("message", handleSwMsg);
    };
  }, [announce, fetchDashboard]);

  const handleWorkoutSubmit = async () => {
    if (!data || completed.length === 0 || submittingWorkout) return;
    setSubmittingWorkout(true);
    try {
      const payload = {
        scheduleId: data.todayWorkout.scheduleId,
        planId: data.todayWorkout.planId,
        exercises: data.todayWorkout.exercises.map((ex, idx) => {
          const entry = exerciseInputs[ex.exerciseId];
          const sets = Math.max(1, Math.min(20, parseInt(entry?.sets || String(ex.targetSets || 3), 10) || 3));
          const reps = Math.max(0, Math.min(1000, parseInt(entry?.reps || String(ex.targetReps || 10), 10) || 10));
          const parsedWeight = parseFloat(entry?.weightKg ?? String(ex.targetWeightKg ?? 0));
          const weightKg = Number.isFinite(parsedWeight) && parsedWeight >= 0 ? parsedWeight : 0;
          return {
            exerciseId: ex.exerciseId,
            sets,
            reps,
            weightKg,
            completed: completed.includes(idx),
          };
        }),
      };
      const res = await postJson("/client/workout-session/submit", payload, "Workout submit");
      announce((res.message as string) || "Workout saved!");
      if (res.queued) {
        setData((prev) => {
          if (!prev) return prev;
          const next = {
            ...prev,
            todayWorkout: {
              ...prev.todayWorkout,
              alreadySubmitted: true,
              completedExercises: completed.length,
            },
          };
          saveSnapshot(SNAPSHOT_KEYS.CLIENT_DASHBOARD, next);
          return next;
        });
        setCompleted([]);
        return;
      }
      setCompleted([]);
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Failed to submit workout.");
    } finally {
      setSubmittingWorkout(false);
    }
  };

  const syncPushSubscription = useCallback(async () => {
    if (!("serviceWorker" in navigator) || !("PushManager" in window)) return false;
    const keyRes = await fetch("/api/client/push/vapid-key", { credentials: "same-origin" });
    if (!keyRes.ok) return false;
    const keyJson = (await keyRes.json()) as { enabled?: boolean; publicKey?: string };
    if (!keyJson.enabled || !keyJson.publicKey) return false;

    const reg = await navigator.serviceWorker.register("/service-worker.js");
    await navigator.serviceWorker.ready;
    let sub = await reg.pushManager.getSubscription();
    if (!sub) {
      const padding = "=".repeat((4 - (keyJson.publicKey.length % 4)) % 4);
      const base64 = (keyJson.publicKey + padding).replace(/-/g, "+").replace(/_/g, "/");
      const rawData = window.atob(base64);
      const appServerKey = new Uint8Array(rawData.length);
      for (let i = 0; i < rawData.length; i++) appServerKey[i] = rawData.charCodeAt(i);
      sub = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: appServerKey });
    }
    await postJson("/api/client/push/subscribe", sub.toJSON());
    return true;
  }, []);

  useEffect(() => {
    if (pushStatus === "granted") {
      syncPushSubscription().catch(() => {});
    }
  }, [pushStatus, syncPushSubscription]);

  const handleEnablePush = async () => {
    if (pushStatus === "unsupported") {
      if (canShowIosInstallGuide()) {
        announce("On iPhone, add AniketFitness to your Home Screen first to enable alerts.");
        await onInstall();
      } else {
        announce("Push notifications are not supported on this browser.");
      }
      return;
    }
    setSubscribingPush(true);
    try {
      const perm = await Notification.requestPermission();
      setPushStatus(perm);
      if (perm === "granted") {
        const ok = await syncPushSubscription();
        announce(ok ? "Push notifications enabled!" : "Push service unavailable.");
      } else {
        announce("Notification permission was not granted.");
      }
    } catch {
      announce("Could not enable push notifications.");
    } finally {
      setSubscribingPush(false);
    }
  };

  const handleAvatarUpload = async (file: File | null) => {
    if (!file) return;
    setUploadingAvatar(true);
    try {
      const form = new FormData();
      form.append("file", file);
      const res = await postForm("/api/client/avatar", form);
      announce((res.message as string) || "Profile photo updated");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not upload profile photo.");
    } finally {
      setUploadingAvatar(false);
      if (avatarInputRef.current) avatarInputRef.current.value = "";
    }
  };

  const handleWeightSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const val = parseFloat(weightInput);
    if (Number.isNaN(val) || val < 20 || val > 350) {
      announce("Enter a valid weight (20–350 kg)");
      return;
    }
    setSavingWeight(true);
    try {
      const res = await postJson("/api/client/progress/weight", { weightKg: val });
      announce((res.message as string) || "Weight logged");
      setWeightInput("");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not save weight.");
    } finally {
      setSavingWeight(false);
    }
  };

  const handleMeasurementSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const hasAny = Object.values(measForm).some((val) => val.trim() !== "");
    if (!hasAny) {
      announce("Enter at least one measurement value");
      return;
    }
    setSavingMeas(true);
    try {
      const res = await postJson("/api/client/measurements", measForm);
      announce((res.message as string) || "Measurements saved");
      setMeasForm({ chestCm: "", waistCm: "", armsCm: "", hipsCm: "", thighsCm: "" });
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not save measurements.");
    } finally {
      setSavingMeas(false);
    }
  };

  const handleDeleteMeasurement = async (id: string) => {
    try {
      await postJson(`/api/client/measurements/${id}/delete`);
      announce("Measurement removed");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not delete measurement.");
    }
  };

  const handleReportUpload = async (e: FormEvent) => {
    e.preventDefault();
    if (!reportFile) {
      announce("Choose a report file first");
      return;
    }
    if (reportFile.size > 10 * 1024 * 1024) {
      announce("File must be 10 MB or smaller");
      return;
    }
    setUploadingReport(true);
    try {
      const readyFile = reportFile.type.startsWith("image/")
        ? await compressImageFile(reportFile)
        : reportFile;
      const fd = new FormData();
      fd.append("file", readyFile);
      fd.append("reportNote", reportNote.trim() || "Health Report");
      const res = await postForm("/api/client/reports", fd);
      announce((res.message as string) || "Health report uploaded");
      setReportFile(null);
      setReportNote("");
      if (reportInputRef.current) reportInputRef.current.value = "";
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Upload failed.");
    } finally {
      setUploadingReport(false);
    }
  };

  const handleDeleteReport = async (id: string) => {
    try {
      await postJson(`/api/client/reports/${id}/delete`);
      announce("Health report deleted");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not delete report.");
    }
  };

  const handlePhotoUpload = async (e: FormEvent) => {
    e.preventDefault();
    if (!photoFile) {
      announce("Choose a photo first");
      return;
    }
    if (!photoFile.type.startsWith("image/")) {
      announce("Please choose a valid image file (JPG, PNG, WEBP)");
      return;
    }
    if (photoFile.size > 10 * 1024 * 1024) {
      announce("Photo must be 10 MB or smaller");
      return;
    }
    setUploadingPhoto(true);
    try {
      const compressedPhoto = await compressImageFile(photoFile);
      const fd = new FormData();
      fd.append("file", compressedPhoto);
      fd.append("viewLabel", photoView);
      const res = await postForm("/api/client/photos", fd);
      announce((res.message as string) || "Progress photo uploaded");
      setPhotoFile(null);
      if (photoInputRef.current) photoInputRef.current.value = "";
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Photo upload failed.");
    } finally {
      setUploadingPhoto(false);
    }
  };

  const handleDeletePhoto = async (id: string) => {
    try {
      await postJson(`/api/client/photos/${id}/delete`);
      announce("Progress photo deleted");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not delete photo.");
    }
  };

  const handlePlayVideo = (video: SharedVideo) => {
    if (!video.active) {
      announce("This shared video link has expired.");
      return;
    }
    const watchUrl = `/client/watch/${video.shareId}`;
    const win = window.open(watchUrl, "_blank", "noopener");
    if (!win) {
      window.location.href = watchUrl;
    }
  };

  const handleProfileSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (savingProfile) return;
    setSavingProfile(true);
    try {
      const emailKey = data?.user.email || "";
      saveExtendedProfile(emailKey, {
        dob: profileForm.dob,
        gender: profileForm.sex,
        contactNumber: profileForm.phone,
        whatsappNumber: profileForm.whatsappNumber,
        houseNo: profileForm.houseNo,
        buildingName: profileForm.buildingName,
        street: profileForm.street,
        area: profileForm.area,
        city: profileForm.city,
      });
      const res = await postJson("/api/client/profile", {
        fullName: profileForm.fullName,
        dob: profileForm.dob,
        age: profileForm.age,
        phone: profileForm.phone,
        whatsappNumber: profileForm.whatsappNumber,
        heightCm: profileForm.heightCm,
        sex: profileForm.sex,
        houseNo: profileForm.houseNo,
        buildingName: profileForm.buildingName,
        street: profileForm.street,
        area: profileForm.area,
        city: profileForm.city,
        goals: profileForm.goals,
        medicalNotes: profileForm.medicalNotes,
      });
      announce((res.message as string) || "Profile updated");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not update profile.");
    } finally {
      setSavingProfile(false);
    }
  };

  const handleScheduleUpdate = async (scheduleId: string, status: "CONFIRMED" | "UNAVAILABLE") => {
    try {
      const res = await postJson(`/api/client/schedule/${scheduleId}/update`, { status, clientNote: "" }, "Schedule status");
      announce((res.message as string) || "Schedule updated");
      if (res.queued) {
        setData((prev) => {
          if (!prev) return prev;
          const next = {
            ...prev,
            schedule: prev.schedule.map((s) =>
              s.scheduleId === scheduleId ? { ...s, status } : s
            ),
          };
          saveSnapshot(SNAPSHOT_KEYS.CLIENT_DASHBOARD, next);
          return next;
        });
        return;
      }
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not update schedule.");
    }
  };

  const handleOpenNotifications = async () => {
    setModal("notifications");
    const hasUnread = data?.notifications.some((n) => !n.isRead);
    if (hasUnread) {
      try {
        await postJson("/api/client/notifications/read");
        await fetchDashboard();
      } catch {
        // Ignore read-receipt failure
      }
    }
  };

  const handleLogout = async () => {
    try {
      await postJson("/api/client/logout");
    } catch {
      // Proceed to client-side logout
    }
    await clearAllOfflineData();
    onLogout();
  };

  if (loading) {
    return (
      <div className={dark ? "app dark" : "app light"}>
        <main className="phone-shell dashboard-loading">
          <div className="loading-spinner" />
          <p>Loading your fitness dashboard...</p>
        </main>
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className={dark ? "app dark" : "app light"}>
        <main className="phone-shell dashboard-loading">
          <p>{error || "Unable to load dashboard."}</p>
          <button className="screen-primary" onClick={fetchDashboard}>
            <span>Retry</span>
            <Icon name="arrow" size={16} />
          </button>
        </main>
      </div>
    );
  }

  const { user, today, membership, coach, todayWorkout, progress, videos, notifications } = data;
  const unreadCount = notifications.filter((n) => !n.isRead).length;
  const goalRingCirc = 270.18; // 2 * PI * 43
  const goalOffset = goalRingCirc * (1 - Math.min(100, Math.max(0, progress.goalPercent)) / 100);

  const workoutPct =
    todayWorkout.totalExercises > 0
      ? Math.round(
          ((todayWorkout.alreadySubmitted ? todayWorkout.totalExercises : todayWorkout.completedExercises) * 100) /
            todayWorkout.totalExercises
        )
      : todayWorkout.alreadySubmitted
      ? 100
      : 0;
  const compactRingCirc = 169.65; // 2 * PI * 27
  const compactRingOffset = compactRingCirc * (1 - Math.min(100, Math.max(0, workoutPct)) / 100);

  const activeVideos = videos.filter((v) => v.active);
  const featuredVideo = activeVideos[0] ?? videos[0] ?? null;

  const weights = progress.weightHistory.slice(-6);
  const minW = weights.length ? Math.min(...weights.map((w) => Number(w.weightKg))) : 0;
  const maxW = weights.length ? Math.max(...weights.map((w) => Number(w.weightKg))) : 100;
  const weightRange = Math.max(1, maxW - minW);
  const showDueBanner =
    membership.active &&
    !dueBannerDismissed &&
    (Boolean(membership.inGracePeriod) ||
      Boolean(membership.delayedPayment) ||
      (membership.daysLeft != null && membership.daysLeft >= 0 && membership.daysLeft <= 5));

  return (
    <div className={dark ? "app dark" : "app light"}>
      <main className="phone-shell">
        {showDueBanner && (
          <div
            className={`due-slide-banner ${
              membership.inGracePeriod
                ? "is-overdue"
                : membership.delayedPayment
                ? "is-delay"
                : ""
            }`}
            role="status"
            aria-live="polite"
          >
            <div className="due-slide-copy">
              <strong>
                {membership.inGracePeriod
                  ? `Overdue · Grace day ${membership.overdueDays ?? 1} of ${membership.graceDays ?? 2}`
                  : membership.delayedPayment
                  ? `Delay Payment active (+${membership.delayDays ?? 0}d)`
                  : membership.daysLeft === 0
                  ? "Membership due today"
                  : `Membership due in ${membership.daysLeft} day${membership.daysLeft === 1 ? "" : "s"}`}
              </strong>
              <small>
                {membership.inGracePeriod
                  ? `Your plan is overdue. Access closes after ${membership.graceEndDateLabel || membership.endDateLabel}. Please pay now.`
                  : membership.delayedPayment
                  ? `Extended until ${membership.delayUntilLabel || membership.endDateLabel}${membership.delayNote ? ` — ${membership.delayNote}` : ""}. Please complete payment.`
                  : `Due on ${membership.endDateLabel || membership.validUntilLabel} (+${membership.graceDays ?? 2}d grace). Please renew to avoid interruption.`}
              </small>
            </div>
            <div className="due-slide-actions">
              <button
                type="button"
                className="due-renew-btn"
                onClick={() => setModal("payments")}
              >
                {membership.inGracePeriod || membership.delayedPayment ? "Pay Now" : "Renew"}
              </button>
              <button
                type="button"
                className="due-dismiss-btn"
                onClick={() => setDueBannerDismissed(true)}
                aria-label="Dismiss membership due reminder"
              >
                <Icon name="close" size={14} />
              </button>
            </div>
          </div>
        )}
        <header className="topbar">
          <BrandLogo />
          <div className="header-actions">
            {(!isOnline || queuedCount > 0 || syncingQueue) && (
              <span className={`offline-pill ${isOnline ? "is-syncing" : "is-offline"}`} role="status">
                {syncingQueue
                  ? `Syncing (${queuedCount})`
                  : !isOnline
                  ? queuedCount > 0
                    ? `Offline · ${queuedCount}`
                    : "Offline"
                  : `${queuedCount} queued`}
              </span>
            )}
            <button
              className="icon-button"
              onClick={onToggleDark}
              aria-label={dark ? "Switch to light mode" : "Switch to dark mode"}
              title={dark ? "Switch to Light Mode" : "Switch to Dark Mode"}
            >
              <Icon name={dark ? "sun" : "moon"} size={18} />
            </button>
            <button
              className="icon-button notification"
              onClick={handleOpenNotifications}
              aria-label="Notifications"
            >
              <Icon name="bell" size={18} />
              {unreadCount > 0 && <span className="notification-dot" />}
            </button>
            <button
              className="avatar profile-avatar"
              aria-label="Open profile"
              onClick={() => setActiveNav("Profile")}
            >
              {user.avatarUrl ? <img src={user.avatarUrl} alt={user.firstName} /> : user.initials}
            </button>
          </div>
        </header>

        {activeNav === "Home" && (
          <>
            <section className="greeting">
              <div>
                <p>{today.dateLabel}</p>
                <h1>
                  {today.greeting}, <strong>{user.firstName}</strong>
                </h1>
              </div>
              <div className={`readiness ${membership.active ? "is-active" : ""}`}>
                <span />
                {membership.active ? today.readiness : "Free Plan"}
              </div>
            </section>

            <section className="workout-card">
              <div className="workout-glow" />
              <div className="workout-topline">
                <div className="active-badge">
                  <span />{" "}
                  {todayWorkout.alreadySubmitted
                    ? "Completed today"
                    : todayWorkout.totalExercises > 0
                    ? "Active today"
                    : todayWorkout.upcomingWorkout
                    ? `Upcoming · ${todayWorkout.upcomingWorkout.dateLabel}`
                    : "Rest / Open"}
                </div>
                <span className="exercise-count">
                  <b>{todayWorkout.alreadySubmitted ? todayWorkout.totalExercises : todayWorkout.completedExercises}</b> /{" "}
                  {todayWorkout.totalExercises} exercises
                </span>
              </div>
              <div className="workout-body">
                <div className="workout-copy">
                  <span className="eyebrow">
                    {todayWorkout.totalExercises > 0 || !todayWorkout.upcomingWorkout
                      ? "Today’s workout"
                      : "Next scheduled workout"}
                  </span>
                  <h2>
                    {todayWorkout.totalExercises > 0 || !todayWorkout.upcomingWorkout
                      ? todayWorkout.title
                      : todayWorkout.upcomingWorkout.title}
                  </h2>
                  <p>
                    {todayWorkout.totalExercises > 0 || !todayWorkout.upcomingWorkout
                      ? todayWorkout.subtitle
                      : `Scheduled for ${todayWorkout.upcomingWorkout.dateLabel} · ${todayWorkout.upcomingWorkout.durationMin} min`}
                  </p>
                  <div className="workout-meta">
                    <span>
                      {todayWorkout.durationMin > 0
                        ? `${todayWorkout.durationMin} min`
                        : todayWorkout.upcomingWorkout
                        ? `${todayWorkout.upcomingWorkout.durationMin} min`
                        : "Open Schedule"}
                    </span>
                    <i />
                    <span>
                      {todayWorkout.upcomingWorkout && todayWorkout.totalExercises === 0
                        ? todayWorkout.upcomingWorkout.dateLabel
                        : todayWorkout.scheduleTime}
                    </span>
                  </div>
                </div>
                <div className="activity-ring compact-ring" aria-label={`${workoutPct} percent workout complete`}>
                  <svg viewBox="0 0 64 64" aria-hidden="true">
                    <circle className="compact-ring-track" cx="32" cy="32" r="27" />
                    <circle
                      className="compact-ring-value"
                      cx="32"
                      cy="32"
                      r="27"
                      style={{ strokeDasharray: compactRingCirc, strokeDashoffset: compactRingOffset }}
                    />
                  </svg>
                  <div>
                    <span>{workoutPct}%</span>
                    <small>done</small>
                  </div>
                </div>
              </div>
              <button className="start-button" onClick={() => setActiveNav("Workout")}>
                <span>
                  <Icon name="bolt" size={18} />{" "}
                  {todayWorkout.alreadySubmitted
                    ? "View completed workout"
                    : todayWorkout.exercises.length > 0
                    ? "Start workout"
                    : "Open workout & schedule"}
                </span>
                <Icon name="arrow" size={18} />
              </button>
            </section>

            <section className="progress-section">
              <div className="section-heading">
                <div>
                  <span className="section-kicker">Performance</span>
                  <h2>Today’s Progress</h2>
                </div>
                <button onClick={() => setActiveNav("Progress")}>
                  View all <Icon name="arrow" size={15} />
                </button>
              </div>
              <div className="progress-card">
                <div className="activity-ring goal-ring" aria-label={`${progress.goalPercent} percent daily goal`}>
                  <svg viewBox="0 0 100 100" aria-hidden="true">
                    <circle className="ring-track" cx="50" cy="50" r="43" />
                    <circle
                      className="ring-value"
                      cx="50"
                      cy="50"
                      r="43"
                      style={{ strokeDasharray: goalRingCirc, strokeDashoffset: goalOffset }}
                    />
                  </svg>
                  <div>
                    <span>{progress.goalPercent}%</span>
                    <small>Daily goal</small>
                  </div>
                </div>
                <div className="stats">
                  <div className="stat">
                    <span className="stat-icon volume">
                      <Icon name="trend" size={17} />
                    </span>
                    <div>
                      <strong>{progress.todayVolumeKg.toLocaleString()} kg</strong>
                      <small>Today’s volume</small>
                    </div>
                  </div>
                  <div className="stat">
                    <span className="stat-icon sets">
                      <Icon name="check" size={17} />
                    </span>
                    <div>
                      <strong>{progress.todaySets} sets</strong>
                      <small>Completed today</small>
                    </div>
                  </div>
                  <div className="stat">
                    <span className="stat-icon streak">
                      <Icon name="flame" size={17} />
                    </span>
                    <div>
                      <strong>{progress.streakDays} days</strong>
                      <small>30-day active</small>
                    </div>
                  </div>
                </div>
              </div>
            </section>

            <section className="quick-section">
              <div className="section-heading compact">
                <div>
                  <span className="section-kicker">Shortcuts</span>
                  <h2>Quick Actions</h2>
                </div>
              </div>
              <div className="quick-grid">
                {quickActions.map((action) => (
                  <button key={action.label} onClick={() => setModal(action.modal)}>
                    <span>
                      <Icon name={action.icon} size={22} />
                    </span>
                    <small>{action.label}</small>
                  </button>
                ))}
              </div>
            </section>

            <section className="coach-card">
              <div className="avatar coach-avatar">
                {coach.avatarUrl ? <img src={coach.avatarUrl} alt={coach.name} /> : coach.initials}
                <span />
              </div>
              <div className="coach-info">
                <span>Your coach</span>
                <strong>{coach.name}</strong>
                <small>{coach.handle}</small>
              </div>
              <button
                type="button"
                onClick={() => {
                  const rawDigits = (coach.phone || "").replace(/\D/g, "");
                  const waNumber =
                    rawDigits.length === 10
                      ? `91${rawDigits}`
                      : rawDigits.length >= 11
                      ? rawDigits
                      : "918308387376";
                  window.open(`https://wa.me/${waNumber}`, "_blank", "noopener,noreferrer");
                }}
              >
                <Icon name="message" size={16} />
                Contact
              </button>
            </section>

            <section className="coach-card payment-shortcut-card">
              <div className="feature-icon">
                <Icon name="wallet" size={20} />
              </div>
              <div className="coach-info">
                <span>Payments &amp; Plan</span>
                <strong>{membership.planName}</strong>
                <small>{membership.active ? membership.validUntilLabel : "Pay via PhonePe, Paytm or Google Pay"}</small>
              </div>
              <button onClick={() => setModal("payments")}>
                <Icon name="wallet" size={16} />
                Pay Now
              </button>
            </section>
          </>
        )}

        {activeNav === "Workout" && (
          <section className="app-screen">
            <div className="screen-title">
              <span className="section-kicker">Assigned today</span>
              <div>
                <h1>{todayWorkout.title}</h1>
                <span>
                  {todayWorkout.alreadySubmitted
                    ? "Submitted"
                    : `${completed.length} of ${todayWorkout.totalExercises} complete`}
                </span>
              </div>
              <p>
                {todayWorkout.subtitle}
                {todayWorkout.durationMin > 0 ? ` · ${todayWorkout.durationMin} min` : ""}
              </p>
            </div>

            {todayWorkout.exercises.length === 0 ? (
              <div className="empty-card">
                <Icon name="calendar" size={32} />
                <h3>
                  {todayWorkout.upcomingWorkout
                    ? `Next: ${todayWorkout.upcomingWorkout.title}`
                    : "No exercises scheduled for today"}
                </h3>
                <p>
                  {todayWorkout.upcomingWorkout
                    ? `Scheduled by your coach for ${todayWorkout.upcomingWorkout.dateLabel} (${todayWorkout.upcomingWorkout.durationMin} min).`
                    : "Check your weekly workout schedule or view your past workout sessions."}
                </p>
                {todayWorkout.upcomingWorkout?.exercises && todayWorkout.upcomingWorkout.exercises.length > 0 && (
                  <div className="upcoming-preview-list">
                    {todayWorkout.upcomingWorkout.exercises.map((ex, i) => (
                      <span key={i} className="history-ex-chip">
                        {ex.name} · {ex.targetSets}×{ex.targetRepsLabel}
                      </span>
                    ))}
                  </div>
                )}
                <div className="empty-actions">
                  <button className="screen-primary" onClick={() => setModal("schedule")}>
                    <span>View Scheduled Workouts</span>
                    <Icon name="arrow" size={17} />
                  </button>
                  <button className="screen-secondary" onClick={() => setModal("history")}>
                    <span>Workout History ({progress.totalSessions})</span>
                    <Icon name="arrow" size={17} />
                  </button>
                </div>
              </div>
            ) : (
              <>
                <div className="screen-progress">
                  <span
                    style={{
                      width: `${
                        todayWorkout.alreadySubmitted
                          ? 100
                          : (completed.length / todayWorkout.exercises.length) * 100
                      }%`,
                    }}
                  />
                </div>
                <div className="exercise-list">
                  {todayWorkout.exercises.map((exercise, index) => {
                    const done = todayWorkout.alreadySubmitted || completed.includes(index);
                    const inputVals = exerciseInputs[exercise.exerciseId] ?? {
                      sets: String(exercise.targetSets || 3),
                      reps: String(exercise.targetReps || 10),
                      weightKg: String(exercise.targetWeightKg || 0),
                    };
                    const toggleExercise = () => {
                      if (todayWorkout.alreadySubmitted) return;
                      setCompleted(
                        done ? completed.filter((item) => item !== index) : [...completed, index]
                      );
                    };
                    return (
                      <div
                        key={exercise.exerciseId}
                        className={`exercise-row exercise-row--interactive ${done ? "done" : ""}`}
                      >
                        <button
                          type="button"
                          className="exercise-row-main"
                          disabled={todayWorkout.alreadySubmitted}
                          aria-pressed={done}
                          onClick={toggleExercise}
                          style={{ width: "100%", textAlign: "left" }}
                        >
                          <span className="exercise-number">
                            {done ? <Icon name="check" size={16} /> : String(index + 1).padStart(2, "0")}
                          </span>
                          <span className="exercise-info">
                            <strong>{exercise.name}</strong>
                            <small>
                              {exercise.targetSets} sets <i /> {exercise.targetRepsLabel || exercise.targetReps} reps
                              {exercise.restSeconds ? ` · ${exercise.restSeconds}s rest` : ""}
                              {exercise.muscleGroup ? ` · ${exercise.muscleGroup}` : ""}
                            </small>
                            {exercise.coachNotes && <em className="exercise-note">{exercise.coachNotes}</em>}
                          </span>
                          <span className="exercise-check">
                            <Icon name="check" size={15} />
                          </span>
                        </button>
                        {exercise.photoUrl && (
                          <div className="exercise-photo-row">
                            <button
                              type="button"
                              className="exercise-photo-preview-btn"
                              onClick={() => openLightbox({ url: exercise.photoUrl!, label: exercise.name })}
                            >
                              <img src={exercise.photoUrl} alt={`${exercise.name} form`} loading="lazy" />
                              <span>Tap to view exercise form</span>
                            </button>
                          </div>
                        )}

                        {todayWorkout.alreadySubmitted ? (
                          exercise.loggedToday && (
                            <div className="exercise-logged-pill">
                              Logged: {exercise.loggedSets} sets × {exercise.loggedReps} reps ·{" "}
                              {Number(exercise.loggedWeightKg ?? 0)} kg
                            </div>
                          )
                        ) : (
                          <div
                            className="exercise-log-inputs"
                            onClick={(e) => e.stopPropagation()}
                            onKeyDown={(e) => e.stopPropagation()}
                          >
                            <label>
                              <span>Sets</span>
                              <input
                                type="number"
                                min="1"
                                max="20"
                                value={inputVals.sets}
                                onChange={(e) =>
                                  setExerciseInputs((prev) => ({
                                    ...prev,
                                    [exercise.exerciseId]: { ...inputVals, sets: e.target.value },
                                  }))
                                }
                              />
                            </label>
                            <label>
                              <span>Reps</span>
                              <input
                                type="number"
                                min="1"
                                max="500"
                                value={inputVals.reps}
                                onChange={(e) =>
                                  setExerciseInputs((prev) => ({
                                    ...prev,
                                    [exercise.exerciseId]: { ...inputVals, reps: e.target.value },
                                  }))
                                }
                              />
                            </label>
                            <label>
                              <span>Weight (kg)</span>
                              <input
                                type="number"
                                step="0.5"
                                min="0"
                                max="500"
                                value={inputVals.weightKg}
                                onChange={(e) =>
                                  setExerciseInputs((prev) => ({
                                    ...prev,
                                    [exercise.exerciseId]: { ...inputVals, weightKg: e.target.value },
                                  }))
                                }
                              />
                            </label>
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
                <button
                  className="screen-primary"
                  disabled={todayWorkout.alreadySubmitted || completed.length === 0 || submittingWorkout}
                  onClick={handleWorkoutSubmit}
                >
                  <span>
                    <Icon name="check" size={18} />{" "}
                    {todayWorkout.alreadySubmitted
                      ? "Workout completed & locked"
                      : submittingWorkout
                      ? "Saving..."
                      : "Submit workout"}
                  </span>
                  <Icon name="arrow" size={18} />
                </button>
                <div className="empty-actions">
                  <button className="screen-secondary" onClick={() => setModal("schedule")}>
                    <span>View Weekly Schedule</span>
                    <Icon name="arrow" size={17} />
                  </button>
                  <button className="screen-secondary" onClick={() => setModal("history")}>
                    <span>Workout History ({progress.totalSessions})</span>
                    <Icon name="arrow" size={17} />
                  </button>
                </div>
              </>
            )}
          </section>
        )}

        {activeNav === "Progress" && (
          <section className="app-screen">
            <div className="screen-title">
              <span className="section-kicker">Your performance</span>
              <div>
                <h1>Progress</h1>
                <span>
                  {progress.monthAttendanceDays != null
                    ? `${progress.monthAttendanceDays}/${progress.daysElapsedInMonth ?? 30}d (${progress.attendancePct ?? 0}%)`
                    : "Live stats"}
                </span>
              </div>
              <p>Track strength, body measurements, photos &amp; health reports</p>
            </div>
            <div className="weight-card">
              <div className="mini-card-heading">
                <span className="feature-icon">
                  <Icon name="scale" size={20} />
                </span>
                <div>
                  <small>Current weight</small>
                  <strong>
                    {progress.currentWeightKg !== null ? progress.currentWeightKg : "—"}{" "}
                    <em>{progress.currentWeightKg !== null ? "kg" : "Not logged"}</em>
                  </strong>
                </div>
                {progress.weightDeltaKg !== null && (
                  <span className="positive">
                    {progress.weightDeltaKg > 0 ? "+" : ""}
                    {progress.weightDeltaKg} kg
                  </span>
                )}
              </div>

              {weights.length > 0 ? (
                <div className="weight-chart-wrap">
                  <div className="weight-chart-meta">
                    <span>Last {weights.length} {weights.length === 1 ? "entry" : "entries"} (max 6)</span>
                  </div>
                  <div className="weight-chart" aria-label="Weight history trend">
                    {weights.map((entry, idx) => {
                      const pct = Math.round(((Number(entry.weightKg) - minW) / weightRange) * 60 + 28);
                      const isLatest = idx === weights.length - 1;
                      return (
                        <div key={entry.id} className={`weight-bar-col ${isLatest ? "is-latest" : ""}`}>
                          <span className="bar-value">{entry.weightKg}</span>
                          <div className="bar-track">
                            <span className="bar-fill" style={{ height: `${pct}%` }} />
                          </div>
                          <span className="bar-date">{entry.dateLabel}</span>
                        </div>
                      );
                    })}
                  </div>
                </div>
              ) : (
                <p className="muted-note">No weight entries logged yet. Add your first weight check-in below.</p>
              )}

              {!data.windowOpen && (
                <div className="window-closed-banner">
                  Weight check-in is open 1st–5th of each month. Next opens {data.nextWindowOpenLabel || "on the 1st"}.
                </div>
              )}
              <form className="inline-weight-form" onSubmit={handleWeightSubmit}>
                <input
                  type="number"
                  step="0.1"
                  min="20"
                  max="350"
                  placeholder={data.windowOpen ? "Enter weight (kg)" : "Opens 1st–5th of month"}
                  disabled={!data.windowOpen}
                  value={weightInput}
                  onChange={(e) => setWeightInput(e.target.value)}
                />
                <button type="submit" disabled={savingWeight || !data.windowOpen}>
                  {savingWeight ? "Saving..." : "Log weight"}
                </button>
              </form>
            </div>

            <div className="progress-grid">
              <button onClick={() => setModal("history")}>
                <span className="feature-icon">
                  <Icon name="dumbbell" size={20} />
                </span>
                <small>Workout history</small>
                <strong>{progress.totalSessions} sessions</strong>
                <em>{progress.totalVolumeKg.toLocaleString()} kg volume</em>
              </button>
              <button onClick={() => setModal("measurements")}>
                <span className="feature-icon">
                  <Icon name="ruler" size={20} />
                </span>
                <small>Measurements</small>
                <strong>{progress.measurementCount} logged</strong>
                <em>Tap to add chest, waist, arms</em>
              </button>
              <button onClick={() => setModal("photos")}>
                <span className="feature-icon">
                  <Icon name="image" size={20} />
                </span>
                <small>Progress photos</small>
                <strong>{progress.photoCount} photos</strong>
                <em>Tap to upload or view</em>
              </button>
              <button onClick={() => setModal("reports")}>
                <span className="feature-icon">
                  <Icon name="file" size={20} />
                </span>
                <small>Health reports</small>
                <strong>{progress.reportCount} reports</strong>
                <em>Tap to upload or download</em>
              </button>
            </div>
          </section>
        )}

        {activeNav === "Videos" && (
          <section className="app-screen">
            <div className="screen-title">
              <span className="section-kicker">Coach library</span>
              <div>
                <h1>Videos</h1>
                <span>{activeVideos.length} active</span>
              </div>
              <p>Form guides and coaching shared with you</p>
            </div>

            {!featuredVideo ? (
              <div className="empty-card">
                <Icon name="play" size={32} />
                <h3>No videos shared yet</h3>
                <p>When {coach.name} shares a training or form video with you, it will appear here for 24 hours.</p>
              </div>
            ) : (
              <>
                {(() => {
                  const featYt = featuredVideo.youtubeId || featuredVideo.youtubeVideoId;
                  return (
                    <button
                      type="button"
                      className="featured-video"
                      onClick={() => handlePlayVideo(featuredVideo)}
                      style={{ width: "100%", textAlign: "left" }}
                    >
                      {featYt && (
                        <img
                          className="featured-video-thumb"
                          src={`https://img.youtube.com/vi/${featYt}/hqdefault.jpg`}
                          alt={featuredVideo.title}
                          loading="lazy"
                        />
                      )}
                      <div className="featured-video-scrim" aria-hidden="true" />
                      <span className="featured-play" aria-hidden="true">
                        <Icon name="play" size={24} />
                      </span>
                      <div className="featured-video-copy">
                        <span>{featuredVideo.active ? "Featured lesson" : "Expired"}</span>
                        <strong>{featuredVideo.title}</strong>
                        <small>{featuredVideo.muscleGroup || "Coaching"} · Shared with you</small>
                      </div>
                    </button>
                  );
                })()}
                <div className="video-list-heading">
                  <h2>Shared with you</h2>
                  <span>From {coach.name}</span>
                </div>
                <div className="video-list">
                  {videos.map((video, idx) => {
                    const ytId = video.youtubeId || video.youtubeVideoId;
                    return (
                      <button key={video.shareId} onClick={() => handlePlayVideo(video)}>
                        <span className="video-thumb">
                          {ytId ? (
                            <img
                              src={`https://img.youtube.com/vi/${ytId}/mqdefault.jpg`}
                              alt={video.title}
                              loading="lazy"
                            />
                          ) : (
                            <b>{String(idx + 1).padStart(2, "0")}</b>
                          )}
                          <i>
                            <Icon name="play" size={14} />
                          </i>
                        </span>
                        <span>
                          <strong>{video.title}</strong>
                          <small>
                            {video.muscleGroup || "Training"} · {video.active ? "Active (24h)" : "Expired"}
                          </small>
                        </span>
                        <Icon name="arrow" size={16} />
                      </button>
                    );
                  })}
                </div>
              </>
            )}
          </section>
        )}

        {activeNav === "Profile" && (
          <section className="app-screen profile-screen">
            <div className="screen-title">
              <span className="section-kicker">Member account</span>
              <div>
                <h1>Profile</h1>
                <span>{user.memberCode}</span>
              </div>
            </div>
            <div className="profile-hero">
              <div className="profile-avatar-wrap">
                <div className="profile-large">
                  {user.avatarUrl ? <img src={user.avatarUrl} alt={user.fullName} /> : user.initials}
                </div>
                <input
                  ref={avatarInputRef}
                  type="file"
                  accept="image/*"
                  className="sr-only-file"
                  aria-label="Upload profile photo"
                  onChange={(e) => handleAvatarUpload(e.target.files?.[0] || null)}
                />
                <button
                  type="button"
                  className="avatar-edit-btn"
                  disabled={uploadingAvatar}
                  onClick={() => avatarInputRef.current?.click()}
                  title="Upload compressed profile photo"
                  aria-label="Upload profile photo"
                >
                  <Icon name="image" size={14} />
                </button>
              </div>
              <div>
                <h2>{user.fullName}</h2>
                <p>{user.email}</p>
                <span>Member ID · {user.memberCode}</span>
              </div>
            </div>

            <div
              className={`membership-card ${
                membership.inGracePeriod
                  ? "is-overdue"
                  : membership.delayedPayment
                  ? "is-delay"
                  : membership.active
                  ? "is-active"
                  : ""
              }`}
            >
              <div className="membership-copy">
                <span className="membership-kicker">
                  {membership.inGracePeriod
                    ? "Overdue grace period"
                    : membership.delayedPayment
                    ? "Delay Payment active"
                    : membership.active
                    ? "Active membership"
                    : "Membership plan"}
                </span>
                <h3>{membership.planName}</h3>
                <p>{membership.validUntilLabel}</p>
                {membership.delayedPayment && membership.delayNote && (
                  <small className="membership-delay-note">
                    Note: {membership.delayNote}
                  </small>
                )}
                <small className="membership-paid">Last payment: {membership.lastPaidLabel}</small>
              </div>
              <div className="membership-actions">
                <span className="membership-badge">{membership.badge}</span>
                <button className="pay-renew-btn" onClick={() => setModal("payments")}>
                  {membership.inGracePeriod || membership.delayedPayment
                    ? "Pay Now"
                    : membership.active
                    ? "Renew / Pay"
                    : "Pay Now"}
                </button>
              </div>
            </div>

            <div className="settings-card">
              {canInstall && (
                <button type="button" className="setting-row" onClick={() => onInstall()}>
                  <span className="feature-icon">
                    <Icon name="smartphone" size={20} />
                  </span>
                  <div>
                    <strong>Install AniketFitness App</strong>
                    <small>Add to your Home Screen for full-screen access &amp; push alerts</small>
                  </div>
                  <Icon name="arrow" size={17} />
                </button>
              )}
              <button
                className="setting-row"
                onClick={handleEnablePush}
                disabled={subscribingPush || (pushStatus === "unsupported" && !canShowIosInstallGuide())}
              >
                <span className="feature-icon">
                  <Icon name="bell" size={20} />
                </span>
                <div>
                  <strong>
                    {pushStatus === "granted"
                      ? "Push Notifications Enabled"
                      : subscribingPush
                      ? "Enabling Notifications..."
                      : "Enable Push Notifications"}
                  </strong>
                  <small>
                    {pushStatus === "granted"
                      ? "Workout alerts & 8:00 AM membership reminders active"
                      : pushStatus === "denied"
                      ? "Blocked in browser settings — allow notifications to enable"
                      : pushStatus === "unsupported" && canShowIosInstallGuide()
                      ? "Tap to add to Home Screen first (required on iPhone)"
                      : "Get WhatsApp-style alerts for workouts & membership due dates"}
                  </small>
                </div>
                <Icon name="arrow" size={17} />
              </button>
              <button className="setting-row" onClick={() => avatarInputRef.current?.click()} disabled={uploadingAvatar}>
                <span className="feature-icon">
                  <Icon name="image" size={20} />
                </span>
                <div>
                  <strong>{uploadingAvatar ? "Compressing & uploading..." : "Profile photo"}</strong>
                  <small>Add or update your compressed profile picture</small>
                </div>
                <Icon name="arrow" size={17} />
              </button>
              <button className="setting-row" onClick={() => setModal("payments")}>
                <span className="feature-icon">
                  <Icon name="wallet" size={20} />
                </span>
                <div>
                  <strong>Payments</strong>
                  <small>Pay via PhonePe, Paytm or Google Pay</small>
                </div>
                <Icon name="arrow" size={17} />
              </button>
              <div className="setting-row">
                <span className="feature-icon">
                  <Icon name={dark ? "moon" : "sun"} size={20} />
                </span>
                <div>
                  <strong>{dark ? "Dark mode" : "Light mode"}</strong>
                  <small>{dark ? "Switch to bright Light Mode" : "Switch to low-glare Dark Mode"}</small>
                </div>
                <button
                  className={`theme-switch ${dark ? "on" : ""}`}
                  onClick={onToggleDark}
                  aria-label="Toggle dark mode"
                >
                  <span />
                </button>
              </div>
              <button className="setting-row" onClick={() => setModal("memberInfo")}>
                <span className="feature-icon">
                  <Icon name="user" size={20} />
                </span>
                <div>
                  <strong>Member information</strong>
                  <small>Name, email, age &amp; full Member ID</small>
                </div>
                <Icon name="arrow" size={17} />
              </button>
              <button className="setting-row logout-row" onClick={handleLogout}>
                <span className="feature-icon">
                  <Icon name="logout" size={20} />
                </span>
                <div>
                  <strong>Log out</strong>
                  <small>Securely end your session</small>
                </div>
                <Icon name="arrow" size={17} />
              </button>
            </div>
            <p className="app-version">AniketFitness · Connected Live</p>
          </section>
        )}

        <nav className="bottom-nav" aria-label="Main navigation">
          {navItems.map((item) => {
            const active = activeNav === item.label;
            return (
              <button
                key={item.label}
                className={active ? "active" : ""}
                onClick={() => {
                  setActiveNav(item.label);
                  window.scrollTo({ top: 0, behavior: "smooth" });
                }}
                aria-current={active ? "page" : undefined}
              >
                <span>
                  <Icon name={item.icon} size={20} />
                </span>
                <small>{item.label}</small>
              </button>
            );
          })}
        </nav>

        {modal && (
          <div className="modal-backdrop" onClick={closeModal} role="dialog" aria-modal="true">
            <div className="modal-sheet" onClick={(e) => e.stopPropagation()}>
              <div className="modal-header">
                <h3>
                  {modal === "notifications" && "Notifications"}
                  {modal === "schedule" && "Weekly Schedule"}
                  {modal === "history" && "Workout History"}
                  {modal === "measurements" && "Body Measurements"}
                  {modal === "photos" && "Progress Photos"}
                  {modal === "reports" && "Health Reports"}
                  {modal === "coach" && "Your Coach"}
                  {modal === "memberInfo" && "Member Information"}
                  {modal === "payments" && "Payments"}
                  {modal === "videoPlayer" && (playingVideo?.title || "Video")}
                </h3>
                <button className="icon-button" onClick={closeModal} aria-label="Close">
                  <Icon name="close" size={18} />
                </button>
              </div>

              <div className="modal-body">
                {modal === "notifications" &&
                  (notifications.length === 0 ? (
                    <p className="muted-note">You’re all caught up! No notifications yet.</p>
                  ) : (
                    <div className="modal-list">
                      {notifications.map((n) => (
                        <div
                          key={n.id}
                          className="modal-item"
                          onClick={() => {
                            if (n.targetUrl?.includes("video")) {
                              setModal(null);
                              setActiveNav("Videos");
                            } else if (n.targetUrl?.includes("workout")) {
                              setModal(null);
                              setActiveNav("Workout");
                            } else if (n.targetUrl?.includes("progress")) {
                              setModal(null);
                              setActiveNav("Progress");
                            }
                          }}
                          style={{ cursor: n.targetUrl ? "pointer" : "default" }}
                        >
                          <strong>{n.title}</strong>
                          <p>{n.body}</p>
                          <small>{n.createdAtLabel}</small>
                        </div>
                      ))}
                    </div>
                  ))}

                {modal === "schedule" &&
                  (data.schedule.length === 0 ? (
                    <p className="muted-note">No workouts scheduled for this week.</p>
                  ) : (
                    <div className="modal-list">
                      {data.schedule.map((s) => (
                        <div key={s.scheduleId} className="modal-item">
                          <div className="modal-row-top">
                            <strong>{s.planTitle}</strong>
                            <span className="pill">{s.status}</span>
                          </div>
                          <small>
                            {s.dateLabel} · {s.timeLabel} · {s.durationMin} min
                          </small>
                          {(Boolean(s.isToday) || Boolean(s.isFuture)) && (
                            <div className="modal-actions">
                              <button onClick={() => handleScheduleUpdate(s.scheduleId, "CONFIRMED")}>
                                Confirm
                              </button>
                              <button onClick={() => handleScheduleUpdate(s.scheduleId, "UNAVAILABLE")}>
                                Unavailable
                              </button>
                            </div>
                          )}
                        </div>
                      ))}
                    </div>
                  ))}

                {modal === "history" &&
                  (data.workoutHistory.length === 0 ? (
                    <p className="muted-note">No completed workout sessions yet.</p>
                  ) : (
                    <div className="modal-list">
                      {data.workoutHistory.map((w) => (
                        <div key={w.sessionId} className="modal-item">
                          <div className="modal-row-top">
                            <strong>{w.title}</strong>
                            <span className="pill">{Number(w.totalVolumeKg).toLocaleString()} kg</span>
                          </div>
                          <small>
                            {w.dateLabel} · {w.exerciseCount} exercises · {w.totalSets} sets
                          </small>
                          {w.exercises && w.exercises.length > 0 && (
                            <div className="history-ex-list">
                              {w.exercises.map((ex, i) => (
                                <span key={i} className="history-ex-chip">
                                  {ex.name}: {ex.sets}×{ex.reps} · {Number(ex.weightKg)} kg
                                </span>
                              ))}
                            </div>
                          )}
                        </div>
                      ))}
                    </div>
                  ))}

                {modal === "measurements" && (() => {
                  const bodyMeasurements = data.measurements.filter(
                    (m) =>
                      m.chestCm != null ||
                      m.waistCm != null ||
                      m.armsCm != null ||
                      m.hipsCm != null ||
                      m.thighsCm != null
                  );
                  return (
                  <div className="modal-stack">
                    <form className="modal-form" onSubmit={handleMeasurementSubmit}>
                      <h4>Log Body Measurements</h4>
                      {!data.windowOpen && (
                        <div className="window-closed-banner">
                          Monthly measurements are open 1st–5th of each month. Next opens {data.nextWindowOpenLabel || "on the 1st"}.
                        </div>
                      )}
                      <div className="meas-grid">
                        <label>
                          <span>Chest (cm)</span>
                          <input
                            type="number"
                            step="0.1"
                            placeholder="98"
                            value={measForm.chestCm}
                            onChange={(e) => setMeasForm({ ...measForm, chestCm: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Waist (cm)</span>
                          <input
                            type="number"
                            step="0.1"
                            placeholder="80"
                            value={measForm.waistCm}
                            onChange={(e) => setMeasForm({ ...measForm, waistCm: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Arms (cm)</span>
                          <input
                            type="number"
                            step="0.1"
                            placeholder="36"
                            value={measForm.armsCm}
                            onChange={(e) => setMeasForm({ ...measForm, armsCm: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Hips (cm)</span>
                          <input
                            type="number"
                            step="0.1"
                            placeholder="95"
                            value={measForm.hipsCm}
                            onChange={(e) => setMeasForm({ ...measForm, hipsCm: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Thighs (cm)</span>
                          <input
                            type="number"
                            step="0.1"
                            placeholder="56"
                            value={measForm.thighsCm}
                            onChange={(e) => setMeasForm({ ...measForm, thighsCm: e.target.value })}
                          />
                        </label>
                      </div>
                      <button className="modal-submit" type="submit" disabled={savingMeas || !data.windowOpen}>
                        {savingMeas ? "Saving..." : "Save Measurements"}
                      </button>
                    </form>

                    {bodyMeasurements.length === 0 ? (
                      <p className="muted-note">No body measurements logged yet.</p>
                    ) : (
                      <div className="modal-list">
                        {bodyMeasurements.map((m) => (
                          <div key={m.id} className="modal-item">
                            <div className="modal-row-top">
                              <strong>{m.dateLabel}</strong>
                              <div className="modal-row-actions">
                                <button
                                  className="icon-del"
                                  onClick={() => handleDeleteMeasurement(m.id)}
                                  aria-label="Delete measurement"
                                >
                                  <Icon name="trash" size={14} />
                                </button>
                              </div>
                            </div>
                            <div className="meas-summary-grid">
                              <div className="meas-chip">
                                <span>Chest</span>
                                <strong>{m.chestCm != null ? `${m.chestCm} cm` : "—"}</strong>
                              </div>
                              <div className="meas-chip">
                                <span>Waist</span>
                                <strong>{m.waistCm != null ? `${m.waistCm} cm` : "—"}</strong>
                              </div>
                              <div className="meas-chip">
                                <span>Arms</span>
                                <strong>{m.armsCm != null ? `${m.armsCm} cm` : "—"}</strong>
                              </div>
                              <div className="meas-chip">
                                <span>Hips</span>
                                <strong>{m.hipsCm != null ? `${m.hipsCm} cm` : "—"}</strong>
                              </div>
                              <div className="meas-chip">
                                <span>Thighs</span>
                                <strong>{m.thighsCm != null ? `${m.thighsCm} cm` : "—"}</strong>
                              </div>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                  );
                })()}

                {modal === "photos" && (
                  <div className="modal-stack">
                    <form className="modal-form" onSubmit={handlePhotoUpload}>
                      <h4>Upload Progress Photo</h4>
                      {!data.windowOpen && (
                        <div className="window-closed-banner">
                          Monthly progress photos are open 1st–5th of each month. Next opens {data.nextWindowOpenLabel || "on the 1st"}.
                        </div>
                      )}
                      <div className="upload-row">
                        <select value={photoView} onChange={(e) => setPhotoView(e.target.value)}>
                          <option value="Front View">Front View</option>
                          <option value="Side View">Side View</option>
                          <option value="Back View">Back View</option>
                        </select>
                        <input
                          ref={photoInputRef}
                          type="file"
                          accept="image/*"
                          onChange={(e) => setPhotoFile(e.target.files?.[0] || null)}
                        />
                      </div>
                      {photoPreviewUrl && (
                        <div className="photo-preview-box">
                          <img src={photoPreviewUrl} alt="Selected progress preview" />
                          <span>{photoFile?.name}</span>
                        </div>
                      )}
                      <button className="modal-submit" type="submit" disabled={uploadingPhoto || !data.windowOpen}>
                        <Icon name="upload" size={16} />
                        <span>{uploadingPhoto ? "Uploading..." : "Upload Progress Photo"}</span>
                      </button>
                    </form>

                    {data.photos.length === 0 ? (
                      <p className="muted-note">No progress photos uploaded yet.</p>
                    ) : (
                      <div className="photo-grid">
                        {data.photos.map((p) => (
                          <div key={p.id} className="photo-card">
                            <button
                              type="button"
                              className="photo-thumb"
                              onClick={() =>
                                openLightbox({ url: p.downloadUrl, label: p.label, dateLabel: p.dateLabel })
                              }
                            >
                              <img src={p.downloadUrl} alt={p.label} />
                            </button>
                            <div className="photo-meta">
                              <div>
                                <strong>{p.label}</strong>
                                <small>{p.dateLabel}</small>
                              </div>
                              <button
                                className="icon-del"
                                onClick={() => handleDeletePhoto(p.id)}
                                aria-label="Delete photo"
                              >
                                <Icon name="trash" size={14} />
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )}

                {modal === "reports" && (
                  <div className="modal-stack">
                    <form className="modal-form" onSubmit={handleReportUpload}>
                      <h4>Upload Health Report / Result</h4>
                      <input
                        type="text"
                        placeholder="Report title or note (e.g. Blood Test, CBC)"
                        value={reportNote}
                        onChange={(e) => setReportNote(e.target.value)}
                      />
                      <input
                        ref={reportInputRef}
                        type="file"
                        accept=".pdf,.png,.jpg,.jpeg,.webp,.doc,.docx"
                        onChange={(e) => setReportFile(e.target.files?.[0] || null)}
                      />
                      <button className="modal-submit" type="submit" disabled={uploadingReport}>
                        <Icon name="upload" size={16} />
                        <span>{uploadingReport ? "Uploading..." : "Upload Health Results"}</span>
                      </button>
                    </form>

                    {data.reports.length === 0 ? (
                      <p className="muted-note">No health reports uploaded yet.</p>
                    ) : (
                      <div className="modal-list">
                        {data.reports.map((r) => (
                          <div key={r.id} className="modal-item modal-row-top">
                            <div>
                              <strong>{r.label}</strong>
                              <small>
                                {r.fileName} · {r.dateLabel}
                              </small>
                            </div>
                            <div className="modal-row-actions">
                              <a className="pill-link" href={r.downloadUrl} target="_blank" rel="noreferrer">
                                View
                              </a>
                              <button
                                className="icon-del"
                                onClick={() => handleDeleteReport(r.id)}
                                aria-label="Delete report"
                              >
                                <Icon name="trash" size={14} />
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )}

                {modal === "coach" && (
                  <div className="modal-list">
                    <div className="modal-item">
                      <strong>{coach.name}</strong>
                      <p>Assigned Personal Trainer · {coach.handle}</p>
                      {coach.email && <small>Email: {coach.email}</small>}
                      {coach.phone && <small>Phone: {coach.phone}</small>}
                      <button
                        type="button"
                        className="modal-submit"
                        style={{ marginTop: 10 }}
                        onClick={() => {
                          const rawDigits = (coach.phone || "").replace(/\D/g, "");
                          const waNumber =
                            rawDigits.length === 10
                              ? `91${rawDigits}`
                              : rawDigits.length >= 11
                              ? rawDigits
                              : "918308387376";
                          window.open(`https://wa.me/${waNumber}`, "_blank", "noopener,noreferrer");
                        }}
                      >
                        Chat on WhatsApp
                      </button>
                    </div>
                  </div>
                )}

                {modal === "memberInfo" && (
                  <div className="modal-stack">
                    <div className="modal-list">
                      <div className="modal-item modal-row-top">
                        <div>
                          <strong>Member ID</strong>
                          <small>{user.memberCode}</small>
                        </div>
                        <span className="pill">{user.role}</span>
                      </div>
                      <div className="modal-item">
                        <strong>Email</strong>
                        <p>{user.email}</p>
                      </div>
                    </div>

                    <form className="modal-form" onSubmit={handleProfileSubmit}>
                      <h4>Personal Information</h4>
                      <div className="meas-grid">
                        <label>
                          <span>Full Name</span>
                          <input
                            type="text"
                            required
                            value={profileForm.fullName}
                            onChange={(e) => setProfileForm({ ...profileForm, fullName: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Date of Birth</span>
                          <input
                            type="date"
                            max={new Date().toISOString().split("T")[0]}
                            value={profileForm.dob}
                            onChange={(e) => {
                              const nextDob = e.target.value;
                              const computedAge = calculateAgeFromDob(nextDob);
                              setProfileForm({
                                ...profileForm,
                                dob: nextDob,
                                age: computedAge || profileForm.age,
                              });
                            }}
                          />
                        </label>
                        <label>
                          <span>Age</span>
                          <input
                            type="number"
                            min="10"
                            max="120"
                            placeholder="25"
                            value={profileForm.age}
                            onChange={(e) => setProfileForm({ ...profileForm, age: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Gender</span>
                          <select
                            value={profileForm.sex}
                            onChange={(e) => setProfileForm({ ...profileForm, sex: e.target.value })}
                          >
                            <option value="">Prefer not to say</option>
                            <option value="Male">Male</option>
                            <option value="Female">Female</option>
                            <option value="Other">Other</option>
                          </select>
                        </label>
                        <label>
                          <span>Contact Number</span>
                          <input
                            type="tel"
                            placeholder="+919876543210"
                            value={profileForm.phone}
                            onChange={(e) => setProfileForm({ ...profileForm, phone: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>WhatsApp Number</span>
                          <input
                            type="tel"
                            placeholder="+919876543210"
                            value={profileForm.whatsappNumber}
                            onChange={(e) => setProfileForm({ ...profileForm, whatsappNumber: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Height (cm)</span>
                          <input
                            type="number"
                            step="0.1"
                            min="30"
                            max="300"
                            placeholder="175"
                            value={profileForm.heightCm}
                            onChange={(e) => setProfileForm({ ...profileForm, heightCm: e.target.value })}
                          />
                        </label>
                      </div>

                      <h4>Residential Address</h4>
                      <div className="meas-grid">
                        <label>
                          <span>House / Flat No.</span>
                          <input
                            type="text"
                            placeholder="e.g. A-204"
                            value={profileForm.houseNo}
                            onChange={(e) => setProfileForm({ ...profileForm, houseNo: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>Building / Apartment</span>
                          <input
                            type="text"
                            placeholder="Building name"
                            value={profileForm.buildingName}
                            onChange={(e) => setProfileForm({ ...profileForm, buildingName: e.target.value })}
                          />
                        </label>
                      </div>
                      <label className="form-field-stack">
                        <span>Street</span>
                        <input
                          type="text"
                          placeholder="Street / Road name"
                          value={profileForm.street}
                          onChange={(e) => setProfileForm({ ...profileForm, street: e.target.value })}
                        />
                      </label>
                      <div className="meas-grid">
                        <label>
                          <span>Area / Locality</span>
                          <input
                            type="text"
                            placeholder="Area / Locality"
                            value={profileForm.area}
                            onChange={(e) => setProfileForm({ ...profileForm, area: e.target.value })}
                          />
                        </label>
                        <label>
                          <span>City</span>
                          <input
                            type="text"
                            placeholder="City"
                            value={profileForm.city}
                            onChange={(e) => setProfileForm({ ...profileForm, city: e.target.value })}
                          />
                        </label>
                      </div>

                      <label className="form-field-stack">
                        <span>Fitness Goals</span>
                        <input
                          type="text"
                          placeholder="e.g. Muscle gain, fat loss, 5K stamina"
                          value={profileForm.goals}
                          onChange={(e) => setProfileForm({ ...profileForm, goals: e.target.value })}
                        />
                      </label>
                      <label className="form-field-stack">
                        <span>Medical Conditions / Injuries</span>
                        <input
                          type="text"
                          placeholder="None, or mention any injury / condition"
                          value={profileForm.medicalNotes}
                          onChange={(e) => setProfileForm({ ...profileForm, medicalNotes: e.target.value })}
                        />
                      </label>
                      <button className="modal-submit" type="submit" disabled={savingProfile}>
                        {savingProfile ? "Saving..." : "Save Profile"}
                      </button>
                    </form>
                  </div>
                )}

                {modal === "payments" && (() => {
                  const parsedAmount = Number(payAmount);
                  const validAmount = !Number.isNaN(parsedAmount) && parsedAmount > 0 ? parsedAmount : 0;
                  const upiQuery = `pa=7410173005@kotakbank&pn=AniketFitness&am=${validAmount}&cu=INR`;
                  return (
                    <div className="modal-stack">
                      <div className="modal-form">
                        <h4>Enter Payment Amount (₹)</h4>
                        <input
                          type="number"
                          min="1"
                          step="1"
                          inputMode="numeric"
                          placeholder="Enter amount (e.g. 499)"
                          value={payAmount}
                          onChange={(e) => setPayAmount(e.target.value)}
                        />
                        <div className="preset-chips">
                          {["499", "999", "1999", "2999"].map((amt) => (
                            <button
                              key={amt}
                              type="button"
                              className={`preset-chip ${payAmount === amt ? "active" : ""}`}
                              onClick={() => setPayAmount(amt)}
                            >
                              ₹{amt}
                            </button>
                          ))}
                        </div>
                      </div>

                      {validAmount > 0 ? (
                        <div className="upi-options-card">
                          <div className="upi-options-head">
                            <span>Select payment app</span>
                            <strong>₹{validAmount.toLocaleString()}</strong>
                          </div>
                          <div className="upi-apps-grid">
                            <a
                              href={`phonepe://pay?${upiQuery}`}
                              className="upi-app-btn"
                              onClick={() => announce(`Opening PhonePe for ₹${validAmount}`)}
                            >
                              <span className="upi-icon phonepe">
                                <svg width="26" height="26" viewBox="0 0 36 36" fill="none">
                                  <rect width="36" height="36" rx="10" fill="#5F259F" />
                                  <path
                                    d="M24.2 14.3h-2.7l-3.1-4.8c-.3-.5-.9-.6-1.4-.3l-1.9 1.2c-.3.2-.4.5-.2.8l2.1 3.1H12c-.5 0-.9.4-.9.9v1.5c0 .5.4.9.9.9h1.2v5c0 2.5 1.4 4.1 3.7 4.1 1 0 1.9-.3 2.5-.8v1.6c0 .5.4.9.9.9h1.6c.5 0 .9-.4.9-.9V17.6h1.4c.5 0 .9-.4.9-.9v-1.5c0-.5-.4-.9-.9-.9zm-4.8 9.1c-.4.4-1 .6-1.7.6-1.1 0-1.7-.7-1.7-2v-4.4h3.4v5.8z"
                                    fill="#FFFFFF"
                                  />
                                </svg>
                              </span>
                              <strong>PhonePe</strong>
                              <small>Pay ₹{validAmount}</small>
                            </a>

                            <a
                              href={`paytmmp://pay?${upiQuery}`}
                              className="upi-app-btn"
                              onClick={() => announce(`Opening Paytm for ₹${validAmount}`)}
                            >
                              <span className="upi-icon paytm">
                                <svg width="26" height="26" viewBox="0 0 36 36" fill="none">
                                  <rect width="36" height="36" rx="10" fill="#00BAF2" />
                                  <path
                                    d="M10 13.5h5.2c2.2 0 3.5 1.1 3.5 2.9s-1.3 2.9-3.5 2.9H13v3.2h-3v-9zm3 3.6h1.9c.7 0 1.1-.3 1.1-.8s-.4-.8-1.1-.8H13v1.6zm7.8-3.6H27v2.4h-2.1v6.6h-3v-6.6h-1.1v-2.4z"
                                    fill="#002E6E"
                                  />
                                </svg>
                              </span>
                              <strong>Paytm</strong>
                              <small>Pay ₹{validAmount}</small>
                            </a>

                            <a
                              href={`tez://upi/pay?${upiQuery}`}
                              className="upi-app-btn"
                              onClick={() => announce(`Opening Google Pay for ₹${validAmount}`)}
                            >
                              <span className="upi-icon gpay">
                                <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
                                  <path
                                    d="M21.8 12.2c0-.7-.1-1.4-.2-2H12v3.8h5.5c-.2 1.2-.9 2.3-2 3v2.5h3.2c1.9-1.7 3.1-4.3 3.1-7.3z"
                                    fill="#4285F4"
                                  />
                                  <path
                                    d="M12 22c2.7 0 5-.9 6.7-2.5l-3.2-2.5c-.9.6-2.1 1-3.5 1-2.7 0-5-1.8-5.8-4.3H2.9v2.6C4.6 19.7 8 22 12 22z"
                                    fill="#34A853"
                                  />
                                  <path
                                    d="M6.2 13.7c-.2-.6-.3-1.1-.3-1.7s.1-1.1.3-1.7V7.7H2.9C2.3 9 2 10.5 2 12s.3 3 .9 4.3l3.3-2.6z"
                                    fill="#FBBC05"
                                  />
                                  <path
                                    d="M12 6c1.5 0 2.8.5 3.9 1.5l2.9-2.9C17 3 14.7 2 12 2 8 2 4.6 4.3 2.9 7.7l3.3 2.6C7 7.8 9.3 6 12 6z"
                                    fill="#EA4335"
                                  />
                                </svg>
                              </span>
                              <strong>Google Pay</strong>
                              <small>Pay ₹{validAmount}</small>
                            </a>
                          </div>
                        </div>
                      ) : (
                        <p className="muted-note">
                          Enter an amount above to unlock PhonePe, Paytm, and Google Pay payment options.
                        </p>
                      )}

                      <div className="upi-footer-box">
                        <div className="modal-row-top">
                          <div>
                            <strong>UPI ID: 7410173005@kotakbank</strong>
                            <small>AniketFitness · Instant UPI</small>
                          </div>
                          <button
                            type="button"
                            className="pill-link"
                            onClick={() => {
                              navigator.clipboard?.writeText("7410173005@kotakbank");
                              announce("UPI ID copied");
                            }}
                          >
                            Copy UPI
                          </button>
                        </div>
                        <button
                          type="button"
                          className="qr-toggle-btn"
                          onClick={() => setShowQr((q) => !q)}
                        >
                          {showQr ? "Hide QR Code" : "Scan QR Code instead"}
                        </button>
                        {showQr && (
                          <div className="qr-preview">
                            <img src="/assets/images/QR.png" alt="AniketFitness UPI QR Code" />
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })()}

                {modal === "videoPlayer" && playingVideo && (
                  <div className="video-embed-wrap">
                    <iframe
                      src={`https://www.youtube.com/embed/${playingVideo.youtubeId}?autoplay=1`}
                      title={playingVideo.title}
                      allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                      allowFullScreen
                    />
                  </div>
                )}
              </div>
            </div>
          </div>
        )}

        {lightboxPhoto && (
          <div className="photo-lightbox" onClick={closeLightbox} role="dialog" aria-modal="true">
            <div className="photo-lightbox-top" onClick={(e) => e.stopPropagation()}>
              <div>
                <strong>{lightboxPhoto.label}</strong>
                {lightboxPhoto.dateLabel && <small>{lightboxPhoto.dateLabel}</small>}
              </div>
              <div className="photo-lightbox-actions">
                <a className="pill-link" href={lightboxPhoto.url} download>
                  Download
                </a>
                <button type="button" className="icon-button" onClick={closeLightbox} aria-label="Close photo">
                  <Icon name="close" size={18} />
                </button>
              </div>
            </div>
            <div className="photo-lightbox-body" onClick={(e) => e.stopPropagation()}>
              <img src={lightboxPhoto.url} alt={lightboxPhoto.label} />
            </div>
          </div>
        )}

        <div className={`toast ${toast ? "show" : ""}`} role="status">
          {toast}
        </div>
      </main>
    </div>
  );
}
