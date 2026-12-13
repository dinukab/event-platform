"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ApiError, apiGet, apiPost } from "@/lib/api";
import { clearTokens, getRefreshToken, onSessionExpired, saveTokens } from "@/lib/auth";
import type { AuthResponse, Role, User } from "@/types/auth";

const ME = ["me"];

async function fetchMe(): Promise<User | null> {
  if (!getRefreshToken()) return null;
  try {
    return await apiGet<User>("/me");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return null;
    throw error;
  }
}

/** `user` is undefined while loading and null when nobody is logged in. */
export function useAuth() {
  const queryClient = useQueryClient();
  const router = useRouter();
  const { data: user, error } = useQuery({
    queryKey: ME,
    queryFn: fetchMe,
    staleTime: Infinity,
  });

  useEffect(() => onSessionExpired(() => queryClient.setQueryData(ME, null)), [queryClient]);

  function start(response: AuthResponse) {
    saveTokens(response.accessToken, response.refreshToken);
    queryClient.setQueryData(ME, response.user);
    router.replace("/dashboard");
  }

  return {
    user,
    error,
    login: async (email: string, password: string) =>
      start(await apiPost<AuthResponse>("/auth/login", { email, password })),
    register: async (input: {
      fullName: string;
      email: string;
      phone: string;
      password: string;
      role: Role;
    }) => start(await apiPost<AuthResponse>("/auth/register", input)),
    loginWithGoogle: async (credential: string, role?: Role) =>
      start(await apiPost<AuthResponse>("/auth/google", { credential, role })),
    logout: () => {
      clearTokens();
      queryClient.clear();
      queryClient.setQueryData(ME, null);
      router.replace("/login");
    },
  };
}
