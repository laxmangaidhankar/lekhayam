import { useScrollReveal } from '../hooks/useScrollReveal'

const STEPS = [
  {
    step: '01',
    title: 'Put One Phone on a Stand',
    desc: 'No laptop, no barcode scanner, no thermal printer required. Just place any ordinary Android phone on your shop counter stand.',
  },
  {
    step: '02',
    title: 'Speak the Sale Naturally',
    desc: 'Speak in Marathi or Hindi as you hand items to the customer. Lekhyam captures every item, weight, quantity, and unit price automatically.',
  },
  {
    step: '03',
    title: 'Append Ledger & Signed PDF',
    desc: 'Every sale is logged in an append-only ledger and generates a complete PDF receipt with your shop name, details, and signature—offline.',
  },
]

const RECEIPT_FIELDS = [
  { label: 'Shop Name & Details', value: 'Auto-stamped header & address' },
  { label: 'Item & Weight', value: 'kg, grams, litres, pieces' },
  { label: 'Unit Rate & Math', value: 'Zero manual calculation' },
  { label: 'Grand Total', value: 'Instant verified sum in ₹' },
  { label: 'Receipt Number', value: 'Sequential & chronological' },
  { label: 'Append-Only Ledger', value: 'Tamper-proof daily log' },
  { label: 'Digital Signature', value: 'Owner sign on every PDF' },
  { label: 'Offline Storage', value: '100% on-device, zero internet' },
]

export default function WorkflowFieldsSection() {
  const [ref, visible] = useScrollReveal()

  return (
    <section className={`workflow-section reveal ${visible ? 'is-visible' : ''}`} ref={ref}>
      <div className="container">
        <div className="section-header">
          <span className="section-tag">How Lekhyam Works</span>
          <h2 className="section-title">
            Three steps from spoken sale to signed PDF receipt
          </h2>
          <p className="section-desc">
            Designed for busy Indian shop counters where your hands are full
            weighing groceries, packing items, and serving customers.
          </p>
        </div>

        <div className="workflow-grid">
          {STEPS.map((s) => (
            <div key={s.step} className="workflow-card">
              <div className="workflow-step-num">{s.step}</div>
              <h3 style={{ fontSize: '1.18rem', fontWeight: 700, marginBottom: 8 }}>
                {s.title}
              </h3>
              <p style={{ fontSize: '0.92rem', color: '#4b5563', lineHeight: 1.6 }}>
                {s.desc}
              </p>
            </div>
          ))}
        </div>

     
      </div>
    </section>
  )
}
