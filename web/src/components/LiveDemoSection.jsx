import { useState } from 'react'
import { Mic, MicOff, Printer, CheckCircle2, Lock } from 'lucide-react'
import { parseSaleText } from '../utils/saleParser'
import { useVoiceRecognition } from '../hooks/useVoiceRecognition'

const SAMPLES = {
  mr: [
    'दोन किलो तांदूळ साठ रुपये किलो, अर्धा किलो तूर डाळ ऐंशी रुपये आणि एक लिटर तेल एकशे पंचेचाळीस रुपये.',
    'पाच किलो गहू चाळीस रुपये किलो आणि दोनशे पन्नास ग्रॅम चहा पावडर नव्वद रुपये.',
  ],
  hi: [
    'तीन किलो आटा पैंतालीस रुपये किलो, एक किलो चीनी बयालीस रुपये और दो साबुन साठ रुपये।',
    'दो लीटर दूध साठ रुपये लीटर और आधा किलो पनीर दो सौ रुपये।',
  ],
  en: [
    '2 kg Rice 60 rupees per kg, 500 g Toor Dal 80 rupees and 1 L Oil 145 rupees.',
    '5 kg Wheat 40 rupees per kg and 250 g Tea Powder 90 rupees.',
  ],
}

const SHOP_NAMES = {
  mr: 'श्री गणेश किराणा स्टोअर्स, पुणे',
  hi: 'लक्ष्मी जनरल स्टोअर्स, इंदौर',
  en: 'Ganesh Kirana & General Stores, Pune',
}

export default function LiveDemoSection() {
  const [lang, setLang] = useState('mr')
  const [saleText, setSaleText] = useState(SAMPLES.mr[0])
  const [receiptCounter, setReceiptCounter] = useState(1042)
  const [ledger, setLedger] = useState([
    { id: 'LK-2026-1041', summary: '3 items • Signed PDF', total: 265, time: '09:42 AM' },
  ])

  const { listening, error, startListening, stopListening } =
    useVoiceRecognition((transcript) => {
      setSaleText(transcript)
    })

  const parsedItems = parseSaleText(saleText)
  const totalAmount = parsedItems.reduce((sum, item) => sum + item.amount, 0)
  const currentReceiptNo = `LK-2026-${receiptCounter}`

  const handleSelectLang = (code) => {
    setLang(code)
    setSaleText(SAMPLES[code][0])
  }

  const handleLogToLedger = () => {
    if (parsedItems.length === 0) return
    setLedger((prev) => [
      {
        id: currentReceiptNo,
        summary: `${parsedItems.length} items • Signed PDF`,
        total: totalAmount,
        time: 'Just now',
      },
      ...prev,
    ])
    setReceiptCounter((c) => c + 1)
  }

  return (
    <section id="demo" className="demo-section">
      <div className="container">
        <div className="section-header">
          <span className="section-tag">Universal Voice &amp; Text Engine</span>
          <h2 className="section-title">
            Speak or type any sale. Get an append-only ledger &amp; signed PDF.
          </h2>
          <p className="section-desc">
            Try speaking with your microphone or typing any custom Marathi,
            Hindi, or English sale below—Lekhyam parses every item, weight, and
            price automatically.
          </p>
        </div>

        <div className="demo-grid">
          <div className="demo-panel">
            <div className="lang-tabs" style={{ flexWrap: 'wrap' }}>
              <button
                type="button"
                className={`lang-tab ${lang === 'mr' ? 'active' : ''}`}
                onClick={() => handleSelectLang('mr')}
              >
                मराठी (Marathi)
              </button>
              <button
                type="button"
                className={`lang-tab ${lang === 'hi' ? 'active' : ''}`}
                onClick={() => handleSelectLang('hi')}
              >
                हिन्दी (Hindi)
              </button>
              <button
                type="button"
                className={`lang-tab ${lang === 'en' ? 'active' : ''}`}
                onClick={() => handleSelectLang('en')}
              >
                English
              </button>
            </div>

            <button
              type="button"
              onClick={() => (listening ? stopListening() : startListening(lang))}
              className={`hero-mic-btn ${listening ? 'listening' : ''}`}
              style={{ marginBottom: 12 }}
            >
              {listening ? <MicOff size={18} /> : <Mic size={18} />}
              <span>
                {listening ? 'Listening... Tap to Stop' : 'Speak Any Sale (Live Mic)'}
              </span>
            </button>

            {error && <div className="hero-mic-hint">{error}</div>}

            <textarea
              rows={3}
              className="hero-sale-textarea"
              style={{ marginBottom: 14, fontSize: '0.9rem' }}
              value={saleText}
              onChange={(e) => setSaleText(e.target.value)}
              placeholder="Speak or type any items, weights (kg, g, L, pcs), and prices..."
            />

            <div className="sample-list">
              {SAMPLES[lang].map((sample, idx) => (
                <button
                  key={sample}
                  type="button"
                  className={`sample-btn ${saleText === sample ? 'active' : ''}`}
                  onClick={() => setSaleText(sample)}
                >
                  <div
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 6,
                      fontSize: '0.73rem',
                      color: 'var(--brand-purple-bright)',
                      fontWeight: 700,
                      marginBottom: 3,
                    }}
                  >
                    <Mic size={12} /> PRESET #{idx + 1}
                  </div>
                  <div>&ldquo;{sample}&rdquo;</div>
                </button>
              ))}
            </div>

            <button
              type="button"
              className="btn-primary"
              style={{ width: '100%', justifyContent: 'center' }}
              onClick={handleLogToLedger}
            >
              <CheckCircle2 size={17} /> Log to Append-Only Ledger
            </button>

            <div className="ledger-box">
              <div className="ledger-title">
                <Lock size={12} style={{ display: 'inline', marginRight: 5 }} />
                Append-Only Offline Ledger
              </div>
              {ledger.map((row) => (
                <div key={row.id} className="ledger-entry">
                  <div>
                    <strong>{row.id}</strong> • {row.summary}
                  </div>
                  <div style={{ fontWeight: 700, color: 'var(--brand-purple-bright)' }}>
                    ₹{row.total}.00 ({row.time})
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="pdf-preview">
            <div className="pdf-header">
              <div>
                <div style={{ fontWeight: 800, fontSize: '1.08rem', color: 'var(--text-primary)' }}>
                  {SHOP_NAMES[lang]}
                </div>
                <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                  Signed Digital Receipt • Zero-Typing Offline Bill
                </div>
              </div>
              <div style={{ textAlign: 'right', fontSize: '0.78rem', color: 'var(--text-body)' }}>
                <div>
                  <strong>{currentReceiptNo}</strong>
                </div>
                <div>Offline Mode</div>
              </div>
            </div>

            <table className="pdf-table">
              <thead>
                <tr>
                  <th>Item</th>
                  <th>Weight / Qty</th>
                  <th>Rate</th>
                  <th style={{ textAlign: 'right' }}>Amount</th>
                </tr>
              </thead>
              <tbody>
                {parsedItems.length === 0 ? (
                  <tr>
                    <td colSpan={4} style={{ textAlign: 'center', color: 'var(--text-muted)', padding: '20px 0' }}>
                      Speak or type a sale to preview receipt rows
                    </td>
                  </tr>
                ) : (
                  parsedItems.map((item, idx) => (
                    <tr key={`${item.name}-${idx}`}>
                      <td>{item.name}</td>
                      <td>{item.qty}</td>
                      <td>{item.rate}</td>
                      <td style={{ textAlign: 'right', fontWeight: 600 }}>
                        ₹{item.amount}.00
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>

            <div className="pdf-total-bar">
              <span>Grand Total</span>
              <span>₹{totalAmount}.00</span>
            </div>

            <div className="pdf-footer-sign">
              <div>
                <div style={{ fontWeight: 700, color: '#22c55e' }}>
                  ✓ Cryptographically Appended &amp; Signed
                </div>
                <div>Generated offline on-device as PDF</div>
              </div>
              <div style={{ textAlign: 'right' }}>
                <div
                  style={{
                    fontFamily: 'Georgia, serif',
                    fontStyle: 'italic',
                    fontSize: '1rem',
                    color: 'var(--brand-purple-bright)',
                    fontWeight: 700,
                  }}
                >
                  Lekhyam Verified
                </div>
                <button
                  type="button"
                  onClick={() => window.print()}
                  style={{
                    marginTop: 6,
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 5,
                    background: 'var(--bg-card-alt)',
                    border: '1px solid var(--border-color)',
                    borderRadius: 999,
                    padding: '4px 12px',
                    fontSize: '0.74rem',
                    fontWeight: 600,
                    color: 'var(--text-primary)',
                  }}
                >
                  <Printer size={12} /> Print / Save PDF
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}
