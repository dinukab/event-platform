"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/components/auth/use-auth";
import type { Role } from "@/types/auth";

/**
 * Shell for the pages of one role. This only decides what to show:
 * the backend is what protects the data.
 */
export function RoleArea({ role, children }: { role: Role; children: React.ReactNode }) {
  const { user, error, logout } = useAuth();
  const router = useRouter();
  const allowed = user?.roles.includes(role) ?? false;

  useEffect(() => {
    if (user === null) router.replace("/login");
    else if (user && !allowed) router.replace("/dashboard");
  }, [user, allowed, router]);

  if (error) return <p className="p-8">Cannot reach the server. Please try again.</p>;
  if (!user || !allowed) return <p className="p-8">Loading...</p>;

  return (
    <>
      <header className="flex items-center justify-between border-b px-6 py-3">
        <span className="font-semibold">Eventora</span>
        <div className="flex items-center gap-3 text-sm">
          <span>{user.fullName}</span>
          <Button variant="outline" size="sm" onClick={logout}>
            Log out
          </Button>
        </div>
      </header>
      <main className="p-6">{children}</main>
    </>
  );
}
