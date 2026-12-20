export default function OfflineBharatSection({ t }) {
  const badges = [
    { main: 'मराठी', sub: 'Marathi Voice' },
    { main: 'हिन्दी', sub: 'Hindi Voice' },
    { main: '0 Net', sub: 'Offline AI' },
    { main: 'Khata', sub: 'Append Ledger' },
    { main: 'PDF', sub: 'Signed Bill' },
    { main: '0 Type', sub: 'Hands-Free' },
  ]

  return (
    <section id="offline" className="bharat-section">
      <div className="container">
        <div className="bharat-globe-top" aria-hidden="true">
          <div className="geo-half" style={{ background: '#C4B5FD', transform: 'rotate(180deg)', height: 52, width: 24 }} />
          <div className="geo-half" style={{ background: '#9333EA', transform: 'rotate(180deg)', height: 70, width: 32 }} />
          <div
            style={{
              width: 96,
              height: 96,
              borderRadius: '50%',
              background: 'radial-gradient(circle at 35% 30%, #60A5FA, #1E3A8A)',
              boxShadow: '0 10px 28px rgba(30, 58, 138, 0.35)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#ffffff',
              fontWeight: 800,
              fontSize: '1.1rem',
              border: '3px solid #E9D5FF',
            }}
          >
            भारत
          </div>
          <div className="geo-half" style={{ background: '#9333EA', height: 70, width: 32 }} />
          <div className="geo-half" style={{ background: '#C4B5FD', height: 52, width: 24 }} />
        </div>

        <div className="bharat-card">
          <h2 className="bharat-title">{t.bharat.title}</h2>
          <p className="bharat-subtitle">{t.bharat.subtitle}</p>

          <div className="bharat-badges">
            {badges.map((b) => (
              <div key={b.sub} className="bharat-circle-badge">
                <span className="bharat-badge-main">{b.main}</span>
                <span className="bharat-badge-sub">{b.sub}</span>
              </div>
            ))}
          </div>
        </div>
      </div>
    </section>
  )
}
