"use client";

import ItemFields from "../ItemFields";

import Link from "next/link";
import { useEffect, useState, type FormEvent } from "react";
import {
  approveMatch, ConflictError, createFoundItem, getMatchSuggestions,
  getSession, listFoundItems, listLostReports, logout, pickup,
  type FoundItemResponse, type LostReportResponse, type MatchSuggestionsResponse,
} from "../../lib/api";
import "./desk.css";

function errorMessage(error: unknown) {
  return error instanceof Error && !(error instanceof TypeError)
    ? error.message
    : "Could not reach the server. Please try again.";
}

function ItemDetails({ item }: { item: FoundItemResponse }) {
  return (
    <>
      <h3>{item.category} <small>#{item.id}</small></h3>
      <p>{item.location} &middot; Found {item.foundDate}</p>
      <p>{item.description}</p>
    </>
  );
}

export default function FrontDesk() {
  const [staff, setStaff] = useState(false);
  const [items, setItems] = useState<FoundItemResponse[] | null>(null);
  const [name, setName] = useState<string | null>(null);
  const [reports, setReports] = useState<LostReportResponse[] | null>(null);
  const [suggestions, setSuggestions] = useState<MatchSuggestionsResponse | null>(null);
  const [verifiedId, setVerifiedId] = useState<number | null>(null);
  const [busy, setBusy] = useState(true);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  async function refreshLists() {
    setSuggestions(null);
    setVerifiedId(null);
    try {
      const [found, lost] = await Promise.all([listFoundItems(), listLostReports()]);
      setItems(found);
      setReports(lost);
    } catch (error) {
      setItems(null);
      setReports(null);
      setError("Could not load the lists. " + errorMessage(error));
    }
  }

  useEffect(() => {
    let active = true;
    async function openDesk() {
      try {
        const session = await getSession();
        if (!active) return;
        if (!session.authenticated || session.role !== "FRONT_DESK") {
          setError("Please sign in with a front-desk account.");
          return;
        }
        setName(session.name);
        setStaff(true);
        await refreshLists();
      } catch (error) {
        setError(errorMessage(error));
      } finally {
        if (active) setBusy(false);
      }
    }
    openDesk();
    return () => { active = false; };
  }, []);

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setMessage("");
    setError("");
    try {
      await action();
    } catch (error) {
      setError(errorMessage(error));
      if (error instanceof ConflictError) await refreshLists();
    } finally {
      setBusy(false);
    }
  }

  function logItem(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const fields = new FormData(form);
    run(async () => {
      await createFoundItem({
        category: String(fields.get("category")).trim(),
        location: String(fields.get("location")).trim(),
        foundDate: String(fields.get("foundDate")),
        description: String(fields.get("description")).trim(),
      });
      form.reset();
      setMessage("Found item logged.");
      await refreshLists();
    });
  }

  function findMatches(reportId: number) {
    setVerifiedId(null);
    setSuggestions(null);
    run(async () => {
      setSuggestions(await getMatchSuggestions(reportId));
    });
  }

  function approve(reportId: number, itemId: number) {
    if (verifiedId !== itemId || suggestions?.lostReportId !== reportId) return;
    run(async () => {
      await approveMatch(reportId, {
        foundItemId: itemId,
        privateDetailVerified: true,
      });
      setMessage("Match approved. The item is ready for pickup.");
      await refreshLists();
    });
  }

  function matchCard(reportId: number, item: FoundItemResponse, reasons: string[]) {
    return (
      <div className="candidate" key={item.id}>
        <ItemDetails item={item} />
        <ul className="match-reasons" aria-label="Why this item matches">
          {reasons.map(reason => <li key={reason}>{reason}</li>)}
        </ul>
        <label>
          <input
            type="checkbox"
            checked={verifiedId === item.id}
            disabled={busy}
            onChange={event => setVerifiedId(event.target.checked ? item.id : null)}
          />
          I verified the private detail against this item.
        </label>
        <button disabled={busy || verifiedId !== item.id}
          onClick={() => approve(reportId, item.id)}>
          Approve match
        </button>
      </div>
    );
  }

  function collect(reportId: number) {
    run(async () => {
      await pickup(reportId);
      setMessage("Collection recorded.");
      await refreshLists();
    });
  }

  function signOut() {
    run(async () => {
      const session = await logout();
      if (session.authenticated) throw new Error("Sign-out failed. Please try again.");
      window.location.replace("/");
    });
  }

  if (!staff) {
    return (
      <main>
        <section className="card account">
          <h1>Maple Court</h1>
          {error ? <p role="alert">{error} <Link href="/">Sign in</Link></p>
            : <p role="status">Checking front-desk access...</p>}
        </section>
      </main>
    );
  }

  return (
    <main className="desk">
      <div className="desk-content">
        <header>
          <span className="leaf" aria-hidden="true" />
          <div>
            <h1>Maple Court</h1>
            <p>Lost &amp; Found &middot; Front desk</p>
            {name && <p>Welcome, {name}!</p>}
          </div>
          <button onClick={signOut} disabled={busy}>Sign out</button>
        </header>

        <div className="desk-feedback">
          {error && <p role="alert">{error}</p>}
          <p role="status">{busy ? "Working..." : message}</p>
        </div>

        <section>
          <h2>Log a found item</h2>
          <form onSubmit={logItem}>
            <ItemFields />
            <label>Date found
              <input name="foundDate" type="date" required />
            </label>
            <label className="description">Description
              <textarea name="description" required maxLength={500} rows={2} />
            </label>
            <button disabled={busy}>Log item</button>
          </form>
        </section>

        <div className="desk-lists">
          <section>
            <h2>Lost reports</h2>
            {reports?.length === 0 && <p>No lost reports yet.</p>}
            {reports?.map(report => (
              <article key={report.id}>
                <span className="desk-status">{report.status.replaceAll("_", " ")}</span>
                <h3>{report.category} <small>#{report.id}</small></h3>
                <p>{report.location} &middot; Lost {report.lostDate}</p>
                {report.status === "READY_FOR_PICKUP" && (
                  <button disabled={busy} onClick={() => collect(report.id)}>Record collection</button>
                )}
                {report.status === "SUBMITTED" && (
                  <button disabled={busy} onClick={() => findMatches(report.id)}>Find matches</button>
                )}
                {suggestions?.lostReportId === report.id && (
                  <div className="candidates">
                    <strong>Private identifying detail</strong>
                    <p>{suggestions.privateDetail}</p>
                    {suggestions.matches.length === 0 && <p>No matching items found.</p>}
                    {suggestions.matches.map(item => matchCard(report.id, item, item.reasons))}
                  </div>
                )}
              </article>
            ))}
          </section>
          <section>
            <h2>Found items</h2>
            {items?.length === 0 && <p>No found items yet.</p>}
            {items?.map(item => (
              <article key={item.id}>
                <span className="desk-status">{item.status}</span>
                <ItemDetails item={item} />
              </article>
            ))}
          </section>
        </div>
      </div>
    </main>
  );
}

