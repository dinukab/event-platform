export type Role = "CUSTOMER" | "PLANNER" | "VENDOR" | "ADMIN";

export type User = {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  roles: Role[];
};

export type AuthResponse = {
  accessToken: string;
  refreshToken: string;
  user: User;
};
