"use client";

import Link from "next/link";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { FormField } from "@/components/auth/form-field";
import { GoogleSignIn } from "@/components/auth/google-sign-in";
import { useAuth } from "@/components/auth/use-auth";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api";

const schema = z.object({
  fullName: z.string().trim().min(1, "Enter your name").max(150),
  email: z.email("Enter a valid email"),
  phone: z.string().regex(/^$|^\+?[0-9 ]{9,15}$/, "Enter a valid phone number"),
  password: z.string().min(8, "At least 8 characters").max(72, "At most 72 characters"),
  role: z.enum(["CUSTOMER", "PLANNER", "VENDOR"]),
});

const fields = ["fullName", "email", "phone", "password", "role"] as const;

export default function RegisterPage() {
  const { register: createAccount } = useAuth();
  const {
    control,
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<z.infer<typeof schema>>({
    resolver: zodResolver(schema),
    defaultValues: { fullName: "", email: "", phone: "", password: "", role: "CUSTOMER" },
  });

  const role = useWatch({ control, name: "role" });

  const onSubmit = handleSubmit(async (values) => {
    try {
      await createAccount(values);
      reset();
    } catch (error) {
      const serverErrors = error instanceof ApiError ? error.fieldErrors : {};
      fields.forEach((name) => {
        if (serverErrors[name]) setError(name, { message: serverErrors[name] });
      });
      setError("root", { message: error instanceof Error ? error.message : "Registration failed" });
    }
  });

  return (
    <Card className="w-full max-w-sm">
      <CardHeader>
        <CardTitle>Create your account</CardTitle>
      </CardHeader>
      <CardContent>
        <form onSubmit={onSubmit} noValidate className="space-y-4">
          <FormField id="role" label="I am a" error={errors.role?.message}>
            <select
              id="role"
              className="h-8 w-full rounded-lg border border-input bg-background px-2.5 text-sm"
              {...register("role")}
            >
              <option value="CUSTOMER">Customer (I am planning an event)</option>
              <option value="PLANNER">Event planner</option>
              <option value="VENDOR">Vendor (service provider)</option>
            </select>
          </FormField>
          <FormField id="fullName" label="Full name" error={errors.fullName?.message}>
            <Input id="fullName" autoComplete="name" {...register("fullName")} />
          </FormField>
          <FormField id="email" label="Email" error={errors.email?.message}>
            <Input id="email" type="email" autoComplete="email" {...register("email")} />
          </FormField>
          <FormField id="phone" label="Phone (optional)" error={errors.phone?.message}>
            <Input id="phone" type="tel" autoComplete="tel" {...register("phone")} />
          </FormField>
          <FormField id="password" label="Password" error={errors.password?.message}>
            <Input id="password" type="password" autoComplete="new-password" {...register("password")} />
          </FormField>
          {errors.root && <p role="alert" className="text-sm text-destructive">{errors.root.message}</p>}
          <Button type="submit" className="w-full" disabled={isSubmitting}>
            {isSubmitting ? "Creating account..." : "Register"}
          </Button>
          <p className="text-sm">
            Already registered? <Link href="/login" className="underline">Log in</Link>
          </p>
        </form>
        <div className="mt-4">
          <GoogleSignIn role={role} />
        </div>
      </CardContent>
    </Card>
  );
}
