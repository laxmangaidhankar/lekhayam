import { useEffect, useState } from 'react';
import { BRAND_NAME } from './brand';
import type { VerifyResult } from './lib/verify';
import ScanView from './views/ScanView';
import PassportView from './views/PassportView';

type Route = { name: 'scan' } | { name: 'passport'; result: VerifyResult };

/** Tiny in-memory router: /, /passport. Nothing is stored; a reload of /passport returns to the scanner. */
export default function App() {
  const [route, setRoute] = useState<Route>({ name: 'scan' });

  useEffect(() => {
    if (location.pathname !== '/') history.replaceState(null, '', '/');
    const onPop = () => setRoute({ name: 'scan' });
    addEventListener('popstate', onPop);
    return () => removeEventListener('popstate', onPop);
  }, []);

  const showResult = (result: VerifyResult) => {
    history.pushState(null, '', '/passport');
    setRoute({ name: 'passport', result });
  };
  const back = () => { history.pushState(null, '', '/'); setRoute({ name: 'scan' }); };

  return (
    <div className="min-h-screen">
      <header className="border-b border-stone-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
          <button onClick={back} className="text-xl font-bold tracking-tight">{BRAND_NAME} <span className="font-normal text-stone-500">· Lender dashboard</span></button>
          <span className="text-sm text-stone-500">Verification runs in this browser</span>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-6 py-8">
        {route.name === 'scan' ? <ScanView onResult={showResult} /> : <PassportView result={route.result} onBack={back} />}
      </main>
    </div>
  );
}
