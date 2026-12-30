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

type ClientSummary = {
  id: string;
  fullName: string;
  email: string;
  phone: string;
  age: number | null;
  initials: string;
  memberCode: string;
  assigned: boolean;
  active30d?: boolean;
  activeOrMember?: boolean;
  totalSessions: number;
  membershipActive: boolean;
  membershipState?: string;
  membershipBadge?: string;
  membershipPlan: string;
  membershipDaysLeft: number;
  inGracePeriod?: boolean;
  overdueDays?: number;
  graceDaysLeft?: number;
  delayedPayment?: boolean;
  delayDays?: number;
  delayNote?: string;
  delayUntil?: string;
  graceEndDate?: string;
  latestReportNote?: string;
  latestReportDate?: string;
  reportCount?: number;
  photoCount?: number;
  avatarUrl?: string | null;
  photoPreviews?: { id: string; label: string; downloadUrl: string }[];
  medicalNotes?: string;
  lastWorkoutTitle?: string;
  lastWorkoutDate?: string;
};

type ExerciseRow = {
  id: string;
  name: string;
  muscleGroup: string;
  equipment: string;
  category?: string;
  photoUrl?: string | null;
};

type PlanRow = {
  id: string;
  title: string;
  category?: string;
  notes: string;
  clientName: string;
  exerciseCount: number;
  photoUrl?: string | null;
};

type ScheduleRow = {
  scheduleId: string;
  clientId: string;
  clientName: string;
  planTitle: string;
  category?: string;
  dateLabel: string;
  timeLabel: string;
  durationMin: number;
  status: string;
  completed?: boolean | number;
  clientNote: string;
  isToday: number | boolean;
};

type RecentSessionRow = {
  sessionId: string;
  clientName: string;
  title: string;
  dateLabel: string;
  totalSets: number;
  totalVolumeKg: number;
};

type VideoRow = {
  id: string;
  title: string;
  muscleGroup: string;
  youtubeVideoId: string;
};

type ClientDetail = {
  profile: {
    id: string;
    fullName: string;
    email: string;
    phone: string;
    whatsappNumber?: string;
    dob?: string;
    houseNo?: string;
    buildingName?: string;
    street?: string;
    area?: string;
    city?: string;
    age: number | null;
    memberCode: string;
    heightCm?: number | null;
    sex?: string | null;
    goals?: string | null;
    medicalNotes?: string | null;
  };
  membership: {
    active: boolean;
    state?: string;
    planName: string;
    badge?: string;
    validUntil: string;
    graceEndDate?: string;
    daysLeft: number;
    inGracePeriod?: boolean;
    overdueDays?: number;
    graceDaysLeft?: number;
    delayedPayment?: boolean;
    delayDays?: number;
    delayNote?: string;
    delayUntil?: string;
  };
  analytics: {
    totalSessions: number;
    totalVolumeKg: number;
    monthAttendanceDays: number;
    daysElapsedInMonth: number;
    attendancePct: number;
    currentWeightKg: number | null;
    weightDeltaKg: number | null;
    weightHistory: { id: string; weightKg: number; dateLabel: string }[];
  };
  measurements: {
    id: string;
    weightKg: number | null;
    chestCm: number | null;
    waistCm: number | null;
    armsCm: number | null;
    hipsCm: number | null;
    thighsCm: number | null;
    notes: string;
    dateLabel: string;
  }[];
  sessions: {
    sessionId: string;
    title: string;
    dateLabel: string;
    exerciseCount: number;
    totalSets: number;
    totalVolumeKg: number;
  }[];
  photos: {
    id: string;
    label: string;
    dateLabel: string;
    downloadUrl: string;
  }[];
  reports: {
    id: string;
    label: string;
    fileName: string;
    dateLabel: string;
    downloadUrl: string;
  }[];
};

type TrainerDashboardData = {
  user: {
    id: string;
    fullName: string;
    firstName: string;
    email: string;
    initials: string;
    avatarUrl: string | null;
    role: string;
    staffCode: string;
  };
  today: {
    dateLabel: string;
    greeting: string;
  };
  stats: {
    totalClients: number;
    assignedClients: number;
    activeMemberships: number;
    delayedPayments?: number;
    gracePeriodClients?: number;
    todaySessions: number;
    completedToday: number;
    totalPlans: number;
    totalExercises: number;
    totalVideos: number;
  };
  clients: ClientSummary[];
  exercises: ExerciseRow[];
  plans: PlanRow[];
  workoutCategories?: string[];
  schedule: ScheduleRow[];
  recentSessions: RecentSessionRow[];
  videos: VideoRow[];
};

type TrainerModal = null | "schedule" | "plan" | "editPlan" | "exercise" | "clientDetail" | "videoPlayer" | "delayPayment";

const MUSCLE_GROUPS = ["Chest", "Back", "Legs", "Shoulders", "Arms", "Core", "Cardio", "Full Body"];
const EQUIPMENT_OPTIONS = [
  "Dumbbell",
  "Barbell",
  "Cable",
  "Machine",
  "Bodyweight",
  "Kettlebell",
  "Smith Machine",
  "Resistance Band",
  "Cardio Machine",
];

function formatWorkoutCategory(equipment?: string, muscleGroup?: string): string {
  const eq = (equipment || "").trim();
  const mg = (muscleGroup || "").trim();
  if (eq && mg) {
    return mg.toLowerCase().includes(eq.toLowerCase()) ? mg : `${eq} ${mg}`;
  }
  return mg || eq || "General";
}

const navItems = [
  { label: "Overview", icon: "home" },
  { label: "Clients", icon: "users" },
  { label: "Workouts", icon: "dumbbell" },
  { label: "Schedule", icon: "calendar" },
  { label: "Videos", icon: "play" },
  { label: "Profile", icon: "user" },
];

function formatLocalIsoDate(d: Date): string {
  const yyyy = d.getFullYear();
  const mm = String(d.getMonth() + 1).padStart(2, "0");
  const dd = String(d.getDate()).padStart(2, "0");
  return `${yyyy}-${mm}-${dd}`;
}

function getTodayIsoDate(): string {
  return formatLocalIsoDate(new Date());
}

function getTomorrowIsoDate(): string {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  return formatLocalIsoDate(d);
}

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

function resolveInitialTrainerTab(): string {
  const path = window.location.pathname;
  if (path === "/trainer/clients") return "Clients";
  if (path === "/trainer/workout-builder" || path === "/trainer/exercise-library") return "Workouts";
  if (path === "/trainer/workout-schedule") return "Schedule";
  if (path === "/trainer/video-library" || path === "/admin/video-library") return "Videos";
  return "Overview";
}

function getUpcomingWeekDays(): { iso: string; label: string }[] {
  const out: { iso: string; label: string }[] = [];
  const base = new Date();
  for (let i = 1; i <= 7; i++) {
    const d = new Date(base);
    d.setDate(base.getDate() + i);
    const iso = d.toISOString().slice(0, 10);
    const label = d.toLocaleDateString("en-US", { weekday: "short", day: "numeric", month: "short" });
    out.push({ iso, label });
  }
  return out;
}

export default function TrainerDashboard({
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
  const [activeNav, setActiveNav] = useState(resolveInitialTrainerTab);
  const [data, setData] = useState<TrainerDashboardData | null>(() =>
    loadSnapshot<TrainerDashboardData>(SNAPSHOT_KEYS.TRAINER_DASHBOARD)
  );
  const [loading, setLoading] = useState(() => !loadSnapshot(SNAPSHOT_KEYS.TRAINER_DASHBOARD));
  const [isOnline, setIsOnline] = useState<boolean>(() => navigator.onLine);
  const [queuedCount, setQueuedCount] = useState(0);
  const [syncingQueue, setSyncingQueue] = useState(false);
  const [error, setError] = useState("");
  const [toast, setToast] = useState("");
  const [modal, setModal] = useState<TrainerModal>(null);
  const [lightboxPhoto, setLightboxPhoto] = useState<{ url: string; label: string; dateLabel?: string } | null>(null);
  const [clientSearch, setClientSearch] = useState("");
  const [clientFilter, setClientFilter] = useState<"active" | "all">("active");
  const [workoutsSubtab, setWorkoutsSubtab] = useState<"plans" | "exercises">("plans");
  const [workoutCategoryFilter, setWorkoutCategoryFilter] = useState<string>("All");
  const [scheduleCategoryFilter, setScheduleCategoryFilter] = useState<string>("All");
  const [scheduleOnlyActiveClients, setScheduleOnlyActiveClients] = useState<boolean>(true);
  const [sendStep, setSendStep] = useState<1 | 2 | 3>(1);
  const [schedClientSearch, setSchedClientSearch] = useState<string>("");
  const [schedWorkoutSearch, setSchedWorkoutSearch] = useState<string>("");
  const [showCustomDate, setShowCustomDate] = useState<boolean>(false);
  const [planExCategoryFilter, setPlanExCategoryFilter] = useState<string>("All");
  const [scheduleMode, setScheduleMode] = useState<"nextDay" | "weekly">("nextDay");
  const [schedClientIds, setSchedClientIds] = useState<string[]>([]);
  const [schedPlanIds, setSchedPlanIds] = useState<string[]>([]);
  const [weeklyDates, setWeeklyDates] = useState<string[]>(() => [getTomorrowIsoDate()]);
  const [exPhotoFile, setExPhotoFile] = useState<File | null>(null);
  const [uploadingAvatar, setUploadingAvatar] = useState(false);
  const [editingPlan, setEditingPlan] = useState<{
    id: string;
    title: string;
    category: string;
    notes: string;
    exercises: {
      id: string;
      exerciseId: string;
      name: string;
      targetSets: number;
      targetReps: string;
      restSeconds: number;
      coachNotes: string;
      photoUrl?: string | null;
    }[];
  } | null>(null);
  const [loadingEditPlan, setLoadingEditPlan] = useState(false);
  const [savingEditPlan, setSavingEditPlan] = useState(false);
  const staffAvatarInputRef = useRef<HTMLInputElement | null>(null);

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

  // Client detail modal
  const [clientDetail, setClientDetail] = useState<ClientDetail | null>(null);
  const [loadingDetail, setLoadingDetail] = useState(false);

  // Schedule form (default date = tomorrow, no time field, duration & note optional)
  const [schedForm, setSchedForm] = useState({
    clientId: "",
    planId: "",
    date: getTomorrowIsoDate(),
    durationMin: "",
    trainerNote: "",
  });
  const [savingSched, setSavingSched] = useState(false);

  // Exercise form
  const [exForm, setExForm] = useState({ name: "", muscleGroup: "Chest", equipment: "Dumbbell" });
  const [savingEx, setSavingEx] = useState(false);

  // Plan builder form
  const [planForm, setPlanForm] = useState({ title: "", category: "", notes: "", clientId: "" });

  // Delay payment modal state
  const [delayTarget, setDelayTarget] = useState<{ id: string; fullName: string } | null>(null);
  const [delayDays, setDelayDays] = useState("5");
  const [delayNote, setDelayNote] = useState("");
  const [savingDelay, setSavingDelay] = useState(false);
  const [planExercises, setPlanExercises] = useState<
    { exerciseId: string; name: string; targetSets: string; targetReps: string; restSeconds: string; coachNotes: string }[]
  >([]);
  const [selectedExId, setSelectedExId] = useState("");
  const [savingPlan, setSavingPlan] = useState(false);

  // Video forms
  const [videoForm, setVideoForm] = useState({ title: "", muscleGroup: "", youtubeUrl: "" });
  const [savingVideo, setSavingVideo] = useState(false);
  const [shareTargetByVideo, setShareTargetByVideo] = useState<Record<string, string>>({});
  const [playingVideo, setPlayingVideo] = useState<{ title: string; youtubeId: string } | null>(null);

  const announce = useCallback((message: string) => {
    setToast(message);
    window.setTimeout(() => setToast(""), 2800);
  }, []);

  const fetchDashboard = useCallback(async () => {
    try {
      const res = await fetch("/api/trainer/dashboard", { credentials: "same-origin" });
      if (res.status === 401) {
        onLogout();
        return;
      }
      if (!res.ok) {
        throw new Error("Could not load trainer dashboard.");
      }
      const json = (await res.json()) as TrainerDashboardData;
      saveSnapshot(SNAPSHOT_KEYS.TRAINER_DASHBOARD, json);
      setData(json);
      setSchedForm((prev) => ({
        ...prev,
        clientId: prev.clientId || json.clients[0]?.id || "",
        planId: prev.planId && json.plans.some((p) => p.id === prev.planId) ? prev.planId : json.plans[0]?.id || "",
      }));
      setSelectedExId((prev) =>
        prev && json.exercises.some((ex) => ex.id === prev) ? prev : json.exercises[0]?.id || ""
      );
      setError("");
    } catch (err) {
      const cached = loadSnapshot<TrainerDashboardData>(SNAPSHOT_KEYS.TRAINER_DASHBOARD);
      if (cached) {
        setData(cached);
        setError("");
      } else {
        setError(err instanceof Error ? err.message : "Network error loading trainer dashboard.");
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

  const openScheduleModal = (presetClientId?: string, presetPlanId?: string) => {
    setSchedClientIds(presetClientId ? [presetClientId] : []);
    setSchedPlanIds(presetPlanId ? [presetPlanId] : []);
    setSchedForm((prev) => ({
      ...prev,
      clientId: presetClientId || "",
      planId: presetPlanId || "",
      date: getTomorrowIsoDate(),
    }));
    setScheduleMode("nextDay");
    setWeeklyDates([getTomorrowIsoDate()]);
    setSendStep(1);
    setSchedClientSearch("");
    setSchedWorkoutSearch("");
    setActiveNav("Schedule");
    setModal(null);
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const openEditPlanModal = async (planId: string) => {
    setModal("editPlan");
    setLoadingEditPlan(true);
    setEditingPlan(null);
    window.history.pushState({ aniketOverlay: "modal" }, "");
    try {
      const res = await fetch(`/api/trainer/plans/${planId}`, { credentials: "same-origin" });
      if (!res.ok) throw new Error("Could not load workout");
      const json = await res.json();
      setEditingPlan({
        id: json.id,
        title: json.title || "Workout",
        category: json.category || "",
        notes: json.notes || "",
        exercises: Array.isArray(json.exercises) ? json.exercises : [],
      });
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not load workout");
      closeModal();
    } finally {
      setLoadingEditPlan(false);
    }
  };

  const handleSaveEditPlan = async (e: FormEvent) => {
    e.preventDefault();
    if (!editingPlan || savingEditPlan) return;
    setSavingEditPlan(true);
    const editPayload = {
      notes: editingPlan.notes,
      exercises: editingPlan.exercises,
    };
    try {
      if (!navigator.onLine) {
        await enqueueMutation({
          url: `/api/trainer/plans/${editingPlan.id}`,
          method: "PUT",
          body: editPayload,
          label: `Update ${editingPlan.title}`,
        });
        announce("Saved offline — will sync automatically when online.");
        closeModal();
        return;
      }
      const csrfRes = await fetch("/auth/csrf-token", { credentials: "same-origin" });
      const csrf = (await csrfRes.json().catch(() => ({}))) as { token?: string };
      if (!csrfRes.ok || !csrf.token) {
        throw new Error("Session expired. Please sign in again.");
      }
      const res = await fetch(`/api/trainer/plans/${editingPlan.id}`, {
        method: "PUT",
        credentials: "same-origin",
        headers: {
          "Content-Type": "application/json",
          "X-CSRF-TOKEN": csrf.token,
        },
        body: JSON.stringify(editPayload),
      });
      if (!res.ok) {
        const errJson = (await res.json().catch(() => ({}))) as { message?: string };
        throw new Error(errJson.message || "Could not save workout");
      }
      announce("Workout sets & reps updated!");
      closeModal();
      await fetchDashboard();
    } catch (err) {
      if (isNetworkError(err)) {
        await enqueueMutation({
          url: `/api/trainer/plans/${editingPlan.id}`,
          method: "PUT",
          body: editPayload,
          label: `Update ${editingPlan.title}`,
        });
        announce("Saved offline — will sync automatically when online.");
        closeModal();
        return;
      }
      announce(err instanceof Error ? err.message : "Could not save workout");
    } finally {
      setSavingEditPlan(false);
    }
  };

  const handleOpenClientDetail = async (clientId: string) => {
    setModal("clientDetail");
    setLoadingDetail(true);
    setClientDetail(null);
    try {
      const res = await fetch(`/api/trainer/clients/${clientId}`, { credentials: "same-origin" });
      if (!res.ok) throw new Error("Could not load client details.");
      const json = (await res.json()) as ClientDetail;
      setClientDetail(json);
    } catch (err) {
      announce(err instanceof Error ? err.message : "Error loading client.");
      setModal(null);
    } finally {
      setLoadingDetail(false);
    }
  };

  const handleAssignClient = async (clientId: string) => {
    try {
      const res = await postJson(`/api/trainer/clients/${clientId}/assign`);
      announce((res.message as string) || "Client assigned");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not assign client.");
    }
  };

  const handleToggleMembership = async (clientId: string, activate: boolean) => {
    try {
      const res = await postJson(`/api/trainer/clients/${clientId}/membership`, {
        action: activate ? "ACTIVATE" : "DEACTIVATE",
        days: 30,
        planName: "Monthly Membership",
      });
      announce((res.message as string) || "Membership updated");
      await fetchDashboard();
      if (modal === "clientDetail" && clientDetail?.profile.id === clientId) {
        await handleOpenClientDetail(clientId);
      }
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not update membership.");
    }
  };

  const openDelayPaymentModal = (clientId: string, fullName: string) => {
    setDelayTarget({ id: clientId, fullName });
    setDelayDays("5");
    setDelayNote("");
    setModal("delayPayment");
  };

  const handleDelayPaymentSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!delayTarget || savingDelay) return;
    const parsedDays = parseInt(delayDays, 10);
    if (!Number.isFinite(parsedDays) || parsedDays < 1 || parsedDays > 365) {
      announce("Enter extension days between 1 and 365.");
      return;
    }
    setSavingDelay(true);
    try {
      const res = await postJson(`/api/trainer/clients/${delayTarget.id}/membership`, {
        action: "DELAY_PAYMENT",
        days: parsedDays,
        note: delayNote.trim(),
      });
      announce((res.message as string) || "Delay Payment extension saved.");
      setModal(null);
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not extend membership.");
    } finally {
      setSavingDelay(false);
    }
  };

  const handleStaffAvatarUpload = async (file: File | null) => {
    if (!file) return;
    setUploadingAvatar(true);
    try {
      const csrfRes = await fetch("/auth/csrf-token", { credentials: "same-origin" });
      const csrf = (await csrfRes.json()) as { token?: string };
      if (!csrfRes.ok || !csrf.token) throw new Error("Session expired.");
      const form = new FormData();
      form.append("file", file);
      const res = await fetch("/api/trainer/avatar", {
        method: "POST",
        credentials: "same-origin",
        headers: { "X-CSRF-TOKEN": csrf.token },
        body: form,
      });
      const json = (await res.json().catch(() => ({}))) as { message?: string };
      if (!res.ok) throw new Error(json.message || "Could not upload photo.");
      announce(json.message || "Profile photo updated");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not upload profile photo.");
    } finally {
      setUploadingAvatar(false);
      if (staffAvatarInputRef.current) staffAvatarInputRef.current.value = "";
    }
  };

  const handleCreateExercise = async (e: FormEvent) => {
    e.preventDefault();
    if (savingEx) return;
    setSavingEx(true);
    try {
      const res = await postJson("/api/trainer/exercises", {
        ...exForm,
        category: formatWorkoutCategory(exForm.equipment, exForm.muscleGroup),
      });
      const createdId = res.id as string | undefined;
      if (createdId && exPhotoFile) {
        const csrfRes = await fetch("/auth/csrf-token", { credentials: "same-origin" });
        const csrf = (await csrfRes.json()) as { token?: string };
        if (csrfRes.ok && csrf.token) {
          const form = new FormData();
          form.append("file", exPhotoFile);
          const photoRes = await fetch(`/api/trainer/exercises/${createdId}/photo`, {
            method: "POST",
            credentials: "same-origin",
            headers: { "X-CSRF-TOKEN": csrf.token },
            body: form,
          });
          if (!photoRes.ok) {
            const errJson = (await photoRes.json().catch(() => ({}))) as { message?: string };
            announce(errJson.message || "Exercise added, but photo upload failed.");
            setExForm({ name: "", muscleGroup: exForm.muscleGroup, equipment: exForm.equipment });
            setExPhotoFile(null);
            setModal(null);
            await fetchDashboard();
            return;
          }
        }
      }
      announce((res.message as string) || "Exercise added");
      setExForm({ name: "", muscleGroup: exForm.muscleGroup, equipment: exForm.equipment });
      setExPhotoFile(null);
      setModal(null);
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not add exercise.");
    } finally {
      setSavingEx(false);
    }
  };

  const handleDeleteExercise = async (exerciseId: string) => {
    try {
      const res = await postJson(`/api/trainer/exercises/${exerciseId}/delete`);
      announce((res.message as string) || "Exercise deleted");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not delete exercise.");
    }
  };

  const handleAddExerciseToPlan = () => {
    if (!data || !selectedExId) return;
    const found = data.exercises.find((ex) => ex.id === selectedExId);
    if (!found) return;
    setPlanExercises((prev) => [
      ...prev,
      {
        exerciseId: found.id,
        name: found.name,
        targetSets: "3",
        targetReps: "8-12",
        restSeconds: "90",
        coachNotes: "",
      },
    ]);
  };

  const handleCreatePlan = async (e: FormEvent) => {
    e.preventDefault();
    if (savingPlan) return;
    setSavingPlan(true);
    try {
      const payload = {
        title: planForm.title,
        category: planForm.category.trim(),
        notes: planForm.notes,
        clientId: planForm.clientId || null,
        exercises: planExercises.map((ex) => ({
          exerciseId: ex.exerciseId,
          targetSets: parseInt(ex.targetSets, 10) || 3,
          targetReps: ex.targetReps || "8-12",
          restSeconds: parseInt(ex.restSeconds, 10) || 90,
          coachNotes: ex.coachNotes,
        })),
      };
      const res = await postJson("/api/trainer/plans", payload);
      announce((res.message as string) || "Plan created");
      setPlanForm({ title: "", category: "", notes: "", clientId: "" });
      setPlanExercises([]);
      setModal(null);
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not create plan.");
    } finally {
      setSavingPlan(false);
    }
  };

  const handleDeletePlan = async (planId: string) => {
    try {
      const res = await postJson(`/api/trainer/plans/${planId}/delete`);
      announce((res.message as string) || "Plan deleted");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not delete plan.");
    }
  };

  const submitSchedule = async () => {
    if (savingSched) return;
    const targets = schedClientIds.length > 0 ? schedClientIds : schedForm.clientId ? [schedForm.clientId] : [];
    const targetPlans = schedPlanIds.length > 0 ? schedPlanIds : schedForm.planId ? [schedForm.planId] : [];
    const dates = scheduleMode === "weekly" ? weeklyDates : [schedForm.date];
    if (targets.length === 0 || targetPlans.length === 0 || dates.length === 0) {
      announce("Select at least one client, one workout, and date(s).");
      return;
    }
    setSavingSched(true);
    try {
      const res = await postJson("/api/trainer/schedule", {
        clientIds: targets,
        planIds: targetPlans,
        planId: targetPlans[0],
        dates,
        durationMin: schedForm.durationMin,
        trainerNote: schedForm.trainerNote,
      });
      announce((res.message as string) || "Workout scheduled");
      setSchedForm((prev) => ({ ...prev, durationMin: "", trainerNote: "" }));
      setSchedPlanIds([]);
      setSendStep(1);
      setModal(null);
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not schedule workout.");
    } finally {
      setSavingSched(false);
    }
  };

  const handleScheduleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    await submitSchedule();
  };

  const handleMarkAttendance = async (scheduleId: string, status: "PRESENT" | "ABSENT" | "CANCELLED") => {
    try {
      const res = await postJson(`/api/trainer/schedule/${scheduleId}/attendance`, { status });
      announce((res.message as string) || "Attendance updated");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not update attendance.");
    }
  };

  const handleAddVideo = async (e: FormEvent) => {
    e.preventDefault();
    if (savingVideo) return;
    setSavingVideo(true);
    try {
      const res = await postJson("/api/trainer/videos", videoForm);
      announce((res.message as string) || "Video added");
      setVideoForm({ title: "", muscleGroup: "", youtubeUrl: "" });
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not add video.");
    } finally {
      setSavingVideo(false);
    }
  };

  const handleDeleteVideo = async (videoId: string) => {
    try {
      const res = await postJson(`/api/trainer/videos/${videoId}/delete`);
      announce((res.message as string) || "Video deleted");
      await fetchDashboard();
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not delete video.");
    }
  };

  const handleShareVideo = async (videoId: string) => {
    const clientId = shareTargetByVideo[videoId] || data?.clients[0]?.id;
    if (!clientId) {
      announce("No client selected to share with.");
      return;
    }
    try {
      const res = await postJson(`/api/trainer/videos/${videoId}/share`, { clientId });
      announce((res.message as string) || "Video shared for 24h");
    } catch (err) {
      announce(err instanceof Error ? err.message : "Could not share video.");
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
          <p>Loading trainer console...</p>
        </main>
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className={dark ? "app dark" : "app light"}>
        <main className="phone-shell dashboard-loading">
          <p>{error || "Unable to load trainer dashboard."}</p>
          <button className="screen-primary" onClick={fetchDashboard}>
            <span>Retry</span>
            <Icon name="arrow" size={16} />
          </button>
        </main>
      </div>
    );
  }

  const { user, today, stats, clients, exercises, plans, schedule, recentSessions, videos } = data;
  const todayPct = stats.todaySessions > 0 ? Math.round((stats.completedToday * 100) / stats.todaySessions) : 0;
  const compactRingCirc = 169.65;
  const compactRingOffset = compactRingCirc * (1 - Math.min(100, Math.max(0, todayPct)) / 100);
  const activeClientsList = clients.filter((c) => Boolean(c.membershipActive));
  const baseClients = clientFilter === "active" ? activeClientsList : clients;
  const filteredClients = baseClients.filter(
    (c) =>
      c.fullName.toLowerCase().includes(clientSearch.toLowerCase()) ||
      c.email.toLowerCase().includes(clientSearch.toLowerCase())
  );
  const categorySet = new Set<string>(data.workoutCategories || []);
  for (const p of plans) {
    if (p.category) categorySet.add(p.category);
  }
  for (const ex of exercises) {
    const cat = ex.category || formatWorkoutCategory(ex.equipment, ex.muscleGroup);
    if (cat) categorySet.add(cat);
  }
  const allCategories = ["All", ...Array.from(categorySet).sort((a, b) => a.localeCompare(b))];
  const filteredPlans =
    workoutCategoryFilter === "All"
      ? plans
      : plans.filter((p) => (p.category || "General") === workoutCategoryFilter);
  const filteredExercises =
    workoutCategoryFilter === "All"
      ? exercises
      : exercises.filter((ex) => (ex.category || formatWorkoutCategory(ex.equipment, ex.muscleGroup)) === workoutCategoryFilter);
  const schedulePlans = plans.filter((p) => {
    const matchesCat = scheduleCategoryFilter === "All" || (p.category || "General") === scheduleCategoryFilter;
    const q = schedWorkoutSearch.trim().toLowerCase();
    const matchesQuery =
      !q ||
      p.title.toLowerCase().includes(q) ||
      (p.category || "").toLowerCase().includes(q) ||
      (p.notes || "").toLowerCase().includes(q);
    return matchesCat && matchesQuery;
  });
  const baseScheduleClients = scheduleOnlyActiveClients ? activeClientsList : clients;
  const scheduleClients = baseScheduleClients.filter((c) => {
    const q = schedClientSearch.trim().toLowerCase();
    if (!q) return true;
    return (
      c.fullName.toLowerCase().includes(q) ||
      c.email.toLowerCase().includes(q) ||
      (c.medicalNotes || "").toLowerCase().includes(q) ||
      (c.lastWorkoutTitle || "").toLowerCase().includes(q)
    );
  });
  const planPickerExercises =
    planExCategoryFilter === "All"
      ? exercises
      : exercises.filter((ex) => (ex.category || formatWorkoutCategory(ex.equipment, ex.muscleGroup)) === planExCategoryFilter);

  return (
    <div className={dark ? "app dark" : "app light"}>
      <main className="phone-shell">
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
            <span className="pill">{user.role}</span>
            <button
              className="icon-button"
              onClick={onToggleDark}
              aria-label={dark ? "Switch to light mode" : "Switch to dark mode"}
            >
              <Icon name={dark ? "sun" : "moon"} size={18} />
            </button>
            <button
              className="avatar profile-avatar"
              aria-label="Open trainer profile"
              onClick={() => setActiveNav("Profile")}
            >
              {user.avatarUrl ? <img src={user.avatarUrl} alt={user.firstName} /> : user.initials}
            </button>
          </div>
        </header>

        {activeNav === "Overview" && (
          <>
            <section className="greeting">
              <div>
                <p>{today.dateLabel}</p>
                <h1>
                  {today.greeting}, <strong>{user.firstName}</strong>
                </h1>
              </div>
              <div className="readiness is-active">
                <span />
                Coach Console
              </div>
            </section>

            <section className="workout-card">
              <div className="workout-glow" />
              <div className="workout-topline">
                <div className="active-badge">
                  <span /> Today’s coaching load
                </div>
                <span className="exercise-count">
                  <b>{stats.completedToday}</b> / {stats.todaySessions} completed
                </span>
              </div>
              <div className="workout-body">
                <div className="workout-copy">
                  <span className="eyebrow">Trainer command</span>
                  <h2>{stats.assignedClients} Active Clients</h2>
                  <p>
                    {stats.todaySessions > 0
                      ? `${stats.todaySessions} session${stats.todaySessions > 1 ? "s" : ""} scheduled today · ${stats.activeMemberships} active plans`
                      : "Schedule a workout plan for tomorrow or manage exercises & clients"}
                  </p>
                  <div className="workout-meta">
                    <span>{stats.totalPlans} plans</span>
                    <i />
                    <span>{stats.totalExercises} exercises</span>
                    <i />
                    <span>{stats.totalVideos} videos</span>
                  </div>
                </div>
                <div className="activity-ring compact-ring" aria-label={`${todayPct} percent sessions completed`}>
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
                    <span>{todayPct}%</span>
                    <small>today</small>
                  </div>
                </div>
              </div>
              <button className="start-button" onClick={() => openScheduleModal()}>
                <span>
                  <Icon name="calendar" size={18} /> Schedule client workout
                </span>
                <Icon name="arrow" size={18} />
              </button>
            </section>

            <section className="quick-section">
              <div className="section-heading compact">
                <div>
                  <span className="section-kicker">Coaching tools</span>
                  <h2>Quick Actions</h2>
                </div>
              </div>
              <div className="quick-grid">
                <button onClick={() => setActiveNav("Clients")}>
                  <span>
                    <Icon name="users" size={22} />
                  </span>
                  <small>Clients</small>
                </button>
                <button onClick={() => setActiveNav("Workouts")}>
                  <span>
                    <Icon name="dumbbell" size={22} />
                  </span>
                  <small>Workouts</small>
                </button>
                <button onClick={() => setActiveNav("Schedule")}>
                  <span>
                    <Icon name="calendar" size={22} />
                  </span>
                  <small>Schedule</small>
                </button>
                <button onClick={() => setActiveNav("Videos")}>
                  <span>
                    <Icon name="play" size={22} />
                  </span>
                  <small>Videos</small>
                </button>
              </div>
            </section>

            <section className="progress-section">
              <div className="section-heading">
                <div>
                  <span className="section-kicker">Completion status</span>
                  <h2>Scheduled Workouts</h2>
                </div>
                <button onClick={() => openScheduleModal()}>
                  Schedule <Icon name="plus" size={15} />
                </button>
              </div>
              {schedule.length === 0 ? (
                <div className="empty-card">
                  <Icon name="calendar" size={28} />
                  <h3>No upcoming sessions</h3>
                  <p>Tap Schedule client workout above to assign a workout plan.</p>
                </div>
              ) : (
                <div className="modal-list">
                  {schedule.slice(0, 8).map((s) => {
                    const isDone = Boolean(s.completed) || s.status === "PRESENT" || s.status === "COMPLETED";
                    return (
                      <div key={s.scheduleId} className="trainer-list-card">
                        <div className="modal-row-top">
                          <div>
                            <strong>{s.clientName}</strong>
                            <small>
                              {s.planTitle}{s.category ? ` (${s.category})` : ""} · {s.dateLabel} · {s.durationMin} min
                            </small>
                          </div>
                          <span className={`status-dot-pill ${isDone ? "is-done" : "is-pending"}`}>
                            <i className="status-dot" aria-hidden="true" />
                            {isDone ? "Completed" : "Pending"}
                          </span>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </section>

            {recentSessions.length > 0 && (
              <section className="progress-section">
                <div className="section-heading">
                  <div>
                    <span className="section-kicker">Client logs</span>
                    <h2>Recent Workouts</h2>
                  </div>
                </div>
                <div className="modal-list">
                  {recentSessions.slice(0, 5).map((rs) => (
                    <div key={rs.sessionId} className="trainer-list-card">
                      <div className="modal-row-top">
                        <div>
                          <strong>{rs.clientName}</strong>
                          <small>
                            {rs.title} · {rs.dateLabel}
                          </small>
                        </div>
                        <span className="pill">{Number(rs.totalVolumeKg).toLocaleString()} kg</span>
                      </div>
                    </div>
                  ))}
                </div>
              </section>
            )}
          </>
        )}

        {activeNav === "Clients" && (
          <section className="app-screen">
            <div className="screen-title">
              <span className="section-kicker">Roster &amp; analytics</span>
              <div>
                <h1>Clients</h1>
                <span>{stats.totalClients} total</span>
              </div>
              <p>Tap any client to view full analytics, measurements with dates &amp; photos</p>
            </div>

            <div className="trainer-subtabs" style={{ gridTemplateColumns: "repeat(2, 1fr)" }}>
              <button
                type="button"
                className={clientFilter === "active" ? "active" : ""}
                onClick={() => setClientFilter("active")}
              >
                Active Members ({activeClientsList.length})
              </button>
              <button
                type="button"
                className={clientFilter === "all" ? "active" : ""}
                onClick={() => setClientFilter("all")}
              >
                All Clients ({clients.length})
              </button>
            </div>

            <div className="trainer-search-box">
              <input
                type="text"
                placeholder="Search client by name or email..."
                value={clientSearch}
                onChange={(e) => setClientSearch(e.target.value)}
              />
            </div>

            {filteredClients.length === 0 ? (
              <div className="empty-card">
                <Icon name="users" size={30} />
                <h3>No matching clients</h3>
                <p>Only clients with an active membership (including 2-day grace or Delay Payment) appear here.</p>
              </div>
            ) : (
              <div className="modal-list">
                {filteredClients.map((c) => (
                  <div
                    key={c.id}
                    role="button"
                    tabIndex={0}
                    className="trainer-list-card trainer-list-card--clickable"
                    onClick={() => handleOpenClientDetail(c.id)}
                    onKeyDown={(e) => {
                      if (e.key === "Enter" || e.key === " ") {
                        e.preventDefault();
                        handleOpenClientDetail(c.id);
                      }
                    }}
                  >
                    <div className="trainer-client-head">
                      <div className="avatar coach-avatar">
                        {c.avatarUrl ? <img src={c.avatarUrl} alt={c.fullName} /> : c.initials}
                      </div>
                      <div className="trainer-client-copy">
                        <strong>{c.fullName}</strong>
                        <small>
                          {c.email} · {c.memberCode}
                        </small>
                        <small>
                          {c.totalSessions} workouts · {c.photoCount ?? 0} photos ·{" "}
                          {c.membershipActive
                            ? c.inGracePeriod
                              ? `${c.membershipPlan} · Overdue day ${c.overdueDays ?? 1}/2`
                              : c.delayedPayment
                              ? `Delay Payment (+${c.delayDays ?? 0}d until ${c.delayUntil})`
                              : `${c.membershipPlan} (${c.membershipDaysLeft}d left + 2d grace)`
                            : c.membershipState === "EXPIRED"
                            ? "Expired"
                            : "No active plan"}
                        </small>
                      </div>
                      <span
                        className={`pill ${
                          c.inGracePeriod
                            ? "pill-overdue"
                            : c.delayedPayment
                            ? "pill-delay"
                            : c.membershipActive
                            ? "pill-active"
                            : ""
                        }`}
                      >
                        {c.inGracePeriod
                          ? `Overdue ${c.overdueDays ?? 1}/2`
                          : c.delayedPayment
                          ? "Delay Payment"
                          : c.membershipActive
                          ? "Active"
                          : c.membershipState === "EXPIRED"
                          ? "Expired"
                          : "Inactive"}
                      </span>
                    </div>

                    {c.delayedPayment && c.delayNote && (
                      <div className="client-report-note client-delay-note">
                        <Icon name="calendar" size={14} />
                        <span>
                          <strong>Delay Payment:</strong> {c.delayNote}
                        </span>
                      </div>
                    )}

                    {c.photoPreviews && c.photoPreviews.length > 0 && (
                      <div className="client-photo-strip" onClick={(e) => e.stopPropagation()}>
                        {c.photoPreviews.map((p) => (
                          <button
                            key={p.id}
                            type="button"
                            className="client-photo-thumb-btn"
                            onClick={() => openLightbox({ url: p.downloadUrl, label: `${c.fullName} · ${p.label}` })}
                            title={p.label}
                          >
                            <img src={p.downloadUrl} alt={p.label} loading="lazy" />
                          </button>
                        ))}
                      </div>
                    )}

                    {c.medicalNotes && c.medicalNotes.trim().toLowerCase() !== "none" && (
                      <div className="client-report-note">
                        <Icon name="clipboard" size={14} />
                        <span>
                          <strong>Medical:</strong> {c.medicalNotes}
                        </span>
                      </div>
                    )}

                    {c.latestReportNote && (
                      <div className="client-report-note">
                        <Icon name="file" size={14} />
                        <span>
                          <strong>Health Report:</strong> {c.latestReportNote}
                          {c.latestReportDate ? ` · ${c.latestReportDate}` : ""}
                        </span>
                      </div>
                    )}

                    <div className="trainer-card-actions" onClick={(e) => e.stopPropagation()}>
                      <button className="trainer-btn-primary" onClick={() => openScheduleModal(c.id)}>
                        Send Workout
                      </button>
                      <button
                        className="trainer-btn-delay"
                        onClick={() => openDelayPaymentModal(c.id, c.fullName)}
                      >
                        Delay Payment
                      </button>
                      {!c.assigned && (
                        <button className="trainer-btn-secondary" onClick={() => handleAssignClient(c.id)}>
                          Assign to Me
                        </button>
                      )}
                      <button
                        className="trainer-btn-secondary"
                        onClick={() => handleToggleMembership(c.id, !c.membershipActive)}
                      >
                        {c.membershipActive ? "Deactivate" : "Activate 30d"}
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        )}

        {activeNav === "Workouts" && (
          <section className="app-screen">
            <div className="screen-title">
              <span className="section-kicker">Workout &amp; exercise catalog</span>
              <div>
                <h1>Workouts</h1>
                <span>
                  {plans.length} plans · {exercises.length} exercises
                </span>
              </div>
              <p>Create workout plans (like Chest, Back, Legs) and exercises with form photos</p>
            </div>

            <div className="trainer-subtabs" style={{ gridTemplateColumns: "repeat(2, 1fr)" }}>
              <button
                type="button"
                className={workoutsSubtab === "plans" ? "active" : ""}
                onClick={() => setWorkoutsSubtab("plans")}
              >
                Workout Plans ({plans.length})
              </button>
              <button
                type="button"
                className={workoutsSubtab === "exercises" ? "active" : ""}
                onClick={() => setWorkoutsSubtab("exercises")}
              >
                Exercises ({exercises.length})
              </button>
            </div>

            {allCategories.length > 1 && (
              <div className="category-chip-bar" role="tablist" aria-label="Filter workouts by category">
                {allCategories.map((cat) => (
                  <button
                    key={cat}
                    type="button"
                    role="tab"
                    aria-selected={workoutCategoryFilter === cat}
                    className={`category-chip ${workoutCategoryFilter === cat ? "is-active" : ""}`}
                    onClick={() => setWorkoutCategoryFilter(cat)}
                  >
                    {cat}
                  </button>
                ))}
              </div>
            )}

            {workoutsSubtab === "plans" ? (
              <div className="modal-stack">
                <button className="screen-primary" onClick={() => setModal("plan")}>
                  <span>
                    <Icon name="plus" size={18} /> Build New Workout
                  </span>
                  <Icon name="arrow" size={18} />
                </button>

                {filteredPlans.length === 0 ? (
                  <div className="empty-card">
                    <Icon name="clipboard" size={28} />
                    <h3>No workouts{workoutCategoryFilter !== "All" ? ` in ${workoutCategoryFilter}` : " yet"}</h3>
                    <p>Add an exercise or build a workout above — then schedule it by category for clients.</p>
                  </div>
                ) : (
                  <div className="modal-list">
                    {filteredPlans.map((p) => (
                      <div key={p.id} className="trainer-list-card workout-plan-card" onDoubleClick={() => openEditPlanModal(p.id)}>
                        <div className="workout-plan-head">
                          {p.photoUrl ? (
                            <img className="workout-card-thumb" src={p.photoUrl} alt={p.title} loading="lazy" />
                          ) : (
                            <span className="picker-avatar picker-avatar-lg">
                              <Icon name="dumbbell" size={18} />
                            </span>
                          )}
                          <div className="workout-plan-meta">
                            <div className="title-with-chip">
                              <strong>{p.title}</strong>
                              {p.category && <span className="pill pill-cat">{p.category}</span>}
                            </div>
                            <small>
                              {p.exerciseCount} exercise{p.exerciseCount === 1 ? "" : "s"} · {p.clientName}
                            </small>
                            {p.notes && <small>{p.notes}</small>}
                          </div>
                        </div>
                        <div className="workout-plan-actions">
                          <button type="button" className="pill-link" onClick={() => openEditPlanModal(p.id)}>
                            Edit
                          </button>
                          <button type="button" className="pill-link" onClick={() => openScheduleModal(undefined, p.id)}>
                            Schedule
                          </button>
                          <button
                            type="button"
                            className="icon-del"
                            onClick={() => handleDeletePlan(p.id)}
                            aria-label={`Delete workout ${p.title}`}
                            title="Delete workout"
                          >
                            <Icon name="trash" size={14} />
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            ) : (
              <div className="modal-stack">
                <button className="screen-primary" onClick={() => setModal("exercise")}>
                  <span>
                    <Icon name="plus" size={18} /> Add Exercise + Photo
                  </span>
                  <Icon name="arrow" size={18} />
                </button>

                {filteredExercises.length === 0 ? (
                  <div className="empty-card">
                    <Icon name="dumbbell" size={28} />
                    <h3>No exercises{workoutCategoryFilter !== "All" ? ` in ${workoutCategoryFilter}` : " added yet"}</h3>
                    <p>Add exercises like Incline Dumbbell Press (Dumbbell Chest) with a form photo.</p>
                  </div>
                ) : (
                  <div className="modal-list">
                    {filteredExercises.map((ex) => {
                      const cat = ex.category || formatWorkoutCategory(ex.equipment, ex.muscleGroup);
                      return (
                      <div key={ex.id} className="trainer-list-card modal-row-top">
                        <div className="trainer-video-head">
                          {ex.photoUrl && (
                            <button
                              type="button"
                              className="client-photo-thumb-btn"
                              onClick={() => openLightbox({ url: ex.photoUrl!, label: ex.name })}
                            >
                              <img src={ex.photoUrl} alt={ex.name} loading="lazy" />
                            </button>
                          )}
                          <div>
                            <strong>{ex.name}</strong>
                            <small>
                              {ex.muscleGroup}
                              {ex.equipment ? ` · ${ex.equipment}` : ""}
                            </small>
                          </div>
                        </div>
                        <div className="modal-row-actions">
                          <span className="pill pill-cat">{cat}</span>
                          <button
                            className="icon-del"
                            onClick={() => handleDeleteExercise(ex.id)}
                            aria-label={`Delete exercise ${ex.name}`}
                            title="Delete exercise"
                          >
                            <Icon name="trash" size={14} />
                          </button>
                        </div>
                      </div>
                      );
                    })}
                  </div>
                )}
              </div>
            )}
          </section>
        )}

        {activeNav === "Schedule" && (
          <section className="app-screen">
            <div className="send-wizard-steps" role="tablist" aria-label="Send workout steps">
              <button
                type="button"
                role="tab"
                aria-selected={sendStep === 1}
                className={`send-step-tab ${sendStep === 1 ? "is-active" : ""}`}
                onClick={() => setSendStep(1)}
              >
                1. Clients ({activeClientsList.length})
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={sendStep === 2}
                disabled={schedClientIds.length === 0}
                className={`send-step-tab ${sendStep === 2 ? "is-active" : ""}`}
                onClick={() => setSendStep(2)}
              >
                2. Workouts ({plans.length})
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={sendStep === 3}
                disabled={schedClientIds.length === 0 || schedPlanIds.length === 0}
                className={`send-step-tab ${sendStep === 3 ? "is-active" : ""}`}
                onClick={() => setSendStep(3)}
              >
                3. Send
              </button>
            </div>

            <form className="send-wizard-form" onSubmit={handleScheduleSubmit}>
              {sendStep === 1 && (
                <div className="picker-section">
                  <div className="search-field">
                    <Icon name="search" size={16} />
                    <input
                      type="text"
                      placeholder="Search client, medical condition, or last workout..."
                      value={schedClientSearch}
                      onChange={(e) => setSchedClientSearch(e.target.value)}
                    />
                  </div>

                  <div className="modal-row-top">
                    <div className="category-chip-bar">
                      <button
                        type="button"
                        className={`category-chip ${scheduleOnlyActiveClients ? "is-active" : ""}`}
                        onClick={() => setScheduleOnlyActiveClients(true)}
                      >
                        Active Only ({activeClientsList.length})
                      </button>
                      <button
                        type="button"
                        className={`category-chip ${!scheduleOnlyActiveClients ? "is-active" : ""}`}
                        onClick={() => setScheduleOnlyActiveClients(false)}
                      >
                        All ({clients.length})
                      </button>
                    </div>
                    {scheduleClients.length > 0 && (
                      <button
                        type="button"
                        className="pill-link"
                        onClick={() =>
                          setSchedClientIds(
                            schedClientIds.length === scheduleClients.length ? [] : scheduleClients.map((c) => c.id)
                          )
                        }
                      >
                        {schedClientIds.length === scheduleClients.length ? "Clear" : "Select All"}
                      </button>
                    )}
                  </div>

                  {scheduleClients.length === 0 ? (
                    <p className="muted-note">
                      {scheduleOnlyActiveClients
                        ? "No active membership clients found. Tap 'All' to see all clients."
                        : "No clients found."}
                    </p>
                  ) : (
                    <div className="picker-list picker-list-full">
                      {scheduleClients.map((c) => {
                        const selected = schedClientIds.includes(c.id);
                        const hasMedical = Boolean(c.medicalNotes && c.medicalNotes.trim().toLowerCase() !== "none");
                        const lastWorkoutText = c.lastWorkoutTitle
                          ? `${c.lastWorkoutTitle}${c.lastWorkoutDate ? ` (${c.lastWorkoutDate})` : ""}`
                          : "None yet";
                        return (
                          <button
                            key={c.id}
                            type="button"
                            className={`picker-card picker-client-card ${selected ? "is-selected" : ""}`}
                            onClick={() =>
                              setSchedClientIds((prev) =>
                                prev.includes(c.id) ? prev.filter((id) => id !== c.id) : [...prev, c.id]
                              )
                            }
                          >
                            <span className="picker-avatar picker-avatar-lg">
                              {c.avatarUrl ? <img src={c.avatarUrl} alt={c.fullName} /> : c.initials}
                            </span>
                            <span className="picker-copy">
                              <span className="picker-title-row">
                                <strong>{c.fullName}</strong>
                                <span className={`picker-status-badge ${c.membershipActive ? "is-active" : ""}`}>
                                  {c.inGracePeriod
                                    ? `Overdue ${c.overdueDays ?? 1}/2`
                                    : c.delayedPayment
                                    ? `Delay +${c.delayDays ?? 0}d`
                                    : c.membershipBadge || (c.membershipActive ? "Active" : "Inactive")}
                                </span>
                              </span>
                              <span className="picker-meta-tags">
                                <span className={`picker-medical-tag ${hasMedical ? "has-condition" : ""}`}>
                                  Medical: {hasMedical ? c.medicalNotes : "None"}
                                </span>
                                <span className="picker-last-workout">
                                  Last workout: {lastWorkoutText}
                                </span>
                              </span>
                            </span>
                            <span className="picker-check">
                              <Icon name="check" size={14} />
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  )}

                  <div className="send-wizard-bar">
                    <span className="send-bar-status">
                      {schedClientIds.length} selected
                    </span>
                    <button
                      type="button"
                      className="modal-submit send-bar-primary"
                      disabled={schedClientIds.length === 0}
                      onClick={() => setSendStep(2)}
                    >
                      Select Workout →
                    </button>
                  </div>
                </div>
              )}

              {sendStep === 2 && (
                <div className="picker-section">
                  <div className="search-field">
                    <Icon name="search" size={16} />
                    <input
                      type="text"
                      placeholder="Search workout by title or category..."
                      value={schedWorkoutSearch}
                      onChange={(e) => setSchedWorkoutSearch(e.target.value)}
                    />
                  </div>

                  <div className="modal-row-top">
                    <span className="send-bar-status">
                      {schedulePlans.length} workouts · {schedPlanIds.length} selected
                    </span>
                    <div style={{ display: "flex", gap: 6 }}>
                      {schedulePlans.length > 0 && (
                        <button
                          type="button"
                          className="pill-link"
                          onClick={() =>
                            setSchedPlanIds(
                              schedPlanIds.length === schedulePlans.length ? [] : schedulePlans.map((p) => p.id)
                            )
                          }
                        >
                          {schedPlanIds.length === schedulePlans.length ? "Clear" : "Select All"}
                        </button>
                      )}
                      <button
                        type="button"
                        className="pill-link"
                        onClick={() => {
                          setActiveNav("Workouts");
                          setModal("plan");
                        }}
                      >
                        + New
                      </button>
                    </div>
                  </div>

                  {allCategories.length > 1 && (
                    <div className="category-chip-bar">
                      {allCategories.map((cat) => (
                        <button
                          key={cat}
                          type="button"
                          className={`category-chip ${scheduleCategoryFilter === cat ? "is-active" : ""}`}
                          onClick={() => setScheduleCategoryFilter(cat)}
                        >
                          {cat}
                        </button>
                      ))}
                    </div>
                  )}

                  {schedulePlans.length === 0 ? (
                    <div className="picker-empty">
                      <p className="muted-note">
                        No workouts{scheduleCategoryFilter !== "All" ? ` in ${scheduleCategoryFilter}` : " yet"}. Create one first.
                      </p>
                      <button
                        type="button"
                        className="trainer-btn-primary"
                        onClick={() => setModal("exercise")}
                      >
                        + Add Exercise
                      </button>
                    </div>
                  ) : (
                    <div className="picker-list picker-list-full">
                      {schedulePlans.map((p) => {
                        const selected = schedPlanIds.includes(p.id);
                        return (
                          <div
                            key={p.id}
                            className={`picker-card picker-workout-card ${selected ? "is-selected" : ""}`}
                            onClick={() =>
                              setSchedPlanIds((prev) =>
                                prev.includes(p.id) ? prev.filter((id) => id !== p.id) : [...prev, p.id]
                              )
                            }
                            onDoubleClick={() => openEditPlanModal(p.id)}
                            role="button"
                            tabIndex={0}
                            onKeyDown={(e) => {
                              if (e.key === "Enter" || e.key === " ") {
                                e.preventDefault();
                                setSchedPlanIds((prev) =>
                                  prev.includes(p.id) ? prev.filter((id) => id !== p.id) : [...prev, p.id]
                                );
                              }
                            }}
                          >
                            <span className="picker-avatar picker-avatar-lg">
                              {p.photoUrl ? (
                                <img src={p.photoUrl} alt={p.title} loading="lazy" />
                              ) : (
                                <Icon name="dumbbell" size={16} />
                              )}
                            </span>
                            <span className="picker-copy">
                              <span className="picker-title-row">
                                <strong>{p.title}</strong>
                                {p.category && <span className="pill pill-cat">{p.category}</span>}
                              </span>
                              <small>
                                {p.notes || `${p.exerciseCount} exercise${p.exerciseCount === 1 ? "" : "s"}`}
                              </small>
                            </span>
                            <button
                              type="button"
                              className="pill-link picker-edit-btn"
                              onClick={(e) => {
                                e.stopPropagation();
                                openEditPlanModal(p.id);
                              }}
                              title="Double-tap or click Edit to customize sets & reps"
                            >
                              Edit
                            </button>
                            <span className="picker-check">
                              <Icon name="check" size={14} />
                            </span>
                          </div>
                        );
                      })}
                    </div>
                  )}

                  <div className="send-date-strip">
                    <span className="send-date-label">Date:</span>
                    <div className="category-chip-bar" style={{ flex: 1 }}>
                      <button
                        type="button"
                        className={`category-chip ${scheduleMode === "nextDay" && !showCustomDate && schedForm.date === getTomorrowIsoDate() ? "is-active" : ""}`}
                        onClick={() => {
                          setScheduleMode("nextDay");
                          setShowCustomDate(false);
                          setSchedForm((prev) => ({ ...prev, date: getTomorrowIsoDate() }));
                        }}
                      >
                        Tomorrow
                      </button>
                      <button
                        type="button"
                        className={`category-chip ${scheduleMode === "nextDay" && !showCustomDate && schedForm.date === getTodayIsoDate() ? "is-active" : ""}`}
                        onClick={() => {
                          setScheduleMode("nextDay");
                          setShowCustomDate(false);
                          setSchedForm((prev) => ({ ...prev, date: getTodayIsoDate() }));
                        }}
                      >
                        Today
                      </button>
                      <button
                        type="button"
                        className={`category-chip ${showCustomDate || (scheduleMode === "nextDay" && schedForm.date !== getTomorrowIsoDate() && schedForm.date !== getTodayIsoDate()) ? "is-active" : ""}`}
                        onClick={() => {
                          setScheduleMode("nextDay");
                          setShowCustomDate((v) => !v);
                        }}
                      >
                        {schedForm.date !== getTomorrowIsoDate() && schedForm.date !== getTodayIsoDate()
                          ? schedForm.date
                          : "Any Date"}
                      </button>
                    </div>
                  </div>

                  {showCustomDate && (
                    <label className="form-field-stack" style={{ marginBottom: 4 }}>
                      <input
                        type="date"
                        value={schedForm.date}
                        onChange={(e) => {
                          setScheduleMode("nextDay");
                          setSchedForm((prev) => ({ ...prev, date: e.target.value }));
                        }}
                      />
                    </label>
                  )}

                  <div className="send-wizard-bar">
                    <button
                      type="button"
                      className="trainer-btn-secondary send-bar-back"
                      onClick={() => setSendStep(1)}
                    >
                      ← Clients
                    </button>
                    <button
                      type="button"
                      className="trainer-btn-secondary send-bar-next"
                      disabled={schedPlanIds.length === 0}
                      onClick={() => setSendStep(3)}
                    >
                      Weekly →
                    </button>
                    <button
                      type="button"
                      className="modal-submit send-bar-primary"
                      disabled={savingSched || schedClientIds.length === 0 || schedPlanIds.length === 0}
                      onClick={() => submitSchedule()}
                    >
                      {savingSched
                        ? "Sending..."
                        : `Send (${schedPlanIds.length})`}
                    </button>
                  </div>
                </div>
              )}

              {sendStep === 3 && (
                <div className="picker-section">
                  <div className="modal-row-top">
                    <span className="picker-label">
                      Step 3: Schedule & Send ({schedClientIds.length} client{schedClientIds.length === 1 ? "" : "s"} · {schedPlanIds.length} workout{schedPlanIds.length === 1 ? "" : "s"})
                    </span>
                  </div>

                  <div className="trainer-subtabs" style={{ gridTemplateColumns: "repeat(2, 1fr)" }}>
                    <button
                      type="button"
                      className={scheduleMode === "nextDay" ? "active" : ""}
                      onClick={() => setScheduleMode("nextDay")}
                    >
                      Next Day Workout
                    </button>
                    <button
                      type="button"
                      className={scheduleMode === "weekly" ? "active" : ""}
                      onClick={() => setScheduleMode("weekly")}
                    >
                      Weekly Workout Schedule
                    </button>
                  </div>

                  {scheduleMode === "nextDay" ? (
                    <label className="form-field-stack">
                      <span>Workout Date (defaults to tomorrow)</span>
                      <input
                        type="date"
                        required
                        value={schedForm.date}
                        onChange={(e) => setSchedForm({ ...schedForm, date: e.target.value })}
                      />
                    </label>
                  ) : (
                    <div className="picker-section">
                      <span className="picker-label">Select Days for Weekly Schedule ({weeklyDates.length} selected)</span>
                      <div className="weekly-day-chips">
                        {getUpcomingWeekDays().map((d) => {
                          const active = weeklyDates.includes(d.iso);
                          return (
                            <button
                              key={d.iso}
                              type="button"
                              className={`week-chip ${active ? "is-active" : ""}`}
                              onClick={() =>
                                setWeeklyDates((prev) =>
                                  prev.includes(d.iso) ? prev.filter((x) => x !== d.iso) : [...prev, d.iso]
                                )
                              }
                            >
                              {d.label}
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  )}

                  <div className="meas-grid">
                    <label>
                      <span>Duration min (Optional)</span>
                      <input
                        type="number"
                        min="10"
                        max="240"
                        placeholder="45"
                        value={schedForm.durationMin}
                        onChange={(e) => setSchedForm({ ...schedForm, durationMin: e.target.value })}
                      />
                    </label>
                    <label>
                      <span>Coach Note (Optional)</span>
                      <input
                        type="text"
                        placeholder="Optional cue"
                        value={schedForm.trainerNote}
                        onChange={(e) => setSchedForm({ ...schedForm, trainerNote: e.target.value })}
                      />
                    </label>
                  </div>

                  <div className="send-wizard-bar">
                    <button
                      type="button"
                      className="trainer-btn-secondary send-bar-back"
                      onClick={() => setSendStep(2)}
                    >
                      ← Workouts
                    </button>
                    <button
                      className="modal-submit send-bar-primary"
                      type="submit"
                      disabled={savingSched || schedClientIds.length === 0 || schedPlanIds.length === 0 || (scheduleMode === "weekly" && weeklyDates.length === 0)}
                    >
                      {savingSched
                        ? "Sending..."
                        : scheduleMode === "weekly"
                        ? `Send Weekly (${schedClientIds.length} × ${schedPlanIds.length} × ${weeklyDates.length}d)`
                        : `Send ${schedPlanIds.length} Workout${schedPlanIds.length === 1 ? "" : "s"} to ${schedClientIds.length} Client${schedClientIds.length === 1 ? "" : "s"}`}
                    </button>
                  </div>
                </div>
              )}
            </form>

            {schedule.length > 0 && (
              <div className="modal-list" style={{ marginTop: 18 }}>
                {schedule.map((s) => {
                  const isDone = Boolean(s.completed) || s.status === "PRESENT" || s.status === "COMPLETED";
                  return (
                    <div key={s.scheduleId} className="trainer-list-card">
                      <div className="modal-row-top">
                        <div>
                          <strong>{s.clientName}</strong>
                          <small>
                            {s.planTitle}{s.category ? ` (${s.category})` : ""} · {s.dateLabel} · {s.durationMin} min
                          </small>
                        </div>
                        <span className={`status-dot-pill ${isDone ? "is-done" : "is-pending"}`}>
                          <i className="status-dot" aria-hidden="true" />
                          {isDone ? "Completed" : "Pending"}
                        </span>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        )}

        {activeNav === "Videos" && (
          <section className="app-screen">
            <div className="screen-title">
              <span className="section-kicker">Coaching library</span>
              <div>
                <h1>Video Library</h1>
                <span>{videos.length} videos</span>
              </div>
              <p>Add YouTube form guides, delete mistakes &amp; share 24-hour restricted links</p>
            </div>

            <form className="modal-form" onSubmit={handleAddVideo}>
              <h4>Add YouTube Training Video</h4>
              <input
                type="text"
                required
                placeholder="Video title (e.g. Competition Prep Guide)"
                value={videoForm.title}
                onChange={(e) => setVideoForm({ ...videoForm, title: e.target.value })}
              />
              <div className="meas-grid">
                <input
                  type="text"
                  placeholder="Muscle group / tag"
                  value={videoForm.muscleGroup}
                  onChange={(e) => setVideoForm({ ...videoForm, muscleGroup: e.target.value })}
                />
                <input
                  type="url"
                  required
                  placeholder="https://youtube.com/watch?v=..."
                  value={videoForm.youtubeUrl}
                  onChange={(e) => setVideoForm({ ...videoForm, youtubeUrl: e.target.value })}
                />
              </div>
              <button className="modal-submit" type="submit" disabled={savingVideo}>
                {savingVideo ? "Adding..." : "Add Video to Library"}
              </button>
            </form>

            <div className="video-list-heading">
              <h2>Your Videos</h2>
              <span>24h client sharing</span>
            </div>

            {videos.length === 0 ? (
              <div className="empty-card">
                <Icon name="play" size={28} />
                <h3>No videos added yet</h3>
                <p>Add a YouTube coaching video above, then share it with any client.</p>
              </div>
            ) : (
              <div className="modal-list">
                {videos.map((v) => (
                  <div key={v.id} className="trainer-list-card">
                    <div className="modal-row-top">
                      <div className="trainer-video-head">
                        {v.youtubeVideoId && (
                          <img
                            className="trainer-video-thumb"
                            src={`https://img.youtube.com/vi/${v.youtubeVideoId}/mqdefault.jpg`}
                            alt={v.title}
                            loading="lazy"
                          />
                        )}
                        <div>
                          <strong>{v.title}</strong>
                          <small>{v.muscleGroup}</small>
                        </div>
                      </div>
                      <div className="modal-row-actions">
                        <button
                          className="pill-link"
                          onClick={() => {
                            setPlayingVideo({ title: v.title, youtubeId: v.youtubeVideoId });
                            setModal("videoPlayer");
                          }}
                        >
                          Preview
                        </button>
                        <button
                          className="icon-del"
                          onClick={() => handleDeleteVideo(v.id)}
                          aria-label={`Delete video ${v.title}`}
                          title="Delete video"
                        >
                          <Icon name="trash" size={14} />
                        </button>
                      </div>
                    </div>
                    {clients.length > 0 && (
                      <div className="trainer-share-row">
                        <select
                          value={shareTargetByVideo[v.id] || clients[0].id}
                          onChange={(e) =>
                            setShareTargetByVideo((prev) => ({ ...prev, [v.id]: e.target.value }))
                          }
                        >
                          {clients.map((c) => (
                            <option key={c.id} value={c.id}>
                              {c.fullName}
                            </option>
                          ))}
                        </select>
                        <button className="trainer-btn-primary" onClick={() => handleShareVideo(v.id)}>
                          <Icon name="share" size={14} /> Share 24h
                        </button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}
          </section>
        )}

        {activeNav === "Profile" && (
          <section className="app-screen profile-screen">
            <div className="screen-title">
              <span className="section-kicker">Staff account</span>
              <div>
                <h1>Profile</h1>
                <span>{user.staffCode}</span>
              </div>
            </div>
            <div className="profile-hero">
              <div className="profile-avatar-wrap">
                <div className="profile-large">
                  {user.avatarUrl ? <img src={user.avatarUrl} alt={user.fullName} /> : user.initials}
                </div>
                <input
                  ref={staffAvatarInputRef}
                  type="file"
                  accept="image/*"
                  className="sr-only-file"
                  aria-label="Upload profile photo"
                  onChange={(e) => handleStaffAvatarUpload(e.target.files?.[0] || null)}
                />
                <button
                  type="button"
                  className="avatar-edit-btn"
                  disabled={uploadingAvatar}
                  onClick={() => staffAvatarInputRef.current?.click()}
                  title="Upload profile photo"
                  aria-label="Upload profile photo"
                >
                  <Icon name="plus" size={14} />
                </button>
              </div>
              <div>
                <h2>{user.fullName}</h2>
                <p>{user.email}</p>
                <span>
                  {user.role} · {user.staffCode}
                </span>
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
                    <small>Add to your Home Screen for full-screen access</small>
                  </div>
                  <Icon name="arrow" size={17} />
                </button>
              )}
              <button className="setting-row" onClick={() => staffAvatarInputRef.current?.click()} disabled={uploadingAvatar}>
                <span className="feature-icon">
                  <Icon name="user" size={20} />
                </span>
                <div>
                  <strong>{uploadingAvatar ? "Uploading photo..." : "Upload Profile Photo"}</strong>
                  <small>Visible to you and your clients</small>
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
              <button className="setting-row logout-row" onClick={handleLogout}>
                <span className="feature-icon">
                  <Icon name="logout" size={20} />
                </span>
                <div>
                  <strong>Log out</strong>
                  <small>Securely end your trainer session</small>
                </div>
                <Icon name="arrow" size={17} />
              </button>
            </div>
            <p className="app-version">AniketFitness Trainer Console · Connected Live</p>
          </section>
        )}

        <nav className="bottom-nav bottom-nav--six" aria-label="Trainer navigation">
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
                  <Icon name={item.icon} size={19} />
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
                  {modal === "schedule" && "Schedule Client Workout"}
                  {modal === "plan" && "Build Workout Plan"}
                  {modal === "editPlan" && (editingPlan?.title || "Customize Workout")}
                  {modal === "exercise" && "Add Exercise"}
                  {modal === "delayPayment" && "Delay Payment Extension"}
                  {modal === "clientDetail" && (clientDetail?.profile.fullName || "Client Analytics & Info")}
                  {modal === "videoPlayer" && (playingVideo?.title || "Video Preview")}
                </h3>
                <button className="icon-button" onClick={closeModal} aria-label="Close">
                  <Icon name="close" size={18} />
                </button>
              </div>

              <div className="modal-body">
                {modal === "editPlan" && (
                  loadingEditPlan ? (
                    <p className="muted-note">Loading workout details...</p>
                  ) : editingPlan ? (
                    <form className="modal-form" onSubmit={handleSaveEditPlan}>
                      <label className="form-field-stack">
                        <span>Workout Summary / Note</span>
                        <input
                          type="text"
                          value={editingPlan.notes}
                          onChange={(e) => setEditingPlan({ ...editingPlan, notes: e.target.value })}
                          placeholder="e.g. 4x10-12 · Controlled press"
                        />
                      </label>
                      <div className="edit-plan-ex-list">
                        {editingPlan.exercises.map((ex, idx) => (
                          <div key={ex.id} className="edit-plan-ex-row">
                            <div className="trainer-video-head" style={{ marginBottom: 8 }}>
                              {ex.photoUrl && (
                                <img className="workout-card-thumb" src={ex.photoUrl} alt={ex.name} />
                              )}
                              <div>
                                <strong>{ex.name}</strong>
                              </div>
                            </div>
                            <div className="meas-grid" style={{ gridTemplateColumns: "1fr 1fr 1fr" }}>
                              <label>
                                <span>Sets</span>
                                <input
                                  type="number"
                                  min="1"
                                  max="30"
                                  value={ex.targetSets}
                                  onChange={(e) => {
                                    const next = [...editingPlan.exercises];
                                    next[idx] = { ...ex, targetSets: Number(e.target.value) || 1 };
                                    setEditingPlan({ ...editingPlan, exercises: next });
                                  }}
                                />
                              </label>
                              <label>
                                <span>Reps</span>
                                <input
                                  type="text"
                                  value={ex.targetReps}
                                  onChange={(e) => {
                                    const next = [...editingPlan.exercises];
                                    next[idx] = { ...ex, targetReps: e.target.value };
                                    setEditingPlan({ ...editingPlan, exercises: next });
                                  }}
                                />
                              </label>
                              <label>
                                <span>Rest (s)</span>
                                <input
                                  type="number"
                                  min="0"
                                  max="600"
                                  value={ex.restSeconds}
                                  onChange={(e) => {
                                    const next = [...editingPlan.exercises];
                                    next[idx] = { ...ex, restSeconds: Number(e.target.value) || 0 };
                                    setEditingPlan({ ...editingPlan, exercises: next });
                                  }}
                                />
                              </label>
                            </div>
                            <label className="form-field-stack" style={{ marginTop: 6 }}>
                              <span>Coach Cue</span>
                              <input
                                type="text"
                                value={ex.coachNotes}
                                placeholder="e.g. Controlled lower, 30° bench"
                                onChange={(e) => {
                                  const next = [...editingPlan.exercises];
                                  next[idx] = { ...ex, coachNotes: e.target.value };
                                  setEditingPlan({ ...editingPlan, exercises: next });
                                }}
                              />
                            </label>
                          </div>
                        ))}
                      </div>
                      <button className="modal-submit" type="submit" disabled={savingEditPlan}>
                        {savingEditPlan ? "Saving..." : "Save Sets & Reps"}
                      </button>
                    </form>
                  ) : null
                )}

                {modal === "schedule" && (
                  <form className="modal-form schedule-unified-form" onSubmit={handleScheduleSubmit}>
                    <div className="picker-section">
                      <span className="picker-label">Select Client</span>
                      {clients.length === 0 ? (
                        <p className="muted-note">No clients registered yet.</p>
                      ) : (
                        <div className="picker-list">
                          {clients.map((c) => {
                            const selected = schedForm.clientId === c.id;
                            return (
                              <button
                                key={c.id}
                                type="button"
                                className={`picker-card ${selected ? "is-selected" : ""}`}
                                onClick={() => setSchedForm({ ...schedForm, clientId: c.id })}
                              >
                                <span className="picker-avatar">{c.initials}</span>
                                <span className="picker-copy">
                                  <strong>{c.fullName}</strong>
                                  <small>{c.email}</small>
                                </span>
                                <span className="picker-check">
                                  <Icon name="check" size={14} />
                                </span>
                              </button>
                            );
                          })}
                        </div>
                      )}
                    </div>

                    <div className="picker-section">
                      <div className="modal-row-top">
                        <span className="picker-label">Select Workout Plan</span>
                        <button
                          type="button"
                          className="pill-link"
                          onClick={() => setModal("plan")}
                        >
                          + New Plan
                        </button>
                      </div>
                      {plans.length === 0 ? (
                        <div className="picker-empty">
                          <p className="muted-note">No workout plans yet. Add an exercise or create a plan first.</p>
                          <button
                            type="button"
                            className="trainer-btn-primary"
                            onClick={() => setModal("exercise")}
                          >
                            + Add Exercise
                          </button>
                        </div>
                      ) : (
                        <div className="picker-list">
                          {plans.map((p) => {
                            const selected = schedForm.planId === p.id;
                            return (
                              <button
                                key={p.id}
                                type="button"
                                className={`picker-card ${selected ? "is-selected" : ""}`}
                                onClick={() => setSchedForm({ ...schedForm, planId: p.id })}
                              >
                                <span className="picker-avatar">
                                  <Icon name="dumbbell" size={16} />
                                </span>
                                <span className="picker-copy">
                                  <strong>{p.title}</strong>
                                  <small>
                                    {p.exerciseCount} exercise{p.exerciseCount === 1 ? "" : "s"}
                                    {p.notes ? ` · ${p.notes}` : ""}
                                  </small>
                                </span>
                                <span className="picker-check">
                                  <Icon name="check" size={14} />
                                </span>
                              </button>
                            );
                          })}
                        </div>
                      )}
                    </div>

                    <label className="form-field-stack">
                      <span>Workout Date (tap to change — defaults to tomorrow)</span>
                      <input
                        type="date"
                        required
                        value={schedForm.date}
                        onChange={(e) => setSchedForm({ ...schedForm, date: e.target.value })}
                      />
                    </label>

                    <div className="meas-grid">
                      <label>
                        <span>Duration min (Optional)</span>
                        <input
                          type="number"
                          min="10"
                          max="240"
                          placeholder="45"
                          value={schedForm.durationMin}
                          onChange={(e) => setSchedForm({ ...schedForm, durationMin: e.target.value })}
                        />
                      </label>
                      <label>
                        <span>Coach Note (Optional)</span>
                        <input
                          type="text"
                          placeholder="Optional cue"
                          value={schedForm.trainerNote}
                          onChange={(e) => setSchedForm({ ...schedForm, trainerNote: e.target.value })}
                        />
                      </label>
                    </div>

                    <button
                      className="modal-submit"
                      type="submit"
                      disabled={savingSched || !schedForm.clientId || !schedForm.planId}
                    >
                      {savingSched ? "Scheduling..." : "Schedule Workout"}
                    </button>
                  </form>
                )}

                {modal === "exercise" && (
                  <form className="modal-form" onSubmit={handleCreateExercise}>
                    <label className="form-field-stack">
                      <span>Exercise Name</span>
                      <input
                        type="text"
                        required
                        placeholder="e.g. Incline Dumbbell Press"
                        value={exForm.name}
                        onChange={(e) => setExForm({ ...exForm, name: e.target.value })}
                      />
                    </label>
                    <div className="meas-grid">
                      <label>
                        <span>Muscle Group</span>
                        <select
                          value={exForm.muscleGroup}
                          onChange={(e) => setExForm({ ...exForm, muscleGroup: e.target.value })}
                        >
                          {MUSCLE_GROUPS.map((m) => (
                            <option key={m} value={m}>
                              {m}
                            </option>
                          ))}
                        </select>
                      </label>
                      <label>
                        <span>Equipment</span>
                        <select
                          value={exForm.equipment}
                          onChange={(e) => setExForm({ ...exForm, equipment: e.target.value })}
                        >
                          {EQUIPMENT_OPTIONS.map((eq) => (
                            <option key={eq} value={eq}>
                              {eq}
                            </option>
                          ))}
                        </select>
                      </label>
                    </div>
                    <div className="client-report-note">
                      <Icon name="dumbbell" size={14} />
                      <span>
                        Auto Category: <strong>{formatWorkoutCategory(exForm.equipment, exForm.muscleGroup)}</strong>
                      </span>
                    </div>
                    <label className="form-field-stack">
                      <span>Exercise Form Photo (optional — visible to client)</span>
                      <input
                        type="file"
                        accept="image/*"
                        onChange={(e) => setExPhotoFile(e.target.files?.[0] || null)}
                      />
                    </label>
                    <button className="modal-submit" type="submit" disabled={savingEx}>
                      {savingEx ? "Saving..." : "Add Exercise & Categorize"}
                    </button>
                  </form>
                )}

                {modal === "delayPayment" && delayTarget && (
                  <form className="modal-form" onSubmit={handleDelayPaymentSubmit}>
                    <div className="client-report-note client-delay-note">
                      <Icon name="calendar" size={15} />
                      <span>
                        Extend membership for <strong>{delayTarget.fullName}</strong> as <strong>Delay Payment</strong>.
                        The client will see the Delay Payment badge &amp; extended deadline (+2 overdue grace days after it).
                      </span>
                    </div>
                    <label className="form-field-stack">
                      <span>Extension Days (Admin choice)</span>
                      <input
                        type="number"
                        min="1"
                        max="365"
                        required
                        value={delayDays}
                        onChange={(e) => setDelayDays(e.target.value)}
                      />
                    </label>
                    <div className="preset-chips">
                      {["2", "3", "5", "7", "14"].map((d) => (
                        <button
                          key={d}
                          type="button"
                          className={`preset-chip ${delayDays === d ? "active" : ""}`}
                          onClick={() => setDelayDays(d)}
                        >
                          +{d} days
                        </button>
                      ))}
                    </div>
                    <label className="form-field-stack">
                      <span>Note for Client (optional)</span>
                      <input
                        type="text"
                        maxLength={255}
                        placeholder="e.g. Payment promised on Friday via UPI"
                        value={delayNote}
                        onChange={(e) => setDelayNote(e.target.value)}
                      />
                    </label>
                    <button className="modal-submit" type="submit" disabled={savingDelay}>
                      {savingDelay ? "Saving Extension..." : `Save Delay Payment (+${delayDays || 0} days)`}
                    </button>
                  </form>
                )}

                {modal === "plan" && (
                  <form className="modal-form" onSubmit={handleCreatePlan}>
                    <label className="form-field-stack">
                      <span>Plan Title</span>
                      <input
                        type="text"
                        required
                        placeholder="e.g. Dumbbell Chest Hypertrophy"
                        value={planForm.title}
                        onChange={(e) => setPlanForm({ ...planForm, title: e.target.value })}
                      />
                    </label>
                    <label className="form-field-stack">
                      <span>Workout Category (e.g. Dumbbell Chest, Barbell Back)</span>
                      <input
                        type="text"
                        placeholder="Auto-detected from exercises if left blank"
                        value={planForm.category}
                        onChange={(e) => setPlanForm({ ...planForm, category: e.target.value })}
                      />
                    </label>
                    <label className="form-field-stack">
                      <span>Assign to Client (optional)</span>
                      <select
                        value={planForm.clientId}
                        onChange={(e) => setPlanForm({ ...planForm, clientId: e.target.value })}
                      >
                        <option value="">Reusable Template (all clients)</option>
                        {clients.map((c) => (
                          <option key={c.id} value={c.id}>
                            {c.fullName}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label className="form-field-stack">
                      <span>Plan Notes (optional)</span>
                      <input
                        type="text"
                        placeholder="Warm up 10 mins before working sets"
                        value={planForm.notes}
                        onChange={(e) => setPlanForm({ ...planForm, notes: e.target.value })}
                      />
                    </label>

                    {allCategories.length > 1 && (
                      <div className="category-chip-bar">
                        {allCategories.map((cat) => (
                          <button
                            key={cat}
                            type="button"
                            className={`category-chip ${planExCategoryFilter === cat ? "is-active" : ""}`}
                            onClick={() => {
                              setPlanExCategoryFilter(cat);
                              const match = cat === "All"
                                ? exercises[0]
                                : exercises.find((ex) => (ex.category || formatWorkoutCategory(ex.equipment, ex.muscleGroup)) === cat);
                              if (match) setSelectedExId(match.id);
                            }}
                          >
                            {cat}
                          </button>
                        ))}
                      </div>
                    )}

                    <div className="trainer-plan-adder">
                      <select value={selectedExId} onChange={(e) => setSelectedExId(e.target.value)}>
                        {planPickerExercises.length === 0 ? (
                          <option value="">No exercises in this category</option>
                        ) : (
                          planPickerExercises.map((ex) => (
                            <option key={ex.id} value={ex.id}>
                              {ex.name} ({ex.category || formatWorkoutCategory(ex.equipment, ex.muscleGroup)})
                            </option>
                          ))
                        )}
                      </select>
                      <button type="button" className="trainer-btn-primary" onClick={handleAddExerciseToPlan}>
                        + Add
                      </button>
                    </div>

                    {planExercises.length > 0 && (
                      <div className="modal-list">
                        {planExercises.map((pe, idx) => (
                          <div key={idx} className="modal-item">
                            <div className="modal-row-top">
                              <strong>
                                {idx + 1}. {pe.name}
                              </strong>
                              <button
                                type="button"
                                className="icon-del"
                                onClick={() => setPlanExercises((prev) => prev.filter((_, i) => i !== idx))}
                                aria-label="Remove exercise"
                              >
                                <Icon name="trash" size={14} />
                              </button>
                            </div>
                            <div className="exercise-log-inputs">
                              <label>
                                <span>Sets</span>
                                <input
                                  type="number"
                                  min="1"
                                  value={pe.targetSets}
                                  onChange={(e) => {
                                    const next = [...planExercises];
                                    next[idx] = { ...pe, targetSets: e.target.value };
                                    setPlanExercises(next);
                                  }}
                                />
                              </label>
                              <label>
                                <span>Reps</span>
                                <input
                                  type="text"
                                  value={pe.targetReps}
                                  onChange={(e) => {
                                    const next = [...planExercises];
                                    next[idx] = { ...pe, targetReps: e.target.value };
                                    setPlanExercises(next);
                                  }}
                                />
                              </label>
                              <label>
                                <span>Rest (s)</span>
                                <input
                                  type="number"
                                  min="0"
                                  value={pe.restSeconds}
                                  onChange={(e) => {
                                    const next = [...planExercises];
                                    next[idx] = { ...pe, restSeconds: e.target.value };
                                    setPlanExercises(next);
                                  }}
                                />
                              </label>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}

                    <button className="modal-submit" type="submit" disabled={savingPlan || planExercises.length === 0}>
                      {savingPlan ? "Saving..." : "Save Workout Plan"}
                    </button>
                  </form>
                )}

                {modal === "clientDetail" &&
                  (loadingDetail || !clientDetail ? (
                    <p className="muted-note">Loading client analytics &amp; records...</p>
                  ) : (
                    <div className="modal-stack">
                      <div className="modal-item">
                        <div className="modal-row-top">
                          <strong>{clientDetail.profile.memberCode}</strong>
                          <span
                            className={`pill ${
                              clientDetail.membership.inGracePeriod
                                ? "pill-overdue"
                                : clientDetail.membership.delayedPayment
                                ? "pill-delay"
                                : clientDetail.membership.active
                                ? "pill-active"
                                : ""
                            }`}
                          >
                            {clientDetail.membership.badge || (clientDetail.membership.active ? clientDetail.membership.planName : "Inactive")}
                          </span>
                        </div>
                        <p>{clientDetail.profile.email}</p>
                        {clientDetail.membership.validUntil && clientDetail.membership.validUntil !== "—" && (
                          <small>
                            Valid until: {clientDetail.membership.validUntil}
                            {clientDetail.membership.graceEndDate && clientDetail.membership.graceEndDate !== "—"
                              ? ` (+2d overdue grace until ${clientDetail.membership.graceEndDate})`
                              : ""}
                          </small>
                        )}
                        {clientDetail.membership.delayedPayment && (
                          <div className="client-report-note client-delay-note" style={{ marginTop: 6 }}>
                            <Icon name="calendar" size={14} />
                            <span>
                              <strong>Delay Payment (+{clientDetail.membership.delayDays ?? 0}d)</strong>
                              {clientDetail.membership.delayNote ? `: ${clientDetail.membership.delayNote}` : " active"}
                            </span>
                          </div>
                        )}
                        {clientDetail.profile.phone && <small>Contact: {clientDetail.profile.phone}</small>}
                        {clientDetail.profile.whatsappNumber && (
                          <small>WhatsApp: {clientDetail.profile.whatsappNumber}</small>
                        )}
                        <small>
                          {[
                            clientDetail.profile.dob ? `DOB ${clientDetail.profile.dob}` : null,
                            clientDetail.profile.age ? `Age ${clientDetail.profile.age}` : null,
                            clientDetail.profile.heightCm ? `${clientDetail.profile.heightCm} cm` : null,
                            clientDetail.profile.sex || null,
                          ]
                            .filter(Boolean)
                            .join(" · ") || "Profile details pending"}
                        </small>
                        {(() => {
                          const addressParts = [
                            clientDetail.profile.houseNo,
                            clientDetail.profile.buildingName,
                            clientDetail.profile.street,
                            clientDetail.profile.area,
                            clientDetail.profile.city,
                          ]
                            .map((part) => (part || "").trim())
                            .filter(Boolean);
                          return addressParts.length > 0 ? (
                            <small>Address: {addressParts.join(", ")}</small>
                          ) : null;
                        })()}
                        {clientDetail.profile.goals && <small>Goals: {clientDetail.profile.goals}</small>}
                        <div className="client-report-note" style={{ marginTop: 8 }}>
                          <Icon name="clipboard" size={14} />
                          <span>
                            <strong>Medical Conditions:</strong>{" "}
                            {clientDetail.profile.medicalNotes && clientDetail.profile.medicalNotes.trim()
                              ? clientDetail.profile.medicalNotes
                              : "None reported"}
                          </span>
                        </div>
                        <div className="modal-actions">
                          <button
                            onClick={() =>
                              handleToggleMembership(clientDetail.profile.id, !clientDetail.membership.active)
                            }
                          >
                            {clientDetail.membership.active ? "Deactivate Plan" : "Activate 30d Plan"}
                          </button>
                          <button
                            onClick={() =>
                              openDelayPaymentModal(clientDetail.profile.id, clientDetail.profile.fullName)
                            }
                          >
                            Delay Payment
                          </button>
                          <button onClick={() => openScheduleModal(clientDetail.profile.id)}>
                            Send Workout
                          </button>
                        </div>
                      </div>

                      <div className="client-analytics-grid">
                        <div className="analytics-kpi">
                          <small>Workouts</small>
                          <strong>{clientDetail.analytics.totalSessions}</strong>
                        </div>
                        <div className="analytics-kpi">
                          <small>Total Volume</small>
                          <strong>{Number(clientDetail.analytics.totalVolumeKg).toLocaleString()} kg</strong>
                        </div>
                        <div className="analytics-kpi">
                          <small>Attendance</small>
                          <strong>
                            {clientDetail.analytics.monthAttendanceDays}/{clientDetail.analytics.daysElapsedInMonth}d (
                            {clientDetail.analytics.attendancePct}%)
                          </strong>
                        </div>
                        <div className="analytics-kpi">
                          <small>Current Weight</small>
                          <strong>
                            {clientDetail.analytics.currentWeightKg != null
                              ? `${clientDetail.analytics.currentWeightKg} kg`
                              : "—"}
                            {clientDetail.analytics.weightDeltaKg != null && (
                              <em>
                                {" "}
                                ({clientDetail.analytics.weightDeltaKg > 0 ? "+" : ""}
                                {clientDetail.analytics.weightDeltaKg})
                              </em>
                            )}
                          </strong>
                        </div>
                      </div>

                      {clientDetail.analytics.weightHistory.length > 0 && (() => {
                        const wh = clientDetail.analytics.weightHistory;
                        const minW = Math.min(...wh.map((w) => Number(w.weightKg)));
                        const maxW = Math.max(...wh.map((w) => Number(w.weightKg)));
                        const range = Math.max(1, maxW - minW);
                        return (
                          <div className="modal-item">
                            <strong>Weight Trend</strong>
                            <div className="weight-chart">
                              {wh.map((entry) => {
                                const pct = Math.round(((Number(entry.weightKg) - minW) / range) * 60 + 28);
                                return (
                                  <div key={entry.id} className="weight-bar-col">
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
                        );
                      })()}

                      <div className="modal-list">
                        <h4>Body Measurements ({clientDetail.measurements.length})</h4>
                        {clientDetail.measurements.length === 0 ? (
                          <p className="muted-note">No measurements logged by client yet.</p>
                        ) : (
                          clientDetail.measurements.map((m) => (
                            <div key={m.id} className="modal-item">
                              <div className="modal-row-top">
                                <strong>{m.dateLabel}</strong>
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
                              {m.notes && <small>Note: {m.notes}</small>}
                            </div>
                          ))
                        )}
                      </div>

                      <div className="modal-list">
                        <h4>Progress Photos ({clientDetail.photos.length})</h4>
                        {clientDetail.photos.length === 0 ? (
                          <p className="muted-note">No progress photos sent yet.</p>
                        ) : (
                          <div className="photo-grid">
                            {clientDetail.photos.map((p) => (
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
                                </div>
                              </div>
                            ))}
                          </div>
                        )}
                      </div>

                      <div className="modal-list">
                        <h4>Health Reports ({clientDetail.reports.length})</h4>
                        {clientDetail.reports.length === 0 ? (
                          <p className="muted-note">No health reports uploaded yet.</p>
                        ) : (
                          clientDetail.reports.map((r) => (
                            <div key={r.id} className="modal-item modal-row-top">
                              <div>
                                <strong>{r.label}</strong>
                                <small>
                                  {r.fileName} · {r.dateLabel}
                                </small>
                              </div>
                              <a className="pill-link" href={r.downloadUrl} target="_blank" rel="noreferrer">
                                View
                              </a>
                            </div>
                          ))
                        )}
                      </div>

                      {clientDetail.sessions.length > 0 && (
                        <div className="modal-list">
                          <h4>Workout History ({clientDetail.sessions.length})</h4>
                          {clientDetail.sessions.map((s) => (
                            <div key={s.sessionId} className="modal-item modal-row-top">
                              <div>
                                <strong>{s.title}</strong>
                                <small>
                                  {s.dateLabel} · {s.exerciseCount} exercises · {s.totalSets} sets
                                </small>
                              </div>
                              <span className="pill">{Number(s.totalVolumeKg).toLocaleString()} kg</span>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  ))}

                {modal === "videoPlayer" && playingVideo && (
                  <div className="video-embed-wrap">
                    <iframe
                      src={`https://www.youtube-nocookie.com/embed/${playingVideo.youtubeId}?autoplay=1&rel=0&modestbranding=1`}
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
