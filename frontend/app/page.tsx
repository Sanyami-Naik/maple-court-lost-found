"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { getSession, login, signup, type Session } from "../lib/api";

function errorMessage(error: unknown) {
  if (error instanceof TypeError || error instanceof SyntaxError) {
    return "Could not reach the account service. Please try again.";
  }
  return error instanceof Error ? error.message : "Please try again.";
}

function destination(role: Session["role"]) {
  if (role === "RESIDENT") return "/resident";
  if (role === "FRONT_DESK") return "/front-desk";
  throw new Error("Your account role could not be confirmed. Please try again.");
}

export default function Home() {
  const router = useRouter();
  const [checking, setChecking] = useState(true);
  const [registering, setRegistering] = useState(false);
  const [passwordVisible, setPasswordVisible] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;

    async function checkSession() {
      try {
        const current = await getSession();
        if (!active) return;
        if (current.authenticated) {
          router.replace(destination(current.role));
          return;
        }
        setChecking(false);
      } catch (error) {
        if (!active) return;
        setError(errorMessage(error));
        setChecking(false);
      }
    }

    checkSession();
    return () => {
      active = false;
    };
  }, [router]);

  function switchForm() {
    setRegistering(!registering);
    setPasswordVisible(false);
    setError("");
    setMessage("");
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    const email = String(fields.get("email")).trim();
    const password = String(fields.get("password"));

    setBusy(true);
    setMessage("");
    setError("");
    try {
      if (registering) {
        const name = String(fields.get("name")).trim();
        if (!name) throw new Error("Please enter your name.");
        if (new TextEncoder().encode(password).length > 72) {
          throw new Error("Please shorten your password to 72 bytes or fewer.");
        }
        await signup(name, email, password);
        switchForm();
        setMessage("Account created. Sign in with your new password.");
      } else {
        const current = await login(email, password);
        if (!current.authenticated) {
          throw new Error("Sign-in could not be confirmed. Please try again.");
        }
        router.replace(destination(current.role));
        setChecking(true);
      }
    } catch (error) {
      setError(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main>
      <section className="card" aria-labelledby="brand">
        <header>
          <span className="leaf" aria-hidden="true" />
          <h1 id="brand">Maple Court</h1>
          <p className="subtitle">Lost &amp; Found</p>
        </header>

        {checking ? (
          <p role="status">Checking your session...</p>
        ) : (
          <form key={registering ? "signup" : "login"} method="post" onSubmit={handleSubmit}>
            {registering && (
              <>
                <label htmlFor="name">Name</label>
                <div className="field">
                  <input
                    id="name"
                    name="name"
                    autoComplete="name"
                    placeholder="Your full name"
                    maxLength={255}
                    required
                  />
                </div>
              </>
            )}

            <label htmlFor="email">Email address</label>
            <div className="field">
              <span className="icon email" aria-hidden="true" />
              <input
                id="email"
                name="email"
                type="email"
                autoComplete="username"
                placeholder="you@example.com"
                maxLength={255}
                required
              />
            </div>

            <label htmlFor="password">Password</label>
            <div className="field">
              <span className="icon lock" aria-hidden="true" />
              <input
                id="password"
                name="password"
                type={passwordVisible ? "text" : "password"}
                autoComplete={registering ? "new-password" : "current-password"}
                placeholder={registering ? "At least 8 characters" : "Enter your password"}
                minLength={registering ? 8 : undefined}
                required
              />
              <button
                className="toggle"
                type="button"
                aria-label={passwordVisible ? "Hide password" : "Show password"}
                onClick={() => setPasswordVisible(!passwordVisible)}
              >
                <span
                  className={passwordVisible ? "icon eye-off" : "icon eye"}
                  aria-hidden="true"
                />
              </button>
            </div>

            <button className="submit" type="submit" disabled={busy}>
              {registering
                ? busy ? "Creating account..." : "Sign up"
                : busy ? "Signing in..." : "Sign in"}
            </button>
            <p className="switch-form">
              {registering ? "Already have an account?" : "New to Maple Court?"}{" "}
              <button type="button" onClick={switchForm} disabled={busy}>
                {registering ? "Sign in" : "Sign up"}
              </button>
            </p>
          </form>
        )}

        {message && <p role="status">{message}</p>}
        {error && <p role="alert">{error}</p>}
      </section>
    </main>
  );
}
