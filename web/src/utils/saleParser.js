const DEVANAGARI_DIGITS = {
  '०': '0',
  '१': '1',
  '२': '2',
  '३': '3',
  '४': '4',
  '५': '5',
  '६': '6',
  '७': '7',
  '८': '8',
  '९': '9',
}

const NUMBER_WORDS = {
  // English
  zero: 0,
  one: 1,
  two: 2,
  three: 3,
  four: 4,
  five: 5,
  six: 6,
  seven: 7,
  eight: 8,
  nine: 9,
  ten: 10,
  twenty: 20,
  thirty: 30,
  forty: 40,
  fifty: 50,
  sixty: 60,
  seventy: 70,
  eighty: 80,
  ninety: 90,
  hundred: 100,
  half: 0.5,
  quarter: 0.25,
  // Marathi & Hindi
  एक: 1,
  दोन: 2,
  दो: 2,
  तीन: 3,
  चार: 4,
  पाच: 5,
  पाँच: 5,
  सहा: 6,
  छह: 6,
  सात: 7,
  आठ: 8,
  नऊ: 9,
  नौ: 9,
  दहा: 10,
  दस: 10,
  वीस: 20,
  बीस: 20,
  तीस: 30,
  चाळीस: 40,
  चालीस: 40,
  पन्नास: 50,
  पचास: 50,
  साठ: 60,
  सत्तर: 70,
  ऐंशी: 80,
  अस्सी: 80,
  नव्वद: 90,
  नब्बे: 90,
  शंभर: 100,
  सौ: 100,
  अर्धा: 0.5,
  आधा: 0.5,
  पाव: 0.25,
  सवा: 1.25,
  दीड: 1.5,
  डेढ: 1.5,
  अडीच: 2.5,
  ढाई: 2.5,
}

function normalizeText(raw) {
  let out = raw.replace(/[०-९]/g, (ch) => DEVANAGARI_DIGITS[ch] ?? ch)
  // Replace standalone number words with numeric equivalents
  const tokens = out.split(/\s+/)
  const mapped = tokens.map((tok) => {
    const clean = tok.toLowerCase().replace(/[.,!?।]/g, '')
    if (Object.prototype.hasOwnProperty.call(NUMBER_WORDS, clean)) {
      return String(NUMBER_WORDS[clean])
    }
    return tok
  })
  return mapped.join(' ')
}

const UNIT_PATTERN =
  '(kg|kilo|kgs|kilogram|kilograms|किलो|g|gm|gms|gram|grams|ग्रॅम|ग्राम|l|ltr|litre|litres|liter|liters|लिटर|लीटर|ml|pcs|pc|piece|pieces|pkt|packet|packets|नग|बोतल|bottle)'

const PRICE_WORDS = '(?:₹|rs\\.?|rupees|रुपये|रुपया|रु\\.?|/-)?'

function canonicalUnit(u) {
  const lower = (u || '').toLowerCase()
  if (/^(kg|kilo|kgs|kilogram|kilograms|किलो)$/.test(lower)) return 'kg'
  if (/^(g|gm|gms|gram|grams|ग्रॅम|ग्राम)$/.test(lower)) return 'g'
  if (/^(l|ltr|litre|litres|liter|liters|लिटर|लीटर)$/.test(lower)) return 'L'
  if (/^(ml)$/.test(lower)) return 'ml'
  if (/^(pkt|packet|packets)$/.test(lower)) return 'pkt'
  return 'pcs'
}

/**
 * Parses arbitrary Marathi, Hindi, or English spoken/typed sale text
 * into structured receipt line items with weights, rates, and amounts.
 */
export function parseSaleText(rawText) {
  if (!rawText || !rawText.trim()) return []

  const normalized = normalizeText(rawText)
  // Split into clauses by commas, Hindi/Marathi "आणि"/"और", "and", newlines, or "।"
  const clauses = normalized
    .split(/(?:,|\n|।|\band\b|आणि|और|तथा)/i)
    .map((c) => c.trim())
    .filter(Boolean)

  const items = []

  for (const clause of clauses) {
    // Extract quantity + unit if present
    const qtyRegex = new RegExp(`(\\d+(?:\\.\\d+)?)\\s*${UNIT_PATTERN}\\b`, 'i')
    const qtyMatch = clause.match(qtyRegex)

    let qtyNum = 1
    let unit = 'pcs'
    let qtyLabel = '1 pc'

    if (qtyMatch) {
      qtyNum = parseFloat(qtyMatch[1])
      unit = canonicalUnit(qtyMatch[2])
      qtyLabel = `${qtyNum} ${unit}`
    }

    // Extract all numbers in the clause to determine price
    const allNumbers = [...clause.matchAll(/\d+(?:\.\d+)?/g)].map((m) =>
      parseFloat(m[0])
    )

    // Remove the quantity number from candidate price numbers
    const priceCandidates = [...allNumbers]
    if (qtyMatch) {
      const idx = priceCandidates.indexOf(qtyNum)
      if (idx !== -1) priceCandidates.splice(idx, 1)
    }

    // Check if per-unit price ("किलो", "per", "@", "/") or total price
    const isPerUnit = /(@|\/|per\s|रुपये\s*(?:किलो|लिटर|लीटर)|rupees\s*(?:per|a)\s*(?:kg|kilo|l|litre))/i.test(
      clause
    )

    let amount = 0
    let rateLabel = ''

    if (priceCandidates.length > 0) {
      // Combine "100 45" (from एकशे पंचेचाळीस / एक सौ पैंतालीस) if two numbers > 10 appear
      let rawPrice = priceCandidates[priceCandidates.length - 1]
      if (priceCandidates.length >= 2 && priceCandidates[0] === 100 && priceCandidates[1] < 100) {
        rawPrice = 100 + priceCandidates[1]
      }

      if (isPerUnit && (unit === 'kg' || unit === 'L' || unit === 'pcs' || unit === 'pkt')) {
        amount = Math.round(rawPrice * qtyNum)
        rateLabel = `₹${rawPrice}/${unit}`
      } else {
        amount = Math.round(rawPrice)
        rateLabel = `₹${amount}`
      }
    } else {
      // Fallback sensible estimate if no price spoken
      amount = Math.round(qtyNum * 50)
      rateLabel = `₹50/${unit}`
    }

    // Extract item name by stripping numbers, units, and price keywords
    let itemName = clause
      .replace(new RegExp(`\\d+(?:\\.\\d+)?\\s*${UNIT_PATTERN}?`, 'gi'), ' ')
      .replace(new RegExp(PRICE_WORDS, 'gi'), ' ')
      .replace(/(?:@|\/-|per|for|of|in|at|एकशे|सौ|रुपये|रुपया|रु|rs)/gi, ' ')
      .replace(/\s+/g, ' ')
      .trim()

    if (!itemName) {
      itemName = `Item #${items.length + 1}`
    } else {
      itemName = itemName.charAt(0).toUpperCase() + itemName.slice(1)
    }

    items.push({
      name: itemName,
      qty: qtyLabel,
      rate: rateLabel,
      amount,
    })
  }

  return items
}
