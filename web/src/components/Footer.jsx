export default function Footer({ onOpenDownload, onOpenPitch }) {
  return (
    <footer id="footer" className="footer">
      <div className="container">
        <div className="footer-grid">
          <div>
            <a href="#" className="brand-logo" style={{ marginBottom: 12 }}>
              <span className="brand-badge">ले</span>
              <span>Lekhyam</span>
            </a>
            <p style={{ fontSize: '0.82rem', color: '#6b7280', lineHeight: 1.55 }}>
              Hands-free offline voice billing and signed PDF receipts for every
              Indian shop.
            </p>
          </div>

          <div>
            <div className="footer-col-title">Solutions</div>
            <ul className="footer-links">
              <li><a href="#solutions">Voice Billing</a></li>
              <li><a href="#solutions">Append-Only Ledger</a></li>
              <li><a href="#solutions">Signed PDF Receipts</a></li>
              <li><a href="#offline">Offline Mode</a></li>
            </ul>
          </div>

          <div>
            <div className="footer-col-title">Shop Types</div>
            <ul className="footer-links">
              <li><a href="#solutions">Kirana &amp; Grocery</a></li>
              <li><a href="#solutions">Vegetable &amp; Fruit</a></li>
              <li><a href="#solutions">Dairy &amp; Bakery</a></li>
              <li><a href="#solutions">Medical &amp; Hardware</a></li>
            </ul>
          </div>

          <div>
            <div className="footer-col-title">Languages</div>
            <ul className="footer-links">
              <li><a href="#demo">मराठी (Marathi)</a></li>
              <li><a href="#demo">हिन्दी (Hindi)</a></li>
              <li><a href="#offline">Zero-Typing Engine</a></li>
              <li><a href="#offline">Weight &amp; Unit Parser</a></li>
            </ul>
          </div>

          <div>
            <div className="footer-col-title">Company</div>
            <ul className="footer-links">
              <li><button type="button" onClick={onOpenPitch}>Short Pitch</button></li>
              <li><a href="#company">About Lekhyam</a></li>
              <li><a href="#demo">Live Demo</a></li>
              <li><a href="#footer">Contact Us</a></li>
            </ul>
          </div>

          <div>
            <div className="footer-col-title">Get the App</div>
            <ul className="footer-links">
              <li>
                <button
                  type="button"
                  className="footer-download-btn"
                  onClick={onOpenDownload}
                >
                  DOWNLOAD NOW
                </button>
              </li>
              <li style={{ marginTop: 10 }}>
                <span
                  style={{
                    display: 'inline-block',
                    padding: '6px 10px',
                    border: '1px solid #d1d5db',
                    borderRadius: 8,
                    fontSize: '0.72rem',
                    fontWeight: 700,
                    color: '#374151',
                  }}
                >
                  100% OFFLINE • VERIFIED
                </span>
              </li>
            </ul>
          </div>
        </div>

        <div className="footer-bottom">
          <p style={{ marginBottom: 6 }}>
            * Designed for Indian retail — zero typing, zero internet, complete
            signed PDF receipts on an ordinary phone.
          </p>
          <p>© 2026 Lekhyam. All rights reserved.</p>
        </div>

        <div className="footer-giant-wordmark" aria-hidden="true">
          Lekhyam
        </div>
      </div>
    </footer>
  )
}
