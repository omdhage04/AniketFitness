export type ExtendedProfileFields = {
  dob: string;
  gender: string;
  contactNumber: string;
  whatsappNumber: string;
  houseNo: string;
  buildingName: string;
  street: string;
  area: string;
  city: string;
};

const STORAGE_PREFIX = "af_client_profile_";

function storageKey(email: string): string {
  return `${STORAGE_PREFIX}${email.trim().toLowerCase()}`;
}

export function calculateAgeFromDob(dob: string): string {
  if (!dob) return "";
  const birth = new Date(`${dob}T00:00:00`);
  if (Number.isNaN(birth.getTime())) return "";
  const today = new Date();
  let age = today.getFullYear() - birth.getFullYear();
  const monthDiff = today.getMonth() - birth.getMonth();
  if (monthDiff < 0 || (monthDiff === 0 && today.getDate() < birth.getDate())) {
    age -= 1;
  }
  if (age < 0 || age > 120) return "";
  return String(age);
}

export function saveExtendedProfile(email: string, data: Partial<ExtendedProfileFields>): void {
  if (!email || typeof window === "undefined") return;
  try {
    const existing = loadExtendedProfile(email);
    const merged: ExtendedProfileFields = {
      dob: data.dob ?? existing.dob,
      gender: data.gender ?? existing.gender,
      contactNumber: data.contactNumber ?? existing.contactNumber,
      whatsappNumber: data.whatsappNumber ?? existing.whatsappNumber,
      houseNo: data.houseNo ?? existing.houseNo,
      buildingName: data.buildingName ?? existing.buildingName,
      street: data.street ?? existing.street,
      area: data.area ?? existing.area,
      city: data.city ?? existing.city,
    };
    window.localStorage.setItem(storageKey(email), JSON.stringify(merged));
  } catch {
    // Ignore storage quota or privacy mode errors.
  }
}

export function loadExtendedProfile(email: string): ExtendedProfileFields {
  const empty: ExtendedProfileFields = {
    dob: "",
    gender: "",
    contactNumber: "",
    whatsappNumber: "",
    houseNo: "",
    buildingName: "",
    street: "",
    area: "",
    city: "",
  };
  if (!email || typeof window === "undefined") return empty;
  try {
    const raw = window.localStorage.getItem(storageKey(email));
    if (!raw) return empty;
    const parsed = JSON.parse(raw) as Partial<ExtendedProfileFields>;
    return {
      dob: typeof parsed.dob === "string" ? parsed.dob : "",
      gender: typeof parsed.gender === "string" ? parsed.gender : "",
      contactNumber: typeof parsed.contactNumber === "string" ? parsed.contactNumber : "",
      whatsappNumber: typeof parsed.whatsappNumber === "string" ? parsed.whatsappNumber : "",
      houseNo: typeof parsed.houseNo === "string" ? parsed.houseNo : "",
      buildingName: typeof parsed.buildingName === "string" ? parsed.buildingName : "",
      street: typeof parsed.street === "string" ? parsed.street : "",
      area: typeof parsed.area === "string" ? parsed.area : "",
      city: typeof parsed.city === "string" ? parsed.city : "",
    };
  } catch {
    return empty;
  }
}
