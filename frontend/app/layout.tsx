import "./globals.css";
import { headers } from "next/headers";
import AppShell from "./components/AppShell";

export default async function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const headersList = await headers();
  const nonce = headersList.get("x-nonce") ?? undefined;
  const clientId =
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID ||
    "411051502805-kktsu5dn98f504upsj8jlh1qmroq9k48.apps.googleusercontent.com";

  return (
    <html lang="pt-BR" className="h-full" data-nonce={nonce}>
      <body className="h-full antialiased text-slate-900 bg-slate-50 overflow-hidden">
        <AppShell clientId={clientId}>{children}</AppShell>
      </body>
    </html>
  );
}
