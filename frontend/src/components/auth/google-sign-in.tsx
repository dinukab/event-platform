"use client";

import { useEffect, useEffectEvent, useRef, useState } from "react";
import Script from "next/script";
import { useAuth } from "@/components/auth/use-auth";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api";
import type { Role } from "@/types/auth";

const CLIENT_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID;

const ROLES: [Role, string][] = [
  ["CUSTOMER", "Customer"],
  ["PLANNER", "Event planner"],
  ["VENDOR", "Vendor"],
];

/**
 * "Continue with Google". A new account needs a role: pass `role` if the page already
 * asks for it, otherwise the user is asked after signing in with Google.
 */
export function GoogleSignIn({ role }: { role?: Role }) {
  const { loginWithGoogle } = useAuth();
  const button = useRef<HTMLDivElement>(null);
  const [ready, setReady] = useState(false);
  const [error, setError] = useState<string>();
  const [newAccount, setNewAccount] = useState<string>();
  const [busy, setBusy] = useState(false);

  async function signIn(credential: string, chosen?: Role) {
    setError(undefined);
    setBusy(true);
    try {
      await loginWithGoogle(credential, chosen);
      setNewAccount(undefined);
    } catch (e) {
      if (e instanceof ApiError && e.code === "ROLE_REQUIRED") setNewAccount(credential);
      else setError(e instanceof Error ? e.message : "Google sign-in failed");
    } finally {
      setBusy(false);
    }
  }

  const onCredential = useEffectEvent((credential: string) => signIn(credential, role));

  useEffect(() => {
    const google = window.google?.accounts.id;
    if (!ready || !CLIENT_ID || !google || !button.current) return;
    // initialize() is global, so the page being shown sets it up again
    google.initialize({ client_id: CLIENT_ID, callback: ({ credential }) => onCredential(credential) });
    google.renderButton(button.current, {
      theme: "outline",
      size: "large",
      text: "continue_with",
      width: button.current.offsetWidth,
    });
  }, [ready]);

  if (!CLIENT_ID) return null;

  return (
    <div className="space-y-3">
      <Script src="https://accounts.google.com/gsi/client" onReady={() => setReady(true)} />
      <p className="text-center text-sm text-muted-foreground">or</p>
      <div ref={button} className="flex min-h-10 justify-center" />
      {newAccount && (
        <div className="space-y-2">
          <p className="text-sm">You are new here. What kind of account do you want?</p>
          <div className="flex gap-2">
            {ROLES.map(([value, label]) => (
              <Button key={value} variant="outline" size="sm" disabled={busy}
                onClick={() => signIn(newAccount, value)}>
                {label}
              </Button>
            ))}
          </div>
        </div>
      )}
      {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
    </div>
  );
}
