import {
  ShoppingBag,
  Apple,
  Milk,
  Pill,
  Wrench,
  CakeSlice,
  Shirt,
  Wheat,
  Coffee,
  BookOpen,
  Sprout,
  Store,
  ArrowRight,
} from 'lucide-react'
import { useScrollReveal } from '../hooks/useScrollReveal'

const ROW_1 = [
  { label: 'Kirana & Grocery', bg: '#FCE7F3', icon: ShoppingBag },
  { label: 'Fruit & Vegetable', bg: '#EDE9FE', icon: Apple },
  { label: 'Dairy & Milk Booth', bg: '#FFEDD5', icon: Milk },
  { label: 'Medical & Pharmacy', bg: '#F3F4F6', icon: Pill },
   { label: 'Kirana & Grocery', bg: '#FCE7F3', icon: ShoppingBag },
  { label: 'Fruit & Vegetable', bg: '#EDE9FE', icon: Apple },
  { label: 'Dairy & Milk Booth', bg: '#FFEDD5', icon: Milk },
  { label: 'Medical & Pharmacy', bg: '#F3F4F6', icon: Pill },
    { label: 'Kirana & Grocery', bg: '#FCE7F3', icon: ShoppingBag },
  { label: 'Fruit & Vegetable', bg: '#EDE9FE', icon: Apple },
  { label: 'Dairy & Milk Booth', bg: '#FFEDD5', icon: Milk },
  { label: 'Medical & Pharmacy', bg: '#F3F4F6', icon: Pill },
   { label: 'Kirana & Grocery', bg: '#FCE7F3', icon: ShoppingBag },
  { label: 'Fruit & Vegetable', bg: '#EDE9FE', icon: Apple },
  { label: 'Dairy & Milk Booth', bg: '#FFEDD5', icon: Milk },
  { label: 'Medical & Pharmacy', bg: '#F3F4F6', icon: Pill },
]

const ROW_2 = [
  { label: 'Hardware & Paint', bg: '#EDE9FE', icon: Wrench },
  { label: 'Bakery & Sweets', bg: '#FFEDD5', icon: CakeSlice },
  { label: 'Textiles & Garments', bg: '#FCE7F3', icon: Shirt },
  { label: 'Grains & Wholesale', bg: '#EDE9FE', icon: Wheat },
    { label: 'Hardware & Paint', bg: '#EDE9FE', icon: Wrench },
  { label: 'Bakery & Sweets', bg: '#FFEDD5', icon: CakeSlice },
  { label: 'Textiles & Garments', bg: '#FCE7F3', icon: Shirt },
  { label: 'Grains & Wholesale', bg: '#EDE9FE', icon: Wheat },
    { label: 'Hardware & Paint', bg: '#EDE9FE', icon: Wrench },
  { label: 'Bakery & Sweets', bg: '#FFEDD5', icon: CakeSlice },
  { label: 'Textiles & Garments', bg: '#FCE7F3', icon: Shirt },
  { label: 'Grains & Wholesale', bg: '#EDE9FE', icon: Wheat },
    { label: 'Hardware & Paint', bg: '#EDE9FE', icon: Wrench },
  { label: 'Bakery & Sweets', bg: '#FFEDD5', icon: CakeSlice },
  { label: 'Textiles & Garments', bg: '#FCE7F3', icon: Shirt },
  { label: 'Grains & Wholesale', bg: '#EDE9FE', icon: Wheat },
]

const ROW_3 = [
  { label: 'Tea & Snacks', bg: '#F3F4F6', icon: Coffee },
  { label: 'Stationery & Books', bg: '#EDE9FE', icon: BookOpen },
  { label: 'Agri & Fertilizers', bg: '#FCE7F3', icon: Sprout },
  { label: 'General Stores', bg: '#FFEDD5', icon: Store },
    { label: 'Tea & Snacks', bg: '#F3F4F6', icon: Coffee },
  { label: 'Stationery & Books', bg: '#EDE9FE', icon: BookOpen },
  { label: 'Agri & Fertilizers', bg: '#FCE7F3', icon: Sprout },
  { label: 'General Stores', bg: '#FFEDD5', icon: Store },
   { label: 'Stationery & Books', bg: '#EDE9FE', icon: BookOpen },
  { label: 'Agri & Fertilizers', bg: '#FCE7F3', icon: Sprout },
  { label: 'General Stores', bg: '#FFEDD5', icon: Store },
    { label: 'Tea & Snacks', bg: '#F3F4F6', icon: Coffee },
  { label: 'Stationery & Books', bg: '#EDE9FE', icon: BookOpen },
  { label: 'Agri & Fertilizers', bg: '#FCE7F3', icon: Sprout },
  { label: 'General Stores', bg: '#FFEDD5', icon: Store },
]

function ShopPill({ item }) {
  const Icon = item.icon
  return (
    <div className="shop-pill">
      <span className="shop-pill-icon" style={{ background: item.bg }}>
        <Icon size={22} strokeWidth={1.8} />
      </span>
      <span>{item.label}</span>
    </div>
  )
}

function MarqueeRow({ items, direction = 'left', shapes }) {
  const renderGroup = (suffix) => (
    <div className="marquee-group" key={suffix}>
      <ShopPill item={items[0]} />
      <span className={shapes[0].cls} style={{ background: shapes[0].color }} />
      <ShopPill item={items[1]} />
      <span className={shapes[1].cls} style={{ background: shapes[1].color }} />
      <ShopPill item={items[2]} />
      <span className={shapes[2].cls} style={{ background: shapes[2].color }} />
      <ShopPill item={items[3]} />
      <span className={shapes[3].cls} style={{ background: shapes[3].color }} />
    </div>
  )

  return (
    <div className={`marquee-track ${direction === 'left' ? 'marquee-left' : 'marquee-right'}`}>
      {renderGroup('a')}
      {renderGroup('b')}
    </div>
  )
}

export default function ShopTypesSection() {
  const [ref, visible] = useScrollReveal()

  return (
    <section
      className={`convenience-section reveal ${visible ? 'is-visible' : ''}`}
      ref={ref}
    >
      <div className="container">
        <div className="float-slow" style={{ display: 'flex', justifyContent: 'center' }}>
          <svg width="110" height="72" viewBox="0 0 110 72" fill="none">
            <path d="M22 64L34 12H78L90 64H22Z" fill="#CCFBF1" />
            <path d="M38 26H68M36 38H64M34 50H72" stroke="#1F2937" strokeWidth="2.5" strokeLinecap="round" />
            <ellipse cx="76" cy="36" rx="8" ry="26" fill="#D97706" stroke="#78350F" strokeWidth="2" />
          </svg>
        </div>

        <h2 className="convenience-heading">
          Convenience
          <br />
          at every shop counter
        </h2>
      </div>

      <div className="marquee-wrapper">
        <MarqueeRow
          items={ROW_1}
          direction="left"
          shapes={[
            { cls: 'geo-dot', color: '#C4B5FD' },
            { cls: 'geo-half', color: '#F9A8D4' },
            { cls: 'geo-dot', color: '#5EEAD4' },
            { cls: 'geo-dot', color: '#C4B5FD' },
          ]}
        />
        <MarqueeRow
          items={ROW_2}
          direction="right"
          shapes={[
            { cls: 'geo-half', color: '#F9A8D4' },
            { cls: 'geo-dot', color: '#C4B5FD' },
            { cls: 'geo-diamond', color: '#F9A8D4' },
            { cls: 'geo-dot', color: '#FDE68A' },
          ]}
        />
        <MarqueeRow
          items={ROW_3}
          direction="left"
          shapes={[
            { cls: 'geo-dot', color: '#C4B5FD' },
            { cls: 'geo-dot', color: '#5EEAD4' },
            { cls: 'geo-half', color: '#FDE68A' },
            { cls: 'geo-dot', color: '#F9A8D4' },
          ]}
        />
      </div>

    </section>
  )
}
