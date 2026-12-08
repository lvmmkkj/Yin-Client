import type { ReactNode } from "react";

/** Ícones de traço simples (24px, herdam a cor do texto). */
function icon(children: ReactNode) {
  return function Icon() {
    return (
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round" aria-hidden>
        {children}
      </svg>
    );
  };
}

export const IconHome = icon(<><path d="M3 11l9-7 9 7" /><path d="M5 10v10h14V10" /></>);
export const IconLayers = icon(<><path d="M12 3l9 5-9 5-9-5 9-5z" /><path d="M3 13l9 5 9-5" /></>);
export const IconPlus = icon(<path d="M12 5v14M5 12h14" />);
export const IconUser = icon(<><circle cx="12" cy="8" r="4" /><path d="M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6" /></>);
export const IconNews = icon(<><path d="M4 5h13v14H6a2 2 0 01-2-2V5z" /><path d="M17 9h3v8a2 2 0 01-2 2h-1M7 9h7M7 13h7M7 16h4" /></>);
export const IconShirt = icon(<path d="M8 4l-5 3 2 5 2-1v9h10v-9l2 1 2-5-5-3a4 4 0 01-8 0z" />);
export const IconTerminal = icon(<><rect x="3" y="4" width="18" height="16" rx="2" /><path d="M7 9l3 3-3 3M13 15h4" /></>);
export const IconGear = icon(<><path d="M10.300 3h3.4l.5 2.6 1.6.700 2.2-1.500 2.400 2.400-1.500 2.200.7 1.600 2.600.5v3.400l-2.6.5-.7 1.600 1.500 2.200-2.400 2.400-2.200-1.500-1.600.7-.5 2.600h-3.4l-.5-2.600-1.6-.700-2.2 1.500-2.400-2.400 1.500-2.200-.7-1.600L1.800 14.4V11l2.600-.5.7-1.600-1.500-2.2L6 4.300l2.200 1.500 1.600-.7z" transform="translate(0 -0.7)" /><circle cx="12" cy="12" r="3.2" /></>);
export const IconSliders = icon(<><path d="M4 7h10M18 7h2M4 17h2M10 17h10" /><circle cx="16" cy="7" r="2" /><circle cx="8" cy="17" r="2" /></>);
export const IconPlay = icon(<path d="M7 5v14l12-7z" />);
export const IconBox = icon(<><path d="M21 8l-9-5-9 5v8l9 5 9-5V8z" /><path d="M3 8l9 5 9-5M12 13v8" /></>);
export const IconCopy = icon(<><rect x="9" y="9" width="11" height="11" rx="2" /><path d="M5 15H4V5a1 1 0 011-1h10v1" /></>);
export const IconTrash = icon(<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5" />);
export const IconFolder = icon(<path d="M3 7a2 2 0 012-2h4l2 2h8a2 2 0 012 2v8a2 2 0 01-2 2H5a2 2 0 01-2-2V7z" />);
export const IconSave = icon(<><path d="M5 4h11l3 3v13H5V4z" /><path d="M8 4v5h7V4M8 20v-6h8v6" /></>);
export const IconDownload = icon(<path d="M12 4v11M7 11l5 5 5-5M5 20h14" />);
export const IconUpload = icon(<path d="M12 20V9M7 13l5-5 5 5M5 4h14" />);
export const IconBack = icon(<path d="M19 12H5M11 6l-6 6 6 6" />);
export const IconClock = icon(<><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>);
export const IconServer = icon(<><rect x="3" y="4" width="18" height="7" rx="2" /><rect x="3" y="13" width="18" height="7" rx="2" /><path d="M7 7.5h.01M7 16.5h.01" /></>);
export const IconBolt = icon(<path d="M13 3L5 14h6l-1 7 8-11h-6l1-7z" />);
export const IconShuffle = icon(<path d="M16 4h4v4M4 20L20 4M20 16v4h-4M14 14l6 6M4 4l5 5" />);
export const IconKey = icon(<><circle cx="8" cy="14" r="4" /><path d="M11 11l9-9M16 6l3 3" /></>);
export const IconPalette = icon(<><path d="M12 3a9 9 0 100 18c1.5 0 2-1 2-2s-1-2 0-3 7 1 7-4c0-5-4-9-9-9z" /><path d="M7.5 11h.01M11 7.5h.01M16 9h.01" /></>);
export const IconDisk = icon(<><ellipse cx="12" cy="6" rx="8" ry="3" /><path d="M4 6v12c0 1.7 3.6 3 8 3s8-1.3 8-3V6M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3" /></>);
export const IconSearch = icon(<><circle cx="11" cy="11" r="7" /><path d="M16 16l5 5" /></>);
export const IconCheck = icon(<path d="M4 12l5 5L20 6" />);
