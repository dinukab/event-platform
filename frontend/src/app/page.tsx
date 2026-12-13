"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";

type Health = { status: string };

function useHealth(url: string) {
  const [status, setStatus] = useState("checking...");
  useEffect(() => {
    fetch(url)
      .then((r) => r.json())
      .then((d: Health) => setStatus(d.status))
      .catch(() => setStatus("DOWN"));
  }, [url]);
  return status;
}

export default function Home() {
  const backend = useHealth(`${process.env.NEXT_PUBLIC_API_URL}/health`);
  const ai = useHealth(`${process.env.NEXT_PUBLIC_AI_URL}/health`);

  return (
    <main className="min-h-screen flex items-center justify-center p-8">
      <Card className="w-full max-w-md">
        <CardHeader>
          <CardTitle>Event Platform – system check</CardTitle>
        </CardHeader>
        <CardContent className="space-y-2">
          <p>Backend: <strong>{backend}</strong></p>
          <p>AI service: <strong>{ai}</strong></p>
          <p className="pt-2 text-sm">
            <Link href="/login" className="underline">Log in</Link>
            {" · "}
            <Link href="/register" className="underline">Register</Link>
          </p>
        </CardContent>
      </Card>
    </main>
  );
}