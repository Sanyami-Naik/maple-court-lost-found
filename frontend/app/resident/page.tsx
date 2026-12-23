"use client";

import ItemFields from "../ItemFields";

import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import {
  createLostReport,
  getSession,
  listLostReports,
  logout,
  type LostReportResponse,
} from "../../lib/api";

const statusLabels = {
  SUBMITTED: "Submitted",
  READY_FOR_PICKUP: "Ready for pickup",
  COLLECTED: "Collected",
};

function errorMessage(error: unknown) {
  if (error instanceof Error && !(error instanceof TypeError || error instanceof SyntaxError)) {
    return error.message;
  }
  return "Could not reach the server. Please try again.";
}

export default function ResidentPage() {
  const router = useRouter();
  const [resident, setResident] = useState(false);
  const [name, setName] = useState<string | null>(null);
  const [reports, setReports] = useState<LostReportResponse[] | null>(null);
  const [listError, setListError] = useState("");
  const [error, setError] = useState("");
  const [submitted, setSubmitted] = useState(false);
  const [saving, setSaving] = useState(false);
  const [signingOut, setSigningOut] = useState(false);

  async function loadReports() {
    setListError("");
    setReports(null);
    try {
      setReports(await listLostReports());
    } catch (error) {
      setListError(errorMessage(error));
    }
  }

  useEffect(() => {
    let active = true;

    async function checkSession() {
      try {
        const session = await getSession();
        if (!active) return;
        if (!session.authenticated || session.role !== "RESIDENT") {
          router.replace(session.authenticated && session.role === "FRONT_DESK" ? "/front-desk" : "/");
          return;
        }
        setName(session.name);
        setResident(true);
        await loadReports();
      } catch (error) {
        if (active) setError(errorMessage(error));
      }
    }

    checkSession();
    return () => {
      active = false;
    };
  }, [router]);

  async function submitReport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const fields = new FormData(form);
    setSaving(true);
    setSubmitted(false);
    setError("");
    try {
      await createLostReport({
        category: String(fields.get("category")).trim(),
        location: String(fields.get("location")).trim(),
        lostDate: String(fields.get("lostDate")),
        privateDetail: String(fields.get("privateDetail")).trim(),
      });
      form.reset();
      setSubmitted(true);
      await loadReports();
    } catch (error) {
      setError(errorMessage(error));
    } finally {
      setSaving(false);
    }
  }

  async function signOut() {
    setSigningOut(true);
    setError("");
    setSubmitted(false);
    try {
      const session = await logout();
      if (session.authenticated) throw new Error("Sign-out failed. Please try again.");
      setResident(false);
      router.replace("/");
    } catch (error) {
      setError(errorMessage(error));
      setSigningOut(false);
    }
  }

  if (!resident) {
    return (
      <main>
        <section className="card">
          <h1>Maple Court</h1>
          {error ? (
            <p role="alert">{error} Please refresh the page.</p>
          ) : (
            <p role="status">{signingOut ? "Signing out..." : "Checking your session..."}</p>
          )}
        </section>
      </main>
    );
  }

  const loading = reports === null && !listError;

  return (
    <main className="resident">
      <div className="resident-content">
        <header>
          <span className="leaf" aria-hidden="true" />
          <div>
            <h1>Maple Court</h1>
            <p>Lost &amp; Found &middot; Resident</p>
            {name && <p>Welcome, {name}!</p>}
          </div>
          <button onClick={signOut} disabled={saving || signingOut}>
            {signingOut ? "Signing out..." : "Sign out"}
          </button>
        </header>

        <div className="resident-panels">
          <section>
            <h2>Report a lost item</h2>
            <form onSubmit={submitReport}>
              <fieldset disabled={saving || signingOut}>
                <ItemFields />
                <label>
                  Date lost
                  <input name="lostDate" type="date" required />
                </label>
                <label>
                  Private identifying detail
                  <textarea name="privateDetail" rows={3} maxLength={500}
                    placeholder="e.g. An engraving or a distinctive mark"
                    aria-describedby="detail-help" required />
                </label>
                <p id="detail-help">Front-desk staff use this detail to verify a match.</p>
                <button className="submit" disabled={loading}>
                  {saving ? "Submitting..." : "Submit report"}
                </button>
              </fieldset>
            </form>
            {submitted && <p role="status">Your lost item report was submitted.</p>}
            {error && <p role="alert">{error}</p>}
          </section>

          <section>
            <h2>My reports</h2>
            {loading && <p role="status">Loading your reports...</p>}
            {listError && <p role="alert">Could not load your reports. {listError}</p>}
            {reports?.length === 0 && <p>You haven&apos;t reported any lost items yet.</p>}
            {reports?.map(report => (
              <article key={report.id}>
                <h3>{report.category}</h3>
                <p>{report.location} &middot; Lost {report.lostDate}</p>
                <span className="report-status">{statusLabels[report.status]}</span>
              </article>
            ))}
          </section>
        </div>
      </div>
    </main>
  );
}
