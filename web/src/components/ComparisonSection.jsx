import { XCircle, CheckCircle2 } from 'lucide-react'
import { useScrollReveal } from '../hooks/useScrollReveal'

const OLD_WAY = [
  'Requires a laptop/desktop with expensive billing software—or handwritten notebooks.',
  'Someone must type every item or fill in registers from memory late at night.',
  'Needs stable internet or complex desktop backups.',
  'Frequent calculation mistakes on weights (250g, 500g, 1.5kg) during rush hours.',
  'No clean, signed PDF receipt for customers or wholesale records.',
]

const LEKHYAM_WAY = [
  'Runs on a single ordinary Android phone placed on a counter stand.',
  'Completely hands-free: speak the sale in Marathi or Hindi with zero typing.',
  '100% offline engine—works with zero internet in every town and village.',
  'Automatically parses weights, quantities, prices, and calculates exact totals.',
  'Logs in an append-only ledger & generates a signed PDF receipt with shop details.',
]

export default function ComparisonSection() {
  const [ref, visible] = useScrollReveal()

  return (
    <section className={`compare-section reveal ${visible ? 'is-visible' : ''}`} ref={ref}>
      <div className="container">
        <div className="section-header">
          <span className="section-tag">What Changes in India</span>
          <h2 className="section-title">
            Replace laptops &amp; night-time notebooks with one phone
          </h2>
          <p className="section-desc">
            See why Indian shopkeepers are switching from manual registers and
            desktop POS systems to Lekhyam.
          </p>
        </div>

        <div className="compare-grid">
          <div className="compare-card">
            <h3 style={{ fontSize: '1.22rem', fontWeight: 800, color: 'var(--text-muted)', marginBottom: 16 }}>
              Old Way (Notebooks &amp; Laptop POS)
            </h3>
            {OLD_WAY.map((text) => (
              <div key={text} className="compare-row">
                <XCircle size={18} color="#ef4444" style={{ flexShrink: 0, marginTop: 2 }} />
                <span style={{ color: 'var(--text-body)' }}>{text}</span>
              </div>
            ))}
          </div>

          <div className="compare-card lekhyam">
            <h3 style={{ fontSize: '1.22rem', fontWeight: 800, color: 'var(--brand-purple-bright)', marginBottom: 16 }}>
              The Lekhyam Way (1 Phone, Offline)
            </h3>
            {LEKHYAM_WAY.map((text) => (
              <div key={text} className="compare-row">
                <CheckCircle2 size={18} color="#22c55e" style={{ flexShrink: 0, marginTop: 2 }} />
                <span style={{ color: 'var(--text-primary)', fontWeight: 500 }}>{text}</span>
              </div>
            ))}
          </div>
        </div>
      </div>
    </section>
  )
}
