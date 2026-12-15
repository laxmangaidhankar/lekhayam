import { BRAND_NAME } from './brand';

export default function App() {
  return (
    <main className="mx-auto max-w-4xl p-6">
      <h1 className="text-3xl font-bold">{BRAND_NAME} · Lender dashboard</h1>
      <p className="mt-2 text-stone-600">Scan a vendor's credit passport QR to verify it.</p>
    </main>
  );
}
