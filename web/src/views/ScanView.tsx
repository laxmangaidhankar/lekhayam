import { useEffect, useRef, useState } from 'react';
import { BrowserQRCodeReader, type IScannerControls } from '@zxing/browser';
import { verifyPassportQr, type VerifyResult } from '../lib/verify';

export default function ScanView({ onResult }: { onResult: (r: VerifyResult) => void }) {
  const video = useRef<HTMLVideoElement>(null);
  const controls = useRef<IScannerControls | null>(null);
  const [scanning, setScanning] = useState(false);
  const [text, setText] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const stop = () => { controls.current?.stop(); controls.current = null; setScanning(false); };
  useEffect(() => stop, []);

  const handle = async (code: string) => {
    setBusy(true); setError(null);
    try { onResult(await verifyPassportQr(code)); } catch (e) { setError((e as Error).message); } finally { setBusy(false); }
  };

  const start = async () => {
    setError(null);
    try {
      const reader = new BrowserQRCodeReader();
      setScanning(true);
      controls.current = await reader.decodeFromVideoDevice(undefined, video.current!, (res, _err, c) => {
        if (res) { c.stop(); setScanning(false); void handle(res.getText()); }
      });
    } catch (e) { setScanning(false); setError('Camera unavailable: ' + (e as Error).message); }
  };

  const upload = async (file: File) => {
    setError(null);
    const url = URL.createObjectURL(file);
    try { await handle((await new BrowserQRCodeReader().decodeFromImageUrl(url)).getText()); }
    catch { setError('No passport QR found in that image.'); }
    finally { URL.revokeObjectURL(url); }
  };

  return (
    <div className="grid gap-6 md:grid-cols-2">
      <section className="rounded-2xl border border-stone-200 bg-white p-6">
        <h2 className="text-lg font-semibold">Scan the vendor's passport QR</h2>
        <p className="mt-1 text-sm text-stone-600">Ask the vendor to open Passport → Show QR on their phone.</p>
        <div className="mt-4 aspect-square overflow-hidden rounded-xl bg-stone-900">
          <video ref={video} className="h-full w-full object-cover" muted playsInline />
        </div>
        <button onClick={scanning ? stop : start} disabled={busy}
          className="mt-4 w-full rounded-xl bg-emerald-700 px-4 py-3 font-semibold text-white hover:bg-emerald-800 disabled:opacity-50">
          {scanning ? 'Stop camera' : 'Start camera'}
        </button>
      </section>
      <section className="space-y-6">
        <div className="rounded-2xl border border-stone-200 bg-white p-6">
          <h2 className="text-lg font-semibold">Or upload a photo of the QR</h2>
          <input type="file" accept="image/*" className="mt-3 block w-full text-sm"
            onChange={(e) => e.target.files?.[0] && upload(e.target.files[0])} />
        </div>
        <div className="rounded-2xl border border-stone-200 bg-white p-6">
          <h2 className="text-lg font-semibold">Or paste the passport text</h2>
          <textarea value={text} onChange={(e) => setText(e.target.value)} rows={5} placeholder="DD1.…"
            className="mt-3 w-full rounded-lg border border-stone-300 p-2 font-mono text-xs" />
          <button onClick={() => handle(text)} disabled={busy || !text.trim()}
            className="mt-3 w-full rounded-xl bg-stone-900 px-4 py-3 font-semibold text-white disabled:opacity-40">Verify</button>
        </div>
        {error && <p className="rounded-xl bg-red-50 p-4 text-red-800">{error}</p>}
      </section>
    </div>
  );
}
