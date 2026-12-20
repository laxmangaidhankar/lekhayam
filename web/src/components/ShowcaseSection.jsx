export default function ShowcaseSection({ onOpenDownload, t }) {
  return (
    <section className="showcase-section">
      <div className="container">
        <div className="showcase-box">
          <div className="concentric-bg" aria-hidden="true">
            <div className="concentric-ring ring-1" />
            <div className="concentric-ring ring-2" />
            <div className="concentric-ring ring-3" />
            <div className="concentric-ring ring-4" />
          </div>

          <h2 className="showcase-heading" style={{ whiteSpace: 'pre-line' }}>
            {t.showcase.heading}
          </h2>

          <div className="showcase-grid">
            {/* Column 1 */}
            <div className="showcase-item">
              <div className="showcase-item-title">{t.showcase.items[0].title}</div>
              <div className="showcase-visual">
                <div
                  style={{
                    width: 148,
                    height: 118,
                    borderRadius: 20,
                    background: 'linear-gradient(145deg, #c4b5fd, #7c3aed)',
                    padding: 10,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                  }}
                >
                  <div
                    style={{
                      width: '100%',
                      height: '100%',
                      borderRadius: 14,
                      background: '#ffffff',
                      color: '#271344',
                      display: 'flex',
                      flexDirection: 'column',
                      alignItems: 'center',
                      justifyContent: 'center',
                      padding: 8,
                    }}
                  >
                    <span
                      style={{
                        fontSize: '0.65rem',
                        fontWeight: 700,
                        color: '#ec4899',
                        marginBottom: 4,
                      }}
                    >
                      VOICE CAPTURE
                    </span>
                    <span style={{ fontSize: '0.72rem', fontWeight: 600 }}>
                      2 kg साखर + 1 L तेल
                    </span>
                    <span
                      style={{
                        fontSize: '1.15rem',
                        fontWeight: 800,
                        marginTop: 4,
                        color: '#271344',
                      }}
                    >
                      ₹235.00
                    </span>
                  </div>
                </div>
              </div>
              <p className="showcase-item-desc">
                {t.showcase.items[0].desc}
              </p>
            </div>

            {/* Column 2 */}
            <div className="showcase-item">
              <div className="showcase-item-title">{t.showcase.items[1].title}</div>
              <div className="showcase-visual">
                <div
                  style={{
                    width: 158,
                    height: 100,
                    borderRadius: 16,
                    background: 'linear-gradient(135deg, #2dd4bf, #0d9488)',
                    padding: '14px 16px',
                    display: 'flex',
                    flexDirection: 'column',
                    justifyContent: 'space-between',
                    color: '#042f2e',
                    textAlign: 'left',
                    boxShadow: '0 10px 24px rgba(0,0,0,0.2)',
                  }}
                >
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                    }}
                  >
                    <span style={{ fontWeight: 800, fontSize: '0.95rem' }}>
                      kg • g • L
                    </span>
                    <span
                      style={{
                        width: 22,
                        height: 18,
                        borderRadius: 4,
                        background: '#f8fafc',
                        display: 'inline-block',
                      }}
                    />
                  </div>
                  <div style={{ display: 'flex', gap: 6 }}>
                    <span
                      style={{
                        width: 26,
                        height: 6,
                        borderRadius: 3,
                        background: 'rgba(255,255,255,0.45)',
                      }}
                    />
                    <span
                      style={{
                        width: 26,
                        height: 6,
                        borderRadius: 3,
                        background: 'rgba(255,255,255,0.45)',
                      }}
                    />
                    <span
                      style={{
                        width: 26,
                        height: 6,
                        borderRadius: 3,
                        background: 'rgba(255,255,255,0.45)',
                      }}
                    />
                  </div>
                </div>
              </div>
              <p className="showcase-item-desc">
                {t.showcase.items[1].desc}
              </p>
            </div>

            {/* Column 3 */}
            <div className="showcase-item">
              <div className="showcase-item-title">{t.showcase.items[2].title}</div>
              <div className="showcase-visual">
                <div style={{ position: 'relative', width: 130, height: 110 }}>
                  <div
                    style={{
                      position: 'absolute',
                      top: 6,
                      left: 10,
                      width: 68,
                      height: 68,
                      borderRadius: 16,
                      background: '#fb7185',
                    }}
                  />
                  <div
                    style={{
                      position: 'absolute',
                      bottom: 4,
                      right: 10,
                      width: 68,
                      height: 68,
                      borderRadius: 16,
                      background: '#c4b5fd',
                    }}
                  />
                  <div
                    style={{
                      position: 'absolute',
                      top: 20,
                      left: 28,
                      width: 68,
                      height: 68,
                      borderRadius: 16,
                      background: '#ffffff',
                      color: '#111827',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      fontSize: '2rem',
                      fontWeight: 800,
                      boxShadow: '0 8px 20px rgba(0,0,0,0.18)',
                    }}
                  >
                    ₹
                  </div>
                </div>
              </div>
              <p className="showcase-item-desc">
                {t.showcase.items[2].desc}
              </p>
            </div>
          </div>

          {/* Overlapping Bottom QR Card */}
          <div className="qr-overlap-wrap">
            <button
              type="button"
              className="qr-card"
              onClick={onOpenDownload}
              aria-label="Scan to download Lekhyam App"
            >
              <svg width="92" height="92" viewBox="0 0 92 92" fill="none">
                <rect width="92" height="92" rx="8" fill="#FFFFFF" />
                <rect x="6" y="6" width="24" height="24" rx="4" stroke="#111827" strokeWidth="5" />
                <rect x="13" y="13" width="10" height="10" fill="#5F259F" />
                <rect x="62" y="6" width="24" height="24" rx="4" stroke="#111827" strokeWidth="5" />
                <rect x="69" y="13" width="10" height="10" fill="#5F259F" />
                <rect x="6" y="62" width="24" height="24" rx="4" stroke="#111827" strokeWidth="5" />
                <rect x="13" y="69" width="10" height="10" fill="#5F259F" />
                <rect x="38" y="8" width="6" height="6" fill="#111827" />
                <rect x="48" y="14" width="6" height="10" fill="#111827" />
                <rect x="38" y="24" width="14" height="6" fill="#111827" />
                <rect x="8" y="38" width="12" height="6" fill="#111827" />
                <rect x="24" y="42" width="10" height="10" fill="#5F259F" />
                <rect x="40" y="38" width="12" height="12" fill="#111827" />
                <rect x="58" y="40" width="8" height="14" fill="#111827" />
                <rect x="72" y="38" width="12" height="8" fill="#111827" />
                <rect x="40" y="56" width="10" height="10" fill="#111827" />
                <rect x="56" y="60" width="12" height="8" fill="#5F259F" />
                <rect x="74" y="54" width="10" height="14" fill="#111827" />
                <rect x="38" y="74" width="14" height="10" fill="#111827" />
                <rect x="60" y="74" width="24" height="10" fill="#111827" />
              </svg>
            </button>
            <div className="qr-caption" style={{ whiteSpace: 'pre-line' }}>
              {t.showcase.qrCaption}
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}
