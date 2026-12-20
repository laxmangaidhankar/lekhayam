import { useScrollReveal } from '../hooks/useScrollReveal'

export default function IndiaRecordsSection({ t }) {
  const [ref, visible] = useScrollReveal()

  return (
    <section
      id="india-records"
      className={`records-section reveal ${visible ? 'is-visible' : ''}`}
      ref={ref}
    >
      <div className="container">
        <div className="section-header">
          <span className="section-tag">{t.records.tag}</span>
          <h2 className="section-title">{t.records.title}</h2>
          <p className="section-desc">{t.records.desc}</p>
        </div>

        <div className="records-grid">
          {t.records.cards.map((item) => (
            <div key={item.title} className="record-card">
              <div className="record-stat">{item.stat}</div>
              <h3 className="record-title">{item.title}</h3>
              <p className="record-desc">{item.desc}</p>
            </div>
          ))}
        </div>

        <p className="record-source-note">{t.records.source}</p>
      </div>
    </section>
  )
}
