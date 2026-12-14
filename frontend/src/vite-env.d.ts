/// <reference types="vite/client" />
declare module 'lucide-react' {
  import type { ForwardRefExoticComponent, RefAttributes, SVGProps } from 'react';
  export type LucideIcon = ForwardRefExoticComponent<
    Omit<SVGProps<SVGSVGElement>, 'ref'> & {
      size?: string | number;
      strokeWidth?: string | number;
      color?: string;
    } & RefAttributes<SVGSVGElement>
  >;
  export const Activity: LucideIcon;
  export const BarChart3: LucideIcon;
  export const BatteryCharging: LucideIcon;
  export const Bell: LucideIcon;
  export const CalendarClock: LucideIcon;
  export const CheckCircle2: LucideIcon;
  export const CreditCard: LucideIcon;
  export const Globe: LucideIcon;
  export const Lock: LucideIcon;
  export const MapPin: LucideIcon;
  export const Pause: LucideIcon;
  export const Play: LucideIcon;
  export const Plus: LucideIcon;
  export const RefreshCw: LucideIcon;
  export const ShieldAlert: LucideIcon;
  export const Square: LucideIcon;
  export const Zap: LucideIcon;
}
