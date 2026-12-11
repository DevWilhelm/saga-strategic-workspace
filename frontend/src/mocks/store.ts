import type { Account, AccountNote, BusinessLineSummary, Tier, DealSide, AccountStatus, AccountStage } from '../types/account';
import type { Category, SubCategory, Service } from '../types/lookup';
import type { User } from '../types/user';
import type { Contact, FollowUp, ContactStage } from '../types/contact';
import { ROLE_PRESET_PERMISSIONS } from '../constants/users';
import type { BusinessLine as BusinessLineEntity } from '../features/business-lines/types';

// ==========================================
// 1. LOOKUP DATA
// ==========================================

// Who the company is. SAGASIA's site names MNCs and leading conglomerates as clients,
// and investors through capital raising. Not on the site as a list, so to be confirmed.
export const MOCK_CATEGORIES: Category[] = [
  { id: 'cat-conglomerate', name: 'Regional Conglomerate' },
  { id: 'cat-mnc', name: 'Multinational Corporation' },
  { id: 'cat-investor', name: 'Investor' },
  { id: 'cat-growth', name: 'Growth Company' },
];

export const MOCK_SUB_CATEGORIES: SubCategory[] = [
  { id: 'sub-listed', categoryId: 'cat-conglomerate', name: 'Listed group' },
  { id: 'sub-family-group', categoryId: 'cat-conglomerate', name: 'Family-owned group' },
  { id: 'sub-state-group', categoryId: 'cat-conglomerate', name: 'State-linked group' },
  { id: 'sub-regional-hq', categoryId: 'cat-mnc', name: 'Regional headquarters' },
  { id: 'sub-country-office', categoryId: 'cat-mnc', name: 'Country subsidiary' },
  { id: 'sub-pe-fund', categoryId: 'cat-investor', name: 'Private equity fund' },
  { id: 'sub-family-office', categoryId: 'cat-investor', name: 'Family office' },
  { id: 'sub-mid-market', categoryId: 'cat-growth', name: 'Mid-market company' },
  { id: 'sub-venture-backed', categoryId: 'cat-growth', name: 'Venture-backed company' },
];

// Shown as "Industries": the industries on sagasiaconsulting.com. The first six are
// its Key Industries; the other four are also offered on its Contact form.
export const MOCK_SERVICES: Service[] = [
  { id: 'srv-healthcare', name: 'Healthcare & Life Sciences', description: 'Providers, pharma, medtech and life sciences.' },
  { id: 'srv-consumer', name: 'Consumer & Retail', description: 'Consumer brands, retail and distribution.' },
  { id: 'srv-energy', name: 'Energy & Renewables', description: 'Power, renewables and the energy transition.' },
  { id: 'srv-automotive', name: 'Automotive & Mobility', description: 'Vehicle makers, suppliers and EV ecosystems.' },
  { id: 'srv-industrials', name: 'Industrials & Manufacturing', description: 'Factories, engineering and industrial groups.' },
  { id: 'srv-tmt', name: 'Technology, Media & Telecommunications', description: 'Technology, media and telecoms companies.' },
  { id: 'srv-logistics', name: 'Logistics & Transportation', description: 'Freight, shipping and transport operators.' },
  { id: 'srv-financial', name: 'Financial Services & Investment', description: 'Investors, asset managers and financial institutions.' },
  { id: 'srv-infrastructure', name: 'Infrastructure & Utilities', description: 'Utilities, roads, ports and public infrastructure.' },
  { id: 'srv-resources', name: 'Natural Resources & Materials', description: 'Mining, materials and natural resources.' },
];

/**
 * Seed Users with roles, initials codes, and granular permissions.
 * Passwords exist exclusively in request DTOs and are simulated in an internal map.
 */
export const MOCK_USERS: User[] = [
  {
    id: 'usr-super',
    name: 'Alex Mercer',
    code: 'AM',
    username: 'alex.mercer',
    role: 'SUPER_ADMIN',
    status: 'ACTIVE',
    email: 'alex.mercer@crm.saga.com',
    phone: '+66 80 123 4567',
    photoUrl: null,
    managerId: null,
    managerName: null,
    permissions: [...ROLE_PRESET_PERMISSIONS.SUPER_ADMIN],
    createdDate: '2026-05-01',
    updatedDate: '2026-10-18',
  },
  {
    id: 'usr-ploy',
    name: 'Ploy S.',
    code: 'PS',
    username: 'ploy.s',
    role: 'ADMIN',
    status: 'ACTIVE',
    email: 'ploy.s@saga-consulting.com',
    phone: '+66 81 234 5678',
    photoUrl: null,
    managerId: null,
    managerName: null,
    permissions: [...ROLE_PRESET_PERMISSIONS.ADMIN],
    createdDate: '2026-06-01',
    updatedDate: '2026-10-14',
  },
  {
    id: 'usr-1',
    name: 'Danai K.',
    code: 'DK',
    username: 'danai.k',
    role: 'MEMBER',
    status: 'ACTIVE',
    email: 'danai.k@saga-consulting.com',
    phone: '+66 82 345 6789',
    photoUrl: null,
    managerId: 'usr-ploy',
    managerName: 'Ploy S.',
    permissions: [...ROLE_PRESET_PERMISSIONS.MEMBER],
    createdDate: '2026-06-01',
    updatedDate: '2026-10-12',
  },
  {
    id: 'usr-2',
    name: 'Michael Chang',
    code: 'MC',
    username: 'michael.c',
    role: 'MEMBER',
    status: 'ACTIVE',
    email: 'michael.c@saga-consulting.com',
    phone: '+66 83 456 7890',
    photoUrl: null,
    managerId: 'usr-ploy',
    managerName: 'Ploy S.',
    permissions: [...ROLE_PRESET_PERMISSIONS.MEMBER],
    createdDate: '2026-06-01',
    updatedDate: '2026-10-11',
  },
  {
    id: 'usr-3',
    name: 'Elena Rostova',
    code: 'ER',
    username: 'elena.r',
    role: 'MEMBER',
    status: 'ACTIVE',
    email: 'elena.r@saga-consulting.com',
    phone: '+66 84 567 8901',
    photoUrl: null,
    managerId: 'usr-ploy',
    managerName: 'Ploy S.',
    permissions: [...ROLE_PRESET_PERMISSIONS.MEMBER],
    createdDate: '2026-06-01',
    updatedDate: '2026-10-09',
  },
  {
    id: 'usr-4',
    name: 'David Adeleke',
    code: 'DA',
    username: 'david.a',
    role: 'MEMBER',
    status: 'ACTIVE',
    email: 'david.a@saga-consulting.com',
    phone: null,
    photoUrl: null,
    managerId: 'usr-ploy',
    managerName: 'Ploy S.',
    permissions: [...ROLE_PRESET_PERMISSIONS.MEMBER],
    createdDate: '2026-06-01',
    updatedDate: '2026-10-05',
  },
  {
    // Leave only (SPEC.md, section 10): shows the leave-only experience in mock mode. Owns no CRM records.
    id: 'usr-5',
    name: 'Pim Wongsa',
    code: 'PW',
    username: 'pim.w',
    crmAccess: false,
    role: 'MEMBER',
    status: 'ACTIVE',
    email: 'pim.w@example.com',
    phone: null,
    photoUrl: null,
    managerId: 'usr-ploy',
    managerName: 'Ploy S.',
    permissions: [...ROLE_PRESET_PERMISSIONS.MEMBER],
    createdDate: '2026-12-10',
    updatedDate: '2026-12-10',
  },
  {
    id: 'usr-inactive',
    name: 'Alex Thorne',
    code: 'AT',
    username: 'alex.t',
    role: 'MEMBER',
    status: 'INACTIVE',
    email: 'alex.t@saga-consulting.com',
    phone: null,
    photoUrl: null,
    managerId: 'usr-ploy',
    managerName: 'Ploy S.',
    permissions: [...ROLE_PRESET_PERMISSIONS.MEMBER],
    createdDate: '2026-05-15',
    updatedDate: '2026-09-30',
  },
];

// SAGASIA's six markets (sagasiaconsulting.com).
export const MOCK_COUNTRIES: string[] = ['Hong Kong', 'Thailand', 'Vietnam', 'Indonesia', 'Myanmar', 'South Korea'];

export const MOCK_DEPARTMENTS: string[] = [
  'Executive Office',
  'Corporate Strategy & M&A',
  'Operations',
  'Regulatory Affairs & Compliance',
  'Corporate Development',
  'Finance & Accounting',
  'Procurement & Supply Chain',
  'Research & Development',
  'Commercial & Sales',
  'Quality Assurance & Safety',
  'Government Relations',
  'Business Development',
];

// Shown as "Services": the service categories on sagasiaconsulting.com/services.
export const MOCK_BUSINESS_LINES: BusinessLineEntity[] = [
  {
    id: 'bl-strategy',
    name: 'Strategy & Growth',
    description: 'Growth strategy, opportunity prioritisation and market planning.',
    status: 'ACTIVE',
    hasDealSide: false,
    createdBy: 'usr-super',
    createdDate: '2026-05-01',
    updatedBy: 'usr-super',
    updatedDate: '2026-10-18',
  },
  {
    id: 'bl-financial-ma',
    name: 'Financial / M&A',
    description: 'Strategic transactions and capital raising, from start to close.',
    status: 'ACTIVE',
    hasDealSide: true,
    usesFaPipeline: true,
    createdBy: 'usr-super',
    createdDate: '2026-05-01',
    updatedBy: 'usr-super',
    updatedDate: '2026-10-18',
  },
  {
    id: 'bl-digital',
    name: 'Digital Transformation',
    description: 'Digital business models, operations and customer experience.',
    status: 'ACTIVE',
    hasDealSide: false,
    createdBy: 'usr-super',
    createdDate: '2026-05-01',
    updatedBy: 'usr-super',
    updatedDate: '2026-10-18',
  },
  {
    id: 'bl-operations',
    name: 'Operational Transformation',
    description: 'Efficient, resilient and scalable operations.',
    status: 'ACTIVE',
    hasDealSide: false,
    createdBy: 'usr-super',
    createdDate: '2026-05-01',
    updatedBy: 'usr-super',
    updatedDate: '2026-10-18',
  },
  {
    id: 'bl-customized',
    name: 'Customized Services',
    description: 'Competitive, regulatory and market intelligence for high-stakes situations.',
    status: 'ACTIVE',
    hasDealSide: false,
    createdBy: 'usr-super',
    createdDate: '2026-05-01',
    updatedBy: 'usr-super',
    updatedDate: '2026-10-18',
  },
];

export const MOCK_TIERS: Tier[] = ['TIER_1', 'TIER_2', 'TIER_3'];
export const MOCK_DEAL_SIDES: DealSide[] = ['BUY_SIDE', 'SELL_SIDE'];
export const MOCK_STATUSES: AccountStatus[] = ['ACTIVE', 'INACTIVE'];

// Safe date helpers
const formatDate = (date: Date): string => {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
};

const getRelativeDateStr = (daysOffset: number): string => {
  const d = new Date();
  d.setDate(d.getDate() + daysOffset);
  return formatDate(d);
};

// ==========================================
// 2. SEED ACCOUNTS (134 ACCOUNTS)
// ==========================================

// Built around SAGASIA's site: its six markets, its industries and its services.
// Every company and person here is invented for testing, with example.com addresses.

const COMPANY_PREFIXES: Record<string, string[]> = {
  'Hong Kong': ['Victoria Harbour', 'Kowloon Bay', 'Lantau', 'Sai Kung', 'Repulse Bay', 'Tsing Yi', 'Stanley Bay', 'Lamma'],
  Thailand: ['Lanna', 'Chiang Rai', 'Andaman', 'Isan', 'Rattana', 'Ayodhya', 'Srinakarin', 'Khao Yai'],
  Vietnam: ['Saigon Pearl', 'Red River', 'Ha Long', 'Perfume River', 'Da Nang', 'Lotus Viet', 'Truong Son', 'Hoan Kiem'],
  Indonesia: ['Nusantara', 'Merapi', 'Borneo', 'Sunda', 'Java Raya', 'Komodo', 'Surya Timur', 'Bali Selatan'],
  Myanmar: ['Irrawaddy', 'Shwe Pyi', 'Yangon River', 'Mandalay', 'Inle', 'Bagan', 'Golden Land', 'Sittwe'],
  'South Korea': ['Hangang', 'Hanbit', 'Busan Harbor', 'Jeju', 'Seoul Forest', 'Daegu', 'Incheon Bay', 'Namsan'],
};

const COMPANY_SUFFIXES: Record<string, string[]> = {
  'srv-healthcare': ['Medical Group', 'Life Sciences', 'Hospitals', 'Biopharma', 'MedTech', 'Clinics'],
  'srv-consumer': ['Retail Group', 'Consumer Brands', 'Foods', 'Beverages', 'Home & Living'],
  'srv-energy': ['Renewables', 'Solar Power', 'Energy Holdings', 'Wind Power', 'Green Energy'],
  'srv-automotive': ['Motors', 'Auto Components', 'EV Mobility', 'Mobility Group'],
  'srv-industrials': ['Manufacturing', 'Industrial Group', 'Precision Works', 'Engineering'],
  'srv-tmt': ['Telecom', 'Digital Media', 'Cloud Systems', 'Technologies Group'],
  'srv-logistics': ['Logistics', 'Freight', 'Shipping Lines', 'Transport Group'],
  'srv-financial': ['Capital Partners', 'Asset Management', 'Ventures', 'Family Office'],
  'srv-infrastructure': ['Infrastructure', 'Water Utilities', 'Power Grid', 'Toll Roads'],
  'srv-resources': ['Mining', 'Minerals', 'Materials Group', 'Timber'],
};

// What each service helps with, from its page on the site.
const SERVICE_FOCUS: Record<string, string> = {
  'bl-strategy': 'growth strategy and market opportunity assessment',
  'bl-financial-ma': 'target screening, deal structuring and capital raising',
  'bl-digital': 'digital roadmaps, data and automation',
  'bl-operations': 'cost reduction and supply chain improvement',
  'bl-customized': 'competitive intelligence and regulatory review',
};

const lineSummary = (id: string): BusinessLineSummary => {
  const line = MOCK_BUSINESS_LINES.find((b) => b.id === id) ?? MOCK_BUSINESS_LINES[0];
  return { id: line.id, name: line.name, hasDealSide: line.hasDealSide };
};

const slug = (text: string) => text.toLowerCase().replace(/[^a-z0-9]/g, '');

const curatedAccount = (
  id: string,
  name: string,
  country: string,
  serviceId: string,
  businessLineId: string,
  categoryId: string,
  subCategoryId: string,
  tier: Tier,
  ownerId: string,
  dealSide: DealSide | null,
  note: string,
  updatedDate: string
): Account => ({
  id,
  name,
  stage: 'PRELIMINARY', // set from its contacts below
  businessLineId,
  businessLine: lineSummary(businessLineId),
  country,
  websiteUrl: `https://${slug(name)}.example.com`,
  categoryId,
  subCategoryId,
  tier,
  ownerId,
  status: 'ACTIVE',
  dealSide,
  serviceId,
  sourceRef: `${country} partner referral`,
  note,
  createdBy: ownerId,
  createdDate: '2026-08-15',
  updatedBy: ownerId,
  updatedDate,
});

// Accounts the sample pipeline deals and notes are written around.
export const INITIAL_ACCOUNTS: Account[] = [
  curatedAccount('acc-001', 'Siam Care', 'Thailand', 'srv-healthcare', 'bl-financial-ma', 'cat-conglomerate', 'sub-listed', 'TIER_1', 'usr-ploy', 'BUY_SIDE', 'Private hospital group in Thailand looking at acquisitions in Chiang Mai and Phuket.', '2026-10-14'),
  curatedAccount('acc-002', 'Hangang Biopharma', 'South Korea', 'srv-healthcare', 'bl-financial-ma', 'cat-growth', 'sub-venture-backed', 'TIER_1', 'usr-1', 'SELL_SIDE', 'Korean biopharma company preparing a Series B and a sale of its generics unit.', '2026-10-12'),
  curatedAccount('acc-003', 'Victoria Harbour Capital', 'Hong Kong', 'srv-financial', 'bl-strategy', 'cat-investor', 'sub-pe-fund', 'TIER_2', 'usr-2', null, 'Hong Kong private equity fund setting its Southeast Asia investment strategy.', '2026-10-11'),
  curatedAccount('acc-004', 'Saigon Pearl Foods', 'Vietnam', 'srv-consumer', 'bl-financial-ma', 'cat-conglomerate', 'sub-family-group', 'TIER_2', 'usr-3', 'SELL_SIDE', 'Family-owned Vietnamese food group raising growth capital for regional expansion.', '2026-10-09'),
  curatedAccount('acc-005', 'Nusantara Solar Power', 'Indonesia', 'srv-energy', 'bl-financial-ma', 'cat-growth', 'sub-mid-market', 'TIER_3', 'usr-4', 'BUY_SIDE', 'Indonesian solar developer financing a new plant in East Java.', '2026-10-08'),
  curatedAccount('acc-006', 'Hanbit Motors', 'South Korea', 'srv-automotive', 'bl-financial-ma', 'cat-mnc', 'sub-regional-hq', 'TIER_1', 'usr-1', 'SELL_SIDE', 'Korean vehicle maker selling a components division to focus on EVs.', '2026-11-01'),
  curatedAccount('acc-007', 'Irrawaddy Logistics', 'Myanmar', 'srv-logistics', 'bl-financial-ma', 'cat-conglomerate', 'sub-family-group', 'TIER_1', 'usr-2', 'SELL_SIDE', 'Myanmar freight and warehousing group reviewing the sale of some assets.', '2026-10-30'),
  curatedAccount('acc-008', 'Lanna Precision Works', 'Thailand', 'srv-industrials', 'bl-financial-ma', 'cat-mnc', 'sub-country-office', 'TIER_1', 'usr-3', 'BUY_SIDE', 'Thai precision parts maker looking to expand across ASEAN.', '2026-10-28'),
  curatedAccount('acc-009', 'Kowloon Bay Telecom', 'Hong Kong', 'srv-tmt', 'bl-financial-ma', 'cat-mnc', 'sub-regional-hq', 'TIER_1', 'usr-4', 'SELL_SIDE', 'Hong Kong telecoms operator searching for a Vietnamese partner.', '2026-10-26'),
];

// The rest, spread across the markets, industries and services.
(() => {
  const ownerIds = ['usr-1', 'usr-2', 'usr-3', 'usr-4', 'usr-ploy'];
  const activeLines = MOCK_BUSINESS_LINES.filter((b) => b.status === 'ACTIVE');
  const financialLine = MOCK_BUSINESS_LINES.find((b) => b.usesFaPipeline) ?? activeLines[0];
  // The six Key Industries appear twice as often as the others, and investors twice too.
  const key = ['srv-healthcare', 'srv-consumer', 'srv-energy', 'srv-automotive', 'srv-industrials', 'srv-tmt'];
  const industryCycle = [...key, ...key, 'srv-financial', 'srv-financial', 'srv-logistics', 'srv-infrastructure', 'srv-resources'];
  const usedNames = new Set(INITIAL_ACCOUNTS.map((a) => a.name));

  // Distribution target: 27 Tier 1, 36 Tier 2, 71 Tier 3 (matching dashboard chart)
  let t1Needed = 21;
  let t2Needed = 34;

  for (let i = 0; i < 125; i++) {
    const idNum = i + 10;
    const country = MOCK_COUNTRIES[i % MOCK_COUNTRIES.length];
    const serviceId = industryCycle[i % industryCycle.length];
    const prefixes = COMPANY_PREFIXES[country];
    const suffixes = COMPANY_SUFFIXES[serviceId];
    let attempt = 0;
    let name: string;
    do {
      name = `${prefixes[(Math.floor(i / 6) + attempt) % prefixes.length]} ${suffixes[(Math.floor(i / 17) + attempt) % suffixes.length]}`;
      attempt += 1;
    } while (usedNames.has(name));
    usedNames.add(name);

    let tier: Tier = 'TIER_3';
    if (t1Needed > 0) {
      tier = 'TIER_1';
      t1Needed--;
    } else if (t2Needed > 0) {
      tier = 'TIER_2';
      t2Needed--;
    }

    const isInvestor = serviceId === 'srv-financial';
    const categoryId = isInvestor ? 'cat-investor' : /group|holdings/i.test(name) ? 'cat-conglomerate' : Math.floor(i / 3) % 2 === 0 ? 'cat-mnc' : 'cat-growth';
    const catSubs = MOCK_SUB_CATEGORIES.filter((sub) => sub.categoryId === categoryId);
    const subCat = catSubs[i % catSubs.length];
    const ownerId = ownerIds[i % ownerIds.length];
    // The step sizes differ so markets, owners, services and stages mix in the lists.
    const lineEntity = isInvestor ? financialLine : activeLines[(i + Math.floor(i / 5)) % activeLines.length];
    // Rule: If business line has hasDealSide, dealSide is required (BUY_SIDE / SELL_SIDE). If false, must be null.
    const dealSide: DealSide | null = lineEntity.hasDealSide ? (isInvestor || i % 2 === 0 ? 'BUY_SIDE' : 'SELL_SIDE') : null;
    const status: AccountStatus = i % 13 === 7 ? 'INACTIVE' : 'ACTIVE';
    const stage: AccountStage = i % 7 === 0 || i % 7 === 3 ? 'INTERVIEWED' : 'PRELIMINARY';

    const daysAgo = (i % 29) + 1;
    const updatedDate = getRelativeDateStr(-daysAgo);
    const createdDate = getRelativeDateStr(-daysAgo - 45);

    INITIAL_ACCOUNTS.push({
      id: `acc-${String(idNum).padStart(3, '0')}`,
      name,
      stage,
      businessLineId: lineEntity.id,
      businessLine: lineSummary(lineEntity.id),
      country,
      websiteUrl: `https://${slug(name)}.example.com`,
      categoryId,
      subCategoryId: subCat?.id ?? null,
      tier,
      ownerId,
      status,
      dealSide,
      serviceId,
      sourceRef: i % 2 === 0 ? `${country} direct outreach` : `${country} partner referral`,
      note: `Exploring ${SERVICE_FOCUS[lineEntity.id]} in ${country}.`,
      createdBy: ownerId,
      createdDate,
      updatedBy: ownerId,
      updatedDate,
    });
  }
})();

// ==========================================
// 3. SEED CONTACTS & FOLLOW-UPS
// ==========================================

const ownerFields = (ownerId: string) => {
  const owner = MOCK_USERS.find((u) => u.id === ownerId) ?? MOCK_USERS[0];
  return {
    ownerId: owner.id,
    ownerName: owner.name,
    ownerCode: owner.code,
    ownerManagerId: owner.managerId ?? null,
    createdBy: owner.id,
    createdByName: owner.name,
    updatedBy: owner.id,
    updatedByName: owner.name,
  };
};

const accountName = (id: string) => INITIAL_ACCOUNTS.find((a) => a.id === id)?.name ?? '';

// People the sample pipeline deals and follow-ups are written around.
const CURATED_CONTACTS = [
  { id: 'cnt-001', name: 'Dr. Somchai Prasert', companyId: 'acc-001', country: 'Thailand', email: 'somchai.p@siamcare.example.com', phoneNo: '+66 2 555 0101', targetRole: 'Chief Executive Officer', personaCategory: 'C-Suite', roleKeyword: 'Chief Executive', department: 'Executive Office', targetAngle: 'Hospital acquisitions in northern Thailand', nextStep: 'Finalize the acquisition target shortlist', note: 'Open to working with an adviser on acquisitions.', remark: 'Main decision-maker.', tier: 'TIER_1', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-07-10', ownerId: 'usr-ploy', isClosed: false, createdDate: '2026-06-15', updatedDate: '2026-10-18' },
  { id: 'cnt-002', name: 'Anong Kittisuk', companyId: 'acc-001', country: 'Thailand', email: 'anong.k@siamcare.example.com', phoneNo: '+66 2 555 0102', targetRole: 'Head of Corporate Development', personaCategory: 'M&A / Strategy', roleKeyword: 'Corporate Development', department: 'Corporate Strategy & M&A', targetAngle: 'Synergies from the target hospitals', nextStep: 'Review the updated synergy model', note: 'Leads the deal team.', remark: null, tier: 'TIER_1', relationshipStatus: 'WARM', stage: 'INTERVIEWED', interviewDate: '2026-07-12', ownerId: 'usr-ploy', isClosed: false, createdDate: '2026-06-16', updatedDate: '2026-10-14' },
  { id: 'cnt-003', name: 'Thanawat Ratanaporn', companyId: 'acc-001', country: 'Thailand', email: 'thanawat.r@siamcare.example.com', phoneNo: '+66 2 555 0103', targetRole: 'Chief Operating Officer', personaCategory: 'C-Suite', roleKeyword: 'Operations', department: 'Operations', targetAngle: 'Operational fit of the target clinics', nextStep: 'Arrange site visits with the operations leads', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'WARM', stage: 'INTERVIEWED', interviewDate: '2026-07-18', ownerId: 'usr-1', isClosed: false, createdDate: '2026-06-20', updatedDate: '2026-10-10' },
  { id: 'cnt-004', name: 'Dr. Kim Min-jun', companyId: 'acc-002', country: 'South Korea', email: 'minjun.k@hangangbio.example.com', phoneNo: '+82 2 555 0104', targetRole: 'Chief Executive Officer', personaCategory: 'C-Suite', roleKeyword: 'Chief Executive', department: 'Executive Office', targetAngle: 'Series B and investor engagement', nextStep: 'Agree the investor list', note: 'Founder and main decision-maker.', remark: null, tier: 'TIER_1', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-08-02', ownerId: 'usr-1', isClosed: false, createdDate: '2026-07-01', updatedDate: '2026-10-12' },
  { id: 'cnt-005', name: 'Park Ji-woo', companyId: 'acc-002', country: 'South Korea', email: 'jiwoo.p@hangangbio.example.com', phoneNo: '+82 2 555 0105', targetRole: 'VP Strategy', personaCategory: 'M&A / Strategy', roleKeyword: 'Strategy', department: 'Corporate Strategy & M&A', targetAngle: 'Sale of the generics unit', nextStep: 'Confirm attendees for the partner pitch', note: null, remark: null, tier: 'TIER_1', relationshipStatus: 'WARM', stage: 'INTERVIEWED', interviewDate: '2026-08-05', ownerId: 'usr-1', isClosed: false, createdDate: '2026-07-05', updatedDate: '2026-10-15' },
  { id: 'cnt-006', name: 'Wing-Kei Chan', companyId: 'acc-003', country: 'Hong Kong', email: 'wingkei.c@victoriaharbour.example.com', phoneNo: '+852 5550 0106', targetRole: 'Managing Partner', personaCategory: 'C-Suite', roleKeyword: 'Managing Partner', department: 'Executive Office', targetAngle: 'Southeast Asia investment strategy', nextStep: 'Hold the strategy alignment call', note: 'Wants a long-list of targets by quarter end.', remark: null, tier: 'TIER_2', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-08-12', ownerId: 'usr-2', isClosed: false, createdDate: '2026-07-10', updatedDate: '2026-10-16' },
  { id: 'cnt-007', name: 'Nguyen Thi Lan', companyId: 'acc-004', country: 'Vietnam', email: 'lan.n@saigonpearl.example.com', phoneNo: '+84 28 5550 0107', targetRole: 'Chief Executive Officer', personaCategory: 'C-Suite', roleKeyword: 'Chief Executive', department: 'Executive Office', targetAngle: 'Growth funding for regional expansion', nextStep: 'Share market sizing and demand data', note: 'Second-generation family owner.', remark: null, tier: 'TIER_2', relationshipStatus: 'WARM', stage: 'INTERVIEWED', interviewDate: '2026-08-15', ownerId: 'usr-3', isClosed: false, createdDate: '2026-07-20', updatedDate: '2026-10-14' },
  { id: 'cnt-008', name: 'Budi Santoso', companyId: 'acc-005', country: 'Indonesia', email: 'budi.s@nusantarasolar.example.com', phoneNo: '+62 21 5550 0108', targetRole: 'Chief Financial Officer', personaCategory: 'C-Suite', roleKeyword: 'Finance', department: 'Finance & Accounting', targetAngle: 'Financing for the East Java plant', nextStep: 'Check progress with lenders', note: null, remark: null, tier: 'TIER_3', relationshipStatus: 'COLD', stage: 'INTERVIEWED', interviewDate: '2026-08-20', ownerId: 'usr-4', isClosed: false, createdDate: '2026-08-01', updatedDate: '2026-10-01' },
  { id: 'cnt-009', name: 'Siriporn Chavalit', companyId: 'acc-001', country: 'Thailand', email: 'siriporn.c@siamcare.example.com', phoneNo: '+66 2 555 0109', targetRole: 'Chief Financial Officer', personaCategory: 'C-Suite', roleKeyword: 'Finance', department: 'Finance & Accounting', targetAngle: 'Joint venture structure and funding', nextStep: 'Review the joint venture term sheet', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-08-25', ownerId: 'usr-ploy', isClosed: false, createdDate: '2026-08-05', updatedDate: '2026-10-11' },
  { id: 'cnt-010', name: 'Jung Hoon-seok', companyId: 'acc-006', country: 'South Korea', email: 'hoonseok.j@hanbitmotors.example.com', phoneNo: '+82 2 555 0110', targetRole: 'Head of Corporate Development', personaCategory: 'M&A / Strategy', roleKeyword: 'Corporate Development', department: 'Corporate Development', targetAngle: 'Sale of the components division', nextStep: 'Confirm the EV supplier forum', note: 'Running the division sale.', remark: null, tier: 'TIER_1', relationshipStatus: 'WARM', stage: 'INTERVIEWED', interviewDate: '2026-09-01', ownerId: 'usr-2', isClosed: false, createdDate: '2026-08-10', updatedDate: '2026-10-15' },
  { id: 'cnt-011', name: 'Mei-Yan Leung', companyId: 'acc-003', country: 'Hong Kong', email: 'meiyan.l@victoriaharbour.example.com', phoneNo: '+852 5550 0111', targetRole: 'Investment Director', personaCategory: 'M&A / Strategy', roleKeyword: 'Investment', department: 'Corporate Development', targetAngle: 'Deal terms and tax structure', nextStep: 'Request the audited tax schedules', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-09-05', ownerId: 'usr-3', isClosed: false, createdDate: '2026-08-12', updatedDate: '2026-10-16' },
  { id: 'cnt-012', name: 'Han So-yeon', companyId: 'acc-006', country: 'South Korea', email: 'soyeon.h@hanbitmotors.example.com', phoneNo: '+82 2 555 0112', targetRole: 'VP Strategy', personaCategory: 'M&A / Strategy', roleKeyword: 'Strategy', department: 'Corporate Strategy & M&A', targetAngle: 'Southeast Asia distribution', nextStep: 'Deliver the distributor network presentation', note: null, remark: null, tier: 'TIER_1', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-09-10', ownerId: 'usr-super', isClosed: false, createdDate: '2026-08-15', updatedDate: '2026-10-17' },
  { id: 'cnt-013', name: 'Aung Kyaw Moe', companyId: 'acc-007', country: 'Myanmar', email: 'aung.m@irrawaddylogistics.example.com', phoneNo: '+95 1 555 0113', targetRole: 'Chief Executive Officer', personaCategory: 'C-Suite', roleKeyword: 'Chief Executive', department: 'Executive Office', targetAngle: 'Options for the warehouse assets', nextStep: 'Review the warehouse automation findings', note: null, remark: null, tier: 'TIER_1', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-09-15', ownerId: 'usr-ploy', isClosed: false, createdDate: '2026-08-20', updatedDate: '2026-10-18' },
  { id: 'cnt-014', name: 'Narin Boonma', companyId: 'acc-008', country: 'Thailand', email: 'narin.b@lannaprecision.example.com', phoneNo: '+66 53 555 0114', targetRole: 'Director of Business Development', personaCategory: 'M&A / Strategy', roleKeyword: 'Business Development', department: 'Business Development', targetAngle: 'Expansion across ASEAN', nextStep: 'Schedule a second expansion discussion', note: null, remark: null, tier: 'TIER_1', relationshipStatus: 'HOT', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-1', isClosed: false, createdDate: '2026-08-22', updatedDate: '2026-10-15' },
  { id: 'cnt-015', name: 'Chi-Hung Wong', companyId: 'acc-009', country: 'Hong Kong', email: 'chihung.w@kowloonbaytelecom.example.com', phoneNo: '+852 5550 0115', targetRole: 'Chief Executive Officer', personaCategory: 'C-Suite', roleKeyword: 'Chief Executive', department: 'Executive Office', targetAngle: 'Finding a partner in Vietnam', nextStep: 'Review the licensing rules', note: null, remark: null, tier: 'TIER_1', relationshipStatus: 'WARM', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-super', isClosed: false, createdDate: '2026-08-25', updatedDate: '2026-10-16' },
  { id: 'cnt-016', name: 'Thandar Htun', companyId: 'acc-007', country: 'Myanmar', email: 'thandar.h@irrawaddylogistics.example.com', phoneNo: '+95 1 555 0116', targetRole: 'Chief Financial Officer', personaCategory: 'C-Suite', roleKeyword: 'Finance', department: 'Finance & Accounting', targetAngle: 'Sale of selected assets', nextStep: 'Set up an introductory call', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'COLD', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-ploy', isClosed: false, createdDate: '2026-09-01', updatedDate: '2026-09-28' },
  { id: 'cnt-017', name: 'Waraporn Rattanakul', companyId: 'acc-008', country: 'Thailand', email: 'waraporn.r@lannaprecision.example.com', phoneNo: '+66 53 555 0117', targetRole: 'Head of Procurement', personaCategory: 'Procurement', roleKeyword: 'Procurement', department: 'Procurement & Supply Chain', targetAngle: 'Sourcing for new plants', nextStep: 'Set up an introductory call', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'WARM', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-1', isClosed: false, createdDate: '2026-09-05', updatedDate: '2026-10-02' },
  { id: 'cnt-018', name: 'Dr. Arisara Thammada', companyId: 'acc-001', country: 'Thailand', email: 'arisara.t@siamcare.example.com', phoneNo: '+66 2 555 0118', targetRole: 'Head of Compliance', personaCategory: 'Board of Directors', roleKeyword: 'Compliance', department: 'Regulatory Affairs & Compliance', targetAngle: 'Regulatory review of the targets', nextStep: 'Check the quarterly audit dates', note: null, remark: null, tier: 'TIER_3', relationshipStatus: 'COLD', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-4', isClosed: false, createdDate: '2026-09-08', updatedDate: '2026-10-05' },
  { id: 'cnt-019', name: 'Lee Seo-yeon', companyId: 'acc-002', country: 'South Korea', email: 'seoyeon.l@hangangbio.example.com', phoneNo: '+82 2 555 0119', targetRole: 'Head of Government Relations', personaCategory: 'M&A / Strategy', roleKeyword: 'Government Relations', department: 'Government Relations', targetAngle: 'Drug pricing policy in Korea', nextStep: 'Send the policy brief', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'HOT', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-2', isClosed: false, createdDate: '2026-09-12', updatedDate: '2026-10-16' },
  { id: 'cnt-020', name: 'Tran Minh Hoang', companyId: 'acc-004', country: 'Vietnam', email: 'hoang.t@saigonpearl.example.com', phoneNo: '+84 28 5550 0120', targetRole: 'Director of Business Development', personaCategory: 'M&A / Strategy', roleKeyword: 'Business Development', department: 'Business Development', targetAngle: 'New retail channels', nextStep: 'Follow up after the retail expo', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'WARM', stage: 'INTERVIEWED', interviewDate: '2026-10-20', ownerId: 'usr-3', isClosed: false, createdDate: '2026-09-15', updatedDate: '2026-10-11' },
  { id: 'cnt-021', name: 'Piyaporn Srisuk', companyId: 'acc-001', country: 'Thailand', email: 'piyaporn.s@siamcare.example.com', phoneNo: '+66 2 555 0121', targetRole: 'Finance Director', personaCategory: 'M&A / Strategy', roleKeyword: 'Finance', department: 'Finance & Accounting', targetAngle: 'Funding the new hospital wing', nextStep: 'Review the revised payback schedule', note: null, remark: null, tier: 'TIER_1', relationshipStatus: 'HOT', stage: 'INTERVIEWED', interviewDate: '2026-10-22', ownerId: 'usr-ploy', isClosed: false, createdDate: '2026-09-18', updatedDate: '2026-10-18' },
  { id: 'cnt-022', name: 'Yuen-Ting Cheung', companyId: 'acc-009', country: 'Hong Kong', email: 'yuenting.c@kowloonbaytelecom.example.com', phoneNo: '+852 5550 0122', targetRole: 'VP Strategy', personaCategory: 'M&A / Strategy', roleKeyword: 'Strategy', department: 'Corporate Strategy & M&A', targetAngle: 'Partner screening in Vietnam', nextStep: 'Set up an introductory call', note: null, remark: null, tier: 'TIER_2', relationshipStatus: 'COLD', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-super', isClosed: false, createdDate: '2026-09-22', updatedDate: '2026-10-01' },
  { id: 'cnt-023', name: 'Zaw Min Oo', companyId: 'acc-007', country: 'Myanmar', email: 'zaw.o@irrawaddylogistics.example.com', phoneNo: '+95 1 555 0123', targetRole: 'Operations Director', personaCategory: 'C-Suite', roleKeyword: 'Operations', department: 'Operations', targetAngle: 'Warehouse operations', nextStep: 'No further action; has left the company', note: 'Left the company, so this contact is closed.', remark: null, tier: 'TIER_3', relationshipStatus: 'COLD', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-4', isClosed: true, createdDate: '2026-06-10', updatedDate: '2026-09-15' },
  { id: 'cnt-024', name: 'Dr. Choi Hyun-woo', companyId: 'acc-002', country: 'South Korea', email: 'hyunwoo.c@hangangbio.example.com', phoneNo: '+82 2 555 0124', targetRole: 'Head of Research', personaCategory: 'R&D Lead', roleKeyword: 'Research', department: 'Research & Development', targetAngle: 'Early-stage research pipeline', nextStep: 'Send the investor overview', note: null, remark: null, tier: 'TIER_1', relationshipStatus: 'HOT', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-1', isClosed: false, createdDate: '2026-09-25', updatedDate: '2026-10-17' },
  { id: 'cnt-025', name: 'Ka-Ming Lau', companyId: 'acc-003', country: 'Hong Kong', email: 'kaming.l@victoriaharbour.example.com', phoneNo: '+852 5550 0125', targetRole: 'Investment Associate', personaCategory: 'M&A / Strategy', roleKeyword: 'Investment', department: 'Corporate Development', targetAngle: 'Consumer retail targets', nextStep: 'Exchange the preliminary teaser', note: null, remark: null, tier: 'TIER_3', relationshipStatus: 'WARM', stage: 'PRELIMINARY', interviewDate: null, ownerId: 'usr-2', isClosed: false, createdDate: '2026-09-30', updatedDate: '2026-10-18' },
] as const;

export const INITIAL_CONTACTS: Contact[] = CURATED_CONTACTS.map((c) => ({
  ...c,
  ...ownerFields(c.ownerId),
  companyName: accountName(c.companyId),
  tier: c.tier as Contact['tier'],
  relationshipStatus: c.relationshipStatus as Contact['relationshipStatus'],
  status: c.isClosed ? 'INACTIVE' : 'ACTIVE',
  stage: c.stage as ContactStage,
  linkedinSearchName: `${c.name} ${accountName(c.companyId)}`,
  linkedinProfileUrl: `https://www.linkedin.com/in/example-${c.id}`,
  nextFollowUpDate: null, // set from the follow-ups below
  followUpCount: 0,
}));

// Every account gets contacts, with names from its market, so the Contacts page,
// follow-up form and Add deal lists have people for every owner. An account's first
// contact takes its stage.
(() => {
  // Names as usually written in each market.
  const NAMES: Record<string, { first: string[]; second: string[]; dial: string }> = {
    'Hong Kong': {
      first: ['Ho-Yin', 'Siu-Ling', 'Hoi-Ching', 'Tsz-Kin', 'Wai-Man', 'Lok-Yi', 'Kwok-Wai', 'Ka-Yan', 'Chun-Fai', 'Sze-Wing', 'Man-Kit', 'Hiu-Tung'],
      second: ['Chan', 'Wong', 'Leung', 'Cheung', 'Lau', 'Lee', 'Ho', 'Ng', 'Yeung', 'Tsang', 'Kwok'],
      dial: '+852 5551',
    },
    Thailand: {
      first: ['Somsak', 'Krit', 'Narumon', 'Chaiwat', 'Kanya', 'Prasit', 'Malee', 'Thanakorn', 'Sirin', 'Pakorn', 'Duangjai', 'Wichai'],
      second: ['Srisuk', 'Boonma', 'Wongsuwan', 'Thammada', 'Rattanakul', 'Chavalit', 'Intarasuk', 'Phromma', 'Saetang', 'Kittisuk', 'Sukhum'],
      dial: '+66 2 556',
    },
    Vietnam: {
      first: ['Nguyen', 'Tran', 'Le', 'Pham', 'Hoang', 'Vu', 'Dang', 'Bui', 'Do', 'Ngo', 'Duong'],
      second: ['Minh Anh', 'Van Hung', 'Thu Ha', 'Quoc Bao', 'Ngoc Mai', 'Duc Thang', 'Hong Nhung', 'Hai Long', 'Phuong Linh', 'Tuan Kiet', 'Bao Chau', 'Thanh Son'],
      dial: '+84 28 5551',
    },
    Indonesia: {
      first: ['Dewi', 'Agus', 'Siti', 'Rizky', 'Putri', 'Hendra', 'Ayu', 'Wahyu', 'Ratna', 'Joko', 'Indah', 'Bambang'],
      second: ['Lestari', 'Wijaya', 'Rahmawati', 'Pratama', 'Kusuma', 'Setiawan', 'Hidayat', 'Saputra', 'Utami', 'Gunawan', 'Nugroho'],
      dial: '+62 21 5551',
    },
    Myanmar: {
      first: ['Kyaw', 'Su Su', 'Min', 'Hnin', 'Htet', 'Nilar', 'Soe', 'Ei Ei', 'Thura', 'May', 'Zin', 'Khin'],
      second: ['Zin Win', 'Hlaing', 'Thu', 'Wai', 'Naing', 'Aye', 'Lin', 'Phyu', 'Htay', 'Myat', 'Oo'],
      dial: '+95 1 556',
    },
    'South Korea': {
      first: ['Kim', 'Lee', 'Park', 'Choi', 'Kang', 'Cho', 'Yoon', 'Jang', 'Lim', 'Oh', 'Seo'],
      second: ['Do-yun', 'Ha-eun', 'Joon-ho', 'Ye-jin', 'Tae-hyun', 'Eun-ji', 'Sung-min', 'Na-ra', 'Woo-jin', 'Bo-ra', 'Jae-won', 'Yu-na'],
      dial: '+82 2 556',
    },
  };
  const ROLES = [
    { targetRole: 'Chief Executive Officer', personaCategory: 'C-Suite', roleKeyword: 'Chief Executive', department: 'Executive Office' },
    { targetRole: 'Chief Financial Officer', personaCategory: 'C-Suite', roleKeyword: 'Finance', department: 'Finance & Accounting' },
    { targetRole: 'Head of Corporate Development', personaCategory: 'M&A / Strategy', roleKeyword: 'Corporate Development', department: 'Corporate Development' },
    { targetRole: 'VP Strategy', personaCategory: 'M&A / Strategy', roleKeyword: 'Strategy', department: 'Corporate Strategy & M&A' },
    { targetRole: 'Director of Business Development', personaCategory: 'M&A / Strategy', roleKeyword: 'Business Development', department: 'Business Development' },
    { targetRole: 'Chief Operating Officer', personaCategory: 'C-Suite', roleKeyword: 'Operations', department: 'Operations' },
    { targetRole: 'Head of Procurement', personaCategory: 'Procurement', roleKeyword: 'Procurement', department: 'Procurement & Supply Chain' },
  ];
  const RELATIONSHIPS = ['HOT', 'WARM', 'COLD', 'WARM'] as const;

  let number = CURATED_CONTACTS.length;
  const perMarket: Record<string, number> = {};
  const addContact = (account: Account, stage: ContactStage) => {
    number += 1;
    const country = account.country ?? 'Thailand';
    const seen = perMarket[country] ?? 0;
    perMarket[country] = seen + 1;
    const pool = NAMES[country];
    const first = pool.first[seen % pool.first.length];
    const second = pool.second[seen % pool.second.length];
    const name = `${first} ${second}`;
    const role = ROLES[number % ROLES.length];
    const interviewed = stage === 'INTERVIEWED';
    const id = `cnt-${String(number).padStart(3, '0')}`;
    const focus = SERVICE_FOCUS[account.businessLineId ?? ''] ?? 'growth strategy';
    INITIAL_CONTACTS.push({
      id,
      name,
      companyId: account.id,
      companyName: account.name,
      ...role,
      country,
      tier: account.tier,
      linkedinSearchName: `${name} ${account.name}`,
      linkedinProfileUrl: null,
      email: `${slug(name)}.${number}@${slug(account.name)}.example.com`,
      phoneNo: `${pool.dial} ${String(number).padStart(4, '0')}`,
      targetAngle: `${focus} at ${account.name}`,
      status: 'ACTIVE',
      nextStep: interviewed ? 'Agree the next steps from the meeting' : 'Set up an introductory call',
      ...ownerFields(account.ownerId),
      note: null,
      relationshipStatus: interviewed ? RELATIONSHIPS[number % RELATIONSHIPS.length] : 'COLD',
      isClosed: false,
      remark: null,
      createdDate: '2026-08-01',
      updatedDate: '2026-09-15',
      nextFollowUpDate: null,
      followUpCount: 0,
      stage,
      interviewDate: interviewed ? '2026-09-10' : null,
    });
  };

  let extras = 28; // 178 contacts in all
  INITIAL_ACCOUNTS.filter((a) => !INITIAL_CONTACTS.some((c) => c.companyId === a.id)).forEach((account, i) => {
    addContact(account, account.stage === 'INTERVIEWED' ? 'INTERVIEWED' : 'PRELIMINARY');
    if (i % 4 === 0 && extras > 0) {
      extras -= 1;
      addContact(account, 'PRELIMINARY');
    }
  });

  // An account is Interviewed exactly when one of its contacts is.
  INITIAL_ACCOUNTS.forEach((account) => {
    account.stage = INITIAL_CONTACTS.some((c) => c.companyId === account.id && c.stage === 'INTERVIEWED') ? 'INTERVIEWED' : 'PRELIMINARY';
  });
})();

export const INITIAL_FOLLOW_UPS: FollowUp[] = [
  {
    id: 'flw-001',
    contactId: 'cnt-001',
    dueDate: getRelativeDateStr(2),
    lastContactedDate: getRelativeDateStr(-3),
    period: 5,
    action: 'Send revised acquisition target shortlist',
    descriptionRemark: 'Reflect client feedback on the hospitals in Chiang Mai and Phuket.',
    ownerId: 'usr-ploy',
    ownerName: 'Ploy S.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-15',
    updatedDate: '2026-10-15',
  },
  {
    id: 'flw-002',
    contactId: 'cnt-001',
    dueDate: getRelativeDateStr(-7),
    lastContactedDate: getRelativeDateStr(-14),
    period: 7,
    action: 'Initial executive briefing on M&A strategy',
    descriptionRemark: 'Introduced our advisory scope and target screening approach.',
    ownerId: 'usr-ploy',
    ownerName: 'Ploy S.',
    isDone: true,
    doneDate: getRelativeDateStr(-7),
    resultNote: 'Dr. Somchai was very interested and asked for a shortlist.',
    createdDate: '2026-10-05',
    updatedDate: '2026-10-12',
  },
  {
    id: 'flw-003',
    contactId: 'cnt-002',
    dueDate: getRelativeDateStr(5),
    lastContactedDate: getRelativeDateStr(-2),
    period: 7,
    action: 'Deliver updated synergy breakdown model',
    descriptionRemark: 'Show synergies under three acquisition scenarios.',
    ownerId: 'usr-ploy',
    ownerName: 'Ploy S.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-16',
    updatedDate: '2026-10-16',
  },
  {
    id: 'flw-004',
    contactId: 'cnt-003',
    dueDate: getRelativeDateStr(9),
    lastContactedDate: getRelativeDateStr(-5),
    period: 14,
    action: 'Coordinate site visit with operations leads',
    descriptionRemark: 'Confirm who joins the walkthrough of the target clinics.',
    ownerId: 'usr-1',
    ownerName: 'Danai K.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-10',
    updatedDate: '2026-10-10',
  },
  {
    id: 'flw-005',
    contactId: 'cnt-004',
    dueDate: getRelativeDateStr(-2), // OVERDUE
    lastContactedDate: getRelativeDateStr(-6),
    period: 4,
    action: 'Follow up on regulatory review schedule',
    descriptionRemark: 'Check the status of the Korean filing before the investor meeting.',
    ownerId: 'usr-1',
    ownerName: 'Danai K.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-12',
    updatedDate: '2026-10-12',
  },
  {
    id: 'flw-006',
    contactId: 'cnt-004',
    dueDate: getRelativeDateStr(-10),
    lastContactedDate: getRelativeDateStr(-20),
    period: 10,
    action: 'Introductory call on sale of the generics unit',
    descriptionRemark: 'Explored likely buyers in South Korea and Thailand.',
    ownerId: 'usr-1',
    ownerName: 'Danai K.',
    isDone: true,
    doneDate: getRelativeDateStr(-10),
    resultNote: 'They confirmed they want an adviser on the sale.',
    createdDate: '2026-09-25',
    updatedDate: '2026-10-09',
  },
  {
    id: 'flw-007',
    contactId: 'cnt-005',
    dueDate: getRelativeDateStr(0), // DUE TODAY
    lastContactedDate: getRelativeDateStr(-4),
    period: 4,
    action: 'Confirm attendee list for partner pitch next Thursday',
    descriptionRemark: 'Make sure the Head of Commercial is on the invite.',
    ownerId: 'usr-1',
    ownerName: 'Danai K.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-15',
    updatedDate: '2026-10-15',
  },
  {
    id: 'flw-008',
    contactId: 'cnt-006',
    dueDate: getRelativeDateStr(3),
    lastContactedDate: getRelativeDateStr(-1),
    period: 4,
    action: 'Host strategy alignment call with managing partner',
    descriptionRemark: 'Present a long-list of targets across Hong Kong and Vietnam.',
    ownerId: 'usr-2',
    ownerName: 'Michael Chang',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-18',
    updatedDate: '2026-10-18',
  },
  {
    id: 'flw-009',
    contactId: 'cnt-007',
    dueDate: getRelativeDateStr(4),
    lastContactedDate: getRelativeDateStr(-3),
    period: 7,
    action: 'Share market sizing and demand data',
    descriptionRemark: 'Send the consumer demand comparison for five Vietnamese cities.',
    ownerId: 'usr-3',
    ownerName: 'Elena Rostova',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-14',
    updatedDate: '2026-10-14',
  },
  {
    id: 'flw-010',
    contactId: 'cnt-008',
    dueDate: getRelativeDateStr(14),
    lastContactedDate: getRelativeDateStr(-10),
    period: 24,
    action: 'Check in on project financing progress',
    descriptionRemark: 'Touch base on lender talks for the East Java solar plant.',
    ownerId: 'usr-4',
    ownerName: 'David Adeleke',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-05',
    updatedDate: '2026-10-05',
  },
  {
    id: 'flw-011',
    contactId: 'cnt-009',
    dueDate: getRelativeDateStr(-5), // OVERDUE
    lastContactedDate: getRelativeDateStr(-12),
    period: 7,
    action: 'Follow up on joint venture term sheet draft',
    descriptionRemark: 'Review section 4 on exclusive rights and minimum commitments.',
    ownerId: 'usr-ploy',
    ownerName: 'Ploy S.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-08',
    updatedDate: '2026-10-08',
  },
  {
    id: 'flw-012',
    contactId: 'cnt-010',
    dueDate: getRelativeDateStr(1),
    lastContactedDate: getRelativeDateStr(-3),
    period: 4,
    action: 'Confirm EV supplier forum attendance',
    descriptionRemark: 'Finalize the speaking slot on Korean EV supply chains.',
    ownerId: 'usr-2',
    ownerName: 'Michael Chang',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-16',
    updatedDate: '2026-10-16',
  },
  {
    id: 'flw-013',
    contactId: 'cnt-011',
    dueDate: getRelativeDateStr(-1), // OVERDUE
    lastContactedDate: getRelativeDateStr(-7),
    period: 6,
    action: 'Request audited cross-border tax schedules',
    descriptionRemark: 'Needed by the accounting adviser to finalize net debt adjustments.',
    ownerId: 'usr-3',
    ownerName: 'Elena Rostova',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-12',
    updatedDate: '2026-10-12',
  },
  {
    id: 'flw-014',
    contactId: 'cnt-012',
    dueDate: getRelativeDateStr(6),
    lastContactedDate: getRelativeDateStr(-4),
    period: 10,
    action: 'Deliver presentation on Southeast Asia distributor network',
    descriptionRemark: 'Focus on leading distributors in Bangkok, Jakarta and Ho Chi Minh City.',
    ownerId: 'usr-super',
    ownerName: 'Alex Mercer',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-15',
    updatedDate: '2026-10-15',
  },
  {
    id: 'flw-015',
    contactId: 'cnt-013',
    dueDate: getRelativeDateStr(8),
    lastContactedDate: getRelativeDateStr(-2),
    period: 10,
    action: 'Follow up on warehouse automation review',
    descriptionRemark: 'Confirm throughput figures with the Yangon operations team.',
    ownerId: 'usr-ploy',
    ownerName: 'Ploy S.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-17',
    updatedDate: '2026-10-17',
  },
  {
    id: 'flw-016',
    contactId: 'cnt-014',
    dueDate: getRelativeDateStr(10),
    lastContactedDate: getRelativeDateStr(-4),
    period: 14,
    action: 'Schedule second discussion on ASEAN expansion',
    descriptionRemark: 'Coordinate a date with the plant director in Chiang Mai.',
    ownerId: 'usr-1',
    ownerName: 'Danai K.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-14',
    updatedDate: '2026-10-14',
  },
  {
    id: 'flw-017',
    contactId: 'cnt-015',
    dueDate: getRelativeDateStr(3),
    lastContactedDate: getRelativeDateStr(-5),
    period: 8,
    action: 'Review licensing rules for Hong Kong and Vietnam',
    descriptionRemark: 'Cross-check the opinion from outside counsel.',
    ownerId: 'usr-super',
    ownerName: 'Alex Mercer',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-16',
    updatedDate: '2026-10-16',
  },
  {
    id: 'flw-018',
    contactId: 'cnt-018',
    dueDate: getRelativeDateStr(12),
    lastContactedDate: getRelativeDateStr(-6),
    period: 18,
    action: 'Check quarterly compliance audit dates',
    descriptionRemark: 'Align our work with the internal audit calendar.',
    ownerId: 'usr-4',
    ownerName: 'David Adeleke',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-12',
    updatedDate: '2026-10-12',
  },
  {
    id: 'flw-019',
    contactId: 'cnt-019',
    dueDate: getRelativeDateStr(2),
    lastContactedDate: getRelativeDateStr(-2),
    period: 4,
    action: 'Send policy brief on Korean drug pricing',
    descriptionRemark: 'Summarize the latest public hearing outcomes.',
    ownerId: 'usr-2',
    ownerName: 'Michael Chang',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-18',
    updatedDate: '2026-10-18',
  },
  {
    id: 'flw-020',
    contactId: 'cnt-020',
    dueDate: getRelativeDateStr(7),
    lastContactedDate: getRelativeDateStr(-3),
    period: 10,
    action: 'Follow up after Vietnam retail expo',
    descriptionRemark: 'Reconnect after the expo to review channel plans.',
    ownerId: 'usr-3',
    ownerName: 'Elena Rostova',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-16',
    updatedDate: '2026-10-16',
  },
  {
    id: 'flw-021',
    contactId: 'cnt-021',
    dueDate: getRelativeDateStr(4),
    lastContactedDate: getRelativeDateStr(-1),
    period: 5,
    action: 'Review revised Capex payback schedule',
    descriptionRemark: 'Check financing rate sensitivities on the new hospital wing.',
    ownerId: 'usr-ploy',
    ownerName: 'Ploy S.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-18',
    updatedDate: '2026-10-18',
  },
  {
    id: 'flw-022',
    contactId: 'cnt-024',
    dueDate: getRelativeDateStr(5),
    lastContactedDate: getRelativeDateStr(-2),
    period: 7,
    action: 'Send one-page overview of Korean biotech investors',
    descriptionRemark: 'Highlight investors active in early-stage research.',
    ownerId: 'usr-1',
    ownerName: 'Danai K.',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-17',
    updatedDate: '2026-10-17',
  },
  {
    id: 'flw-023',
    contactId: 'cnt-025',
    dueDate: getRelativeDateStr(1),
    lastContactedDate: getRelativeDateStr(-2),
    period: 3,
    action: 'Exchange preliminary teaser on consumer retail chain',
    descriptionRemark: 'Confirm the NDA is signed before sending financial highlights.',
    ownerId: 'usr-2',
    ownerName: 'Michael Chang',
    isDone: false,
    doneDate: null,
    resultNote: null,
    createdDate: '2026-10-18',
    updatedDate: '2026-10-18',
  },
];

INITIAL_CONTACTS.forEach((contact) => {
  const mine = INITIAL_FOLLOW_UPS.filter((f) => f.contactId === contact.id);
  contact.followUpCount = mine.length;
  contact.nextFollowUpDate = mine.filter((f) => !f.isDone).map((f) => f.dueDate).sort()[0] ?? null;
});

// ==========================================
// 4. SEED NOTES (TODO: PENDING DATA MODEL)
// ==========================================

export const INITIAL_NOTES: AccountNote[] = [
  // 5 notes for Siam Care (newest first)
  {
    id: 'note-001',
    accountId: 'acc-001',
    authorName: 'Ploy S.',
    createdDate: '2026-10-14',
    text: 'Executive steering committee agreed on revised governance structure. Final term sheet pending partner sign-off.',
  },
  {
    id: 'note-002',
    accountId: 'acc-001',
    authorName: 'Ploy S.',
    createdDate: '2026-10-10',
    text: 'Follow-up dinner with Dr. Somchai. Confirmed interest in acquisitions in northern Thailand.',
  },
  {
    id: 'note-003',
    accountId: 'acc-001',
    authorName: 'Ploy S.',
    createdDate: '2026-10-02',
    text: 'Delivered initial commercial feasibility report. Client CFO requested additional sensitivity analysis on foreign currency hedging.',
  },
  {
    id: 'note-004',
    accountId: 'acc-001',
    authorName: 'Ploy S.',
    createdDate: '2026-09-24',
    text: 'Introductory call with the Siam Care strategic planning leadership in Bangkok.',
  },
  {
    id: 'note-005',
    accountId: 'acc-001',
    authorName: 'Ploy S.',
    createdDate: '2026-09-15',
    text: 'Account came from a Thailand partner referral. Strong fit for buy-side advisory.',
  },
  // Notes for other accounts
  {
    id: 'note-006',
    accountId: 'acc-002',
    authorName: 'Danai K.',
    createdDate: '2026-10-12',
    text: 'Management presentation completed. Data room open to pre-qualified bidders.',
  },
  {
    id: 'note-007',
    accountId: 'acc-003',
    authorName: 'Michael Chang',
    createdDate: '2026-10-11',
    text: 'Preliminary strategy memo reviewed by the investment committee.',
  },
];

// ==========================================
// 5. SEED DEALS (TODO: PENDING DATA MODEL)
// ==========================================


// ==========================================
// 6. SHARED IN-MEMORY MOCK STORE INSTANCE
// ==========================================

/**
 * ARCHITECTURAL NOTE ON PROFILE PHOTOS:
 * In a production deployment, profile photos are uploaded to cloud object storage (e.g., Azure Blob Storage / AWS S3)
 * via multipart/form-data. The database and API responses store and return a CDN/blob URL string (photoUrl),
 * NEVER raw base64 data inside JSON payloads.
 * In this mock environment, uploaded photos are converted to in-memory blob/data URLs to simulate realistic
 * image URL rendering and clean network transfers.
 */
class MockStore {
  accounts: Account[] = [...INITIAL_ACCOUNTS];
  contacts: Contact[] = [...INITIAL_CONTACTS];
  followUps: FollowUp[] = [...INITIAL_FOLLOW_UPS];
  notes: AccountNote[] = [...INITIAL_NOTES];

  categories: Category[] = [...MOCK_CATEGORIES];
  subCategories: SubCategory[] = [...MOCK_SUB_CATEGORIES];
  services: Service[] = [...MOCK_SERVICES];
  businessLines: BusinessLineEntity[] = [...MOCK_BUSINESS_LINES];
  users: User[] = [...MOCK_USERS];
  countries: string[] = [...MOCK_COUNTRIES];
  departments: string[] = [...MOCK_DEPARTMENTS];

  // Internal simulated password map for dev mock verification (never returned)
  private passwords: Map<string, string> = new Map([
    ['usr-super', 'Password123!'],
    ['usr-ploy', 'Password123!'],
    ['usr-1', 'Password123!'],
    ['usr-2', 'Password123!'],
    ['usr-3', 'Password123!'],
    ['usr-4', 'Password123!'],
    ['usr-inactive', 'Password123!'],
  ]);

  verifyPassword(userId: string, pass: string): boolean {
    const stored = this.passwords.get(userId) || 'Password123!';
    return stored === pass;
  }

  setPassword(userId: string, newPass: string): void {
    this.passwords.set(userId, newPass);
  }

  getCurrentMockUserId(): string {
    if (typeof window !== 'undefined' && window.sessionStorage) {
      return window.sessionStorage.getItem('dev_mock_user_id') || 'usr-ploy';
    }
    return 'usr-ploy';
  }

  setCurrentMockUserId(id: string): void {
    if (typeof window !== 'undefined' && window.sessionStorage) {
      window.sessionStorage.setItem('dev_mock_user_id', id);
    }
  }

  getCurrentMockUser(): User {
    const currentId = this.getCurrentMockUserId();
    return this.users.find((u) => u.id === currentId) || this.users[0];
  }

  reset() {
    this.accounts = [...INITIAL_ACCOUNTS];
    this.contacts = [...INITIAL_CONTACTS];
    this.followUps = [...INITIAL_FOLLOW_UPS];
    this.notes = [...INITIAL_NOTES];
    this.businessLines = [...MOCK_BUSINESS_LINES];
    this.users = [...MOCK_USERS];
  }
}

export const mockStore = new MockStore();
