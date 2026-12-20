import { X, Smartphone, FileText } from 'lucide-react'

export function DownloadModal({ open, onClose }) {
  if (!open) return null
  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <button
          type="button"
          className="modal-close"
          onClick={onClose}
          aria-label="Close modal"
        >
          <X size={18} />
        </button>

        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 8,
            color: '#5f259f',
            fontWeight: 700,
            fontSize: '0.85rem',
            marginBottom: 10,
          }}
        >
          <Smartphone size={18} /> LEKHYAM FOR ANDROID
        </div>

        <h3 style={{ fontSize: '1.45rem', fontWeight: 800, marginBottom: 10 }}>
          Install Lekhyam on one ordinary phone
        </h3>
        <p style={{ color: '#4b5563', fontSize: '0.94rem', marginBottom: 18 }}>
          Put your phone on a counter stand, speak the sale in Marathi or Hindi,
          and generate signed PDF receipts completely offline—no laptop, no
          billing software, and zero typing.
        </p>

        <div
          style={{
            background: '#faf8ff',
            border: '1px solid #ddd6fe',
            borderRadius: 14,
            padding: 16,
            fontSize: '0.86rem',
            color: '#374151',
            marginBottom: 20,
          }}
        >
          <strong>Included in v1.0 Offline Build:</strong>
          <ul style={{ marginTop: 8, paddingLeft: 18, lineHeight: 1.7 }}>
            <li>Marathi &amp; Hindi on-device voice recognition</li>
            <li>Automatic weight, quantity &amp; price calculation</li>
            <li>Append-only tamper-proof ledger</li>
            <li>Signed PDF receipt with shop name &amp; details</li>
          </ul>
        </div>

        <button
          type="button"
          className="btn-primary"
          style={{ width: '100%', justifyContent: 'center' }}
          onClick={onClose}
        >
          Got It
        </button>
      </div>
    </div>
  )
}

export function PitchModal({ open, onClose }) {
  if (!open) return null
  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <button
          type="button"
          className="modal-close"
          onClick={onClose}
          aria-label="Close modal"
        >
          <X size={18} />
        </button>

        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 8,
            color: '#5f259f',
            fontWeight: 700,
            fontSize: '0.85rem',
            marginBottom: 10,
          }}
        >
          <FileText size={18} /> LEKHYAM — SHORT PITCH
        </div>

        <h3 style={{ fontSize: '1.35rem', fontWeight: 800, marginBottom: 12 }}>
          What changes in India
        </h3>
        <p style={{ color: '#374151', fontSize: '0.93rem', marginBottom: 14 }}>
          Indian shops shouldn&apos;t need a laptop, billing software, or someone
          typing every sale. Just install Lekhyam on one phone—it captures every
          sale automatically, calculates the totals, and generates a complete,
          signed PDF receipt with shop details, weights, and prices. Nothing
          typed by hand.
        </p>
        <p
          style={{
            color: '#4b5563',
            fontSize: '0.9rem',
            background: '#f9fafb',
            padding: 14,
            borderRadius: 12,
            borderLeft: '3px solid #5f259f',
            marginBottom: 20,
          }}
        >
          Today, recording every sale in India requires either a laptop/desktop
          with billing software or handwritten notebooks filled in from memory
          at night. Lekhyam replaces all of that with a single offline app on an
          ordinary phone. Put it on a stand, speak the sale in Marathi or Hindi,
          and it automatically captures every item, weight, quantity, and price,
          calculates the total, logs it in an append-only ledger, and generates
          a complete PDF receipt with your shop name, details, and
          signature—completely hands-free, with zero typing and zero internet.
        </p>

        <button
          type="button"
          className="btn-primary"
          style={{ width: '100%', justifyContent: 'center' }}
          onClick={onClose}
        >
          Close
        </button>
      </div>
    </div>
  )
}
