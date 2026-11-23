import { clsx, type ClassValue } from 'clsx'
import { twMerge } from 'tailwind-merge'

/** cn —— clsx 合并 + tailwind-merge 去重（Inspira UI 同款实现） */
export function cn(...inputs: ClassValue[]): string {
  return twMerge(clsx(inputs))
}