import type { ReactNode } from 'react'
import {
  ArrowLeftRight,
  Building2,
  ChefHat,
  CircleDollarSign,
  FileText,
  Landmark,
  Layers,
  Percent,
  NotebookText,
  LayoutGrid,
  MonitorSmartphone,
  Package,
  Receipt,
  Settings,
  Store,
  Tags,
  TrendingUp,
  UserRound,
  Users,
  UtensilsCrossed,
  Wallet,
  Wheat,
} from 'lucide-react'
import { BloomMark } from './components/BloomMark.tsx'

const ICON = { size: 19, strokeWidth: 1.75 } as const

const navigationIcons: Record<string, ReactNode> = {
  overview: <LayoutGrid {...ICON} />,
  products: <UtensilsCrossed {...ICON} />,
  inventory: <Package {...ICON} />,
  orders: <Receipt {...ICON} />,
  sales: <TrendingUp {...ICON} />,
  operations: <ChefHat {...ICON} />,
  team: <Users {...ICON} />,
  finance: <Wallet {...ICON} />,
  reports: <FileText {...ICON} />,
  settings: <Settings {...ICON} />,
  bloom: <BloomMark size={20} />,
}

export function navigationIcon(id: string) {
  return navigationIcons[id] ?? <LayoutGrid {...ICON} />
}

const experienceIcons: Record<string, ReactNode> = {
  workspace: <LayoutGrid {...ICON} />,
  management: <Building2 {...ICON} />,
  pos: <MonitorSmartphone {...ICON} />,
  kitchen: <ChefHat {...ICON} />,
  bloom: <BloomMark size={20} />,
  account: <UserRound size={20} strokeWidth={1.75} />,
  organization: <Landmark size={20} strokeWidth={1.75} />,
  units: <Store size={20} strokeWidth={1.75} />,
  team: <Users size={20} strokeWidth={1.75} />,
  products: <UtensilsCrossed {...ICON} />,
  categories: <Tags {...ICON} />,
  ingredients: <Wheat {...ICON} />,
  'ingredient-categories': <Layers {...ICON} />,
  inventory: <Package {...ICON} />,
  'inventory-movements': <ArrowLeftRight {...ICON} />,
  recipes: <NotebookText {...ICON} />,
  menu: <UtensilsCrossed {...ICON} />,
  'ingredient-costs': <CircleDollarSign {...ICON} />,
  'recipe-costs': <Percent {...ICON} />,
}

export function experienceIcon(id: string) {
  return experienceIcons[id] ?? <Store {...ICON} />
}
