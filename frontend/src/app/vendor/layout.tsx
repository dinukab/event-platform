import { RoleArea } from "@/components/auth/role-area";

export default function Layout({ children }: { children: React.ReactNode }) {
  return <RoleArea role="VENDOR">{children}</RoleArea>;
}
