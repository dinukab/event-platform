"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/components/auth/use-auth";
import type { Role } from "@/types/auth";

// someone with several roles lands on the first one in this list
const HOMES: [Role, string][] = [
  ["ADMIN", "/admin/verifications"],
  ["PLANNER", "/planner/requests"],
  ["VENDOR", "/vendor/requests"],
  ["CUSTOMER", "/customer/events"],
];

export default function DashboardPage() {
  const { user, error } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (user === null) router.replace("/login");
    if (user) router.replace(HOMES.find(([role]) => user.roles.includes(role))?.[1] ?? "/login");
  }, [user, router]);

  return <p className="p-8">{error ? "Cannot reach the server. Please try again." : "Loading..."}</p>;
}
