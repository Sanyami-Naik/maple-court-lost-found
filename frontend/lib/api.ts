type Role = "RESIDENT" | "FRONT_DESK";

export type Session = {
  authenticated: boolean;
  name: string | null;
  email: string | null;
  role: Role | null;
  csrfToken: string;
  csrfHeaderName: string;
};

export type UserResponse = {
  id: number;
  name: string;
  email: string;
  role: Role;
};

export class ConflictError extends Error {}

function checkResponse(response: Response, action: string): void {
  if (response.ok) return;

  switch (response.status) {
    case 400:
      throw new Error("Check the submitted information and try again.");
    case 401:
      throw new Error(action === "Sign-in"
        ? "Incorrect email or password."
        : "Please sign in again to continue.");
    case 403:
      throw new Error("Access denied. Check your permissions or refresh the page.");
    case 404:
      throw new Error("The requested report or item was not found.");
    case 409:
      throw new ConflictError(action === "Sign-up"
        ? "This email address is already registered."
        : action + " failed. Check the current report and item status.");
    default:
      throw new Error(`${action} failed (HTTP ${response.status}).`);
  }
}

export async function getSession(): Promise<Session> {
  const response = await fetch("/api/auth/session", {
    method: "GET",
    credentials: "same-origin",
    cache: "no-store",
  });

  checkResponse(response, "Session request");
  if (response.status === 204) {
    throw new Error("The server returned no session information.");
  }

  const session: Session = await response.json();
  if (!session.csrfHeaderName || !session.csrfToken) {
    throw new Error("The session is missing CSRF information.");
  }
  return session;
}

export async function signup(
  name: string,
  email: string,
  password: string,
): Promise<UserResponse | null> {
  const { csrfHeaderName, csrfToken } = await getSession();
  const response = await fetch("/api/auth/signup", {
    method: "POST",
    credentials: "same-origin",
    headers: {
      "Content-Type": "application/json",
      [csrfHeaderName]: csrfToken,
    },
    body: JSON.stringify({ name, email, password }),
  });

  checkResponse(response, "Sign-up");
  return response.status === 204 ? null : response.json();
}

export async function login(email: string, password: string): Promise<Session> {
  const { csrfHeaderName, csrfToken } = await getSession();
  const response = await fetch("/api/auth/login", {
    method: "POST",
    credentials: "same-origin",
    headers: {
      "Content-Type": "application/x-www-form-urlencoded",
      [csrfHeaderName]: csrfToken,
    },
    body: new URLSearchParams({ email, password }),
  });

  checkResponse(response, "Sign-in");
  return getSession();
}

export async function logout(): Promise<Session> {
  const { csrfHeaderName, csrfToken } = await getSession();
  const response = await fetch("/api/auth/logout", {
    method: "POST",
    credentials: "same-origin",
    headers: { [csrfHeaderName]: csrfToken },
  });

  checkResponse(response, "Sign-out");
  return getSession();
}

export type CreateLostReportRequest = {
  category: string;
  location: string;
  lostDate: string;
  privateDetail: string;
};

export type LostReportResponse = {
  id: number;
  category: string;
  location: string;
  lostDate: string;
  status: "SUBMITTED" | "READY_FOR_PICKUP" | "COLLECTED";
};

export type CreateFoundItemRequest = {
  category: string;
  location: string;
  foundDate: string;
  description: string;
};

export type FoundItemResponse = CreateFoundItemRequest & {
  id: number;
  status: "AVAILABLE" | "RESERVED" | "COLLECTED";
};

export type MatchSuggestionsResponse = {
  lostReportId: number;
  privateDetail: string;
  matches: (FoundItemResponse & { reasons: string[] })[];
};

export type ApproveMatchRequest = {
  foundItemId: number;
  privateDetailVerified: boolean;
};

type MatchResult = {
  matchId: number;
  lostReportId: number;
  foundItemId: number;
  lostReportStatus: LostReportResponse["status"];
  foundItemStatus: FoundItemResponse["status"];
};

export type ApprovedMatchResponse = MatchResult & { approvedAt: string };
export type PickupResponse = MatchResult & { collectedAt: string };

async function getJson<T>(url: string, action: string): Promise<T> {
  const response = await fetch(url, {
    credentials: "same-origin",
    cache: "no-store",
  });
  checkResponse(response, action);
  return response.json();
}

async function postJson<T>(url: string, action: string, data?: object): Promise<T> {
  const { csrfHeaderName, csrfToken } = await getSession();
  const headers = new Headers();
  headers.set(csrfHeaderName, csrfToken);
  if (data) headers.set("Content-Type", "application/json");

  const response = await fetch(url, {
    method: "POST",
    credentials: "same-origin",
    headers,
    body: JSON.stringify(data),
  });
  checkResponse(response, action);
  return response.json();
}

export async function listLostReports(): Promise<LostReportResponse[]> {
  return getJson("/api/lost-reports", "Loading lost reports");
}

export async function createLostReport(
  report: CreateLostReportRequest,
): Promise<LostReportResponse> {
  return postJson("/api/lost-reports", "Creating lost report", report);
}

export async function listFoundItems(): Promise<FoundItemResponse[]> {
  return getJson("/api/found-items", "Loading found items");
}

export async function createFoundItem(
  item: CreateFoundItemRequest,
): Promise<FoundItemResponse> {
  return postJson("/api/found-items", "Creating found item", item);
}

export async function getMatchSuggestions(
  reportId: number,
): Promise<MatchSuggestionsResponse> {
  return getJson(`/api/lost-reports/${reportId}/matches`, "Loading match suggestions");
}

export async function approveMatch(
  reportId: number,
  request: ApproveMatchRequest,
): Promise<ApprovedMatchResponse> {
  return postJson(`/api/lost-reports/${reportId}/matches/approve`, "Match approval", request);
}

export async function pickup(reportId: number): Promise<PickupResponse> {
  return postJson(`/api/lost-reports/${reportId}/pickup`, "Pickup");
}

