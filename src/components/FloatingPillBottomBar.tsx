import React, { useState } from 'react';
import { Download, Home, LayoutGrid, Shield, Sparkles, StickyNote } from 'lucide-react';
import { TabId } from '../types/app';
import { StringResources } from '../i18n/strings';

interface FloatingPillBottomBarProps {
  activeTab: TabId;
  onSelect: (tab: TabId) => void;
  strings: StringResources;
  activeDownloadsCount: number;
}

export const FloatingPillBottomBar: React.FC<FloatingPillBottomBarProps> = ({
  activeTab,
  onSelect,
  strings,
  activeDownloadsCount,
}) => {
  const [pulseTab, setPulseTab] = useState<TabId | null>(null);

  const items: Array<{ id: TabId; label: string; icon: React.ReactNode; activeIcon: React.ReactNode }> = [
    {
      id: 'home',
      label: strings.navHome,
      icon: <Home className="w-[21px] h-[21px]" strokeWidth={1.8} />,
      activeIcon: <Home className="w-[21px] h-[21px]" strokeWidth={2.2} fill="currentColor" />,
    },
    {
      id: 'downloads',
      label: strings.navDownloads,
      icon: <Download className="w-[21px] h-[21px]" strokeWidth={1.8} />,
      activeIcon: <Download className="w-[21px] h-[21px]" strokeWidth={2.5} />,
    },
    {
      id: 'aihub',
      label: strings.navAiHub,
      icon: <Sparkles className="w-[21px] h-[21px]" strokeWidth={1.8} />,
      activeIcon: <Sparkles className="w-[21px] h-[21px]" strokeWidth={2.1} fill="currentColor" />,
    },
    {
      id: 'notebook',
      label: strings.navNotebookShort,
      icon: <StickyNote className="w-[21px] h-[21px]" strokeWidth={1.8} />,
      activeIcon: <StickyNote className="w-[21px] h-[21px]" strokeWidth={2.1} fill="currentColor" />,
    },
    {
      id: 'myapps',
      label: strings.navMyApps,
      icon: <LayoutGrid className="w-[21px] h-[21px]" strokeWidth={1.8} />,
      activeIcon: <LayoutGrid className="w-[21px] h-[21px]" strokeWidth={2.1} fill="currentColor" />,
    },
    {
      id: 'vpn',
      label: strings.navVpn,
      icon: <Shield className="w-[21px] h-[21px]" strokeWidth={1.8} />,
      activeIcon: <Shield className="w-[21px] h-[21px]" strokeWidth={2.1} fill="currentColor" />,
    },
  ];

  const handleClick = (id: TabId) => {
    setPulseTab(id);
    window.setTimeout(() => setPulseTab((curr) => (curr === id ? null : curr)), 420);
    onSelect(id);
  };

  return (
    <div className="fixed bottom-0 inset-x-0 z-40 pointer-events-none flex justify-center pb-safe-nav px-2">
      <nav
        aria-label="Primary navigation"
        className="pointer-events-auto w-[96%] min-w-[300px] max-w-[490px] h-[72px] rounded-full transparent-pill-dock grid grid-cols-6 items-center px-1"
      >
        {items.map((item) => {
          const isSelected = activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => handleClick(item.id)}
              aria-current={isSelected ? 'page' : undefined}
              className={`relative flex flex-col items-center justify-center h-[58px] rounded-full cursor-pointer select-none helper-press ${
                isSelected
                  ? 'app-accent-text drop-shadow-[0_1px_2px_rgba(0,0,0,0.28)]'
                  : 'text-[#16224A]/85 dark:text-white/90 hover:text-[#16224A] dark:hover:text-white drop-shadow-[0_1px_2px_rgba(0,0,0,0.25)]'
              }`}
            >
              {pulseTab === item.id && (
                <span
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-1.5 rounded-full border border-[#147D83]/60 dark:border-[#7FF0E8]/70 tap-ring-burst"
                />
              )}

              <span
                className={`relative flex items-center justify-center transition-transform duration-200 ${
                  isSelected ? 'scale-108 -translate-y-0.5' : 'scale-100'
                }`}
              >
                {isSelected ? item.activeIcon : item.icon}
                {item.id === 'downloads' && activeDownloadsCount > 0 && (
                  <span
                    className="absolute -top-1 -right-2 min-w-[16px] h-[16px] px-1 rounded-full bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-[10px] font-bold flex items-center justify-center tabular-nums"
                    aria-label={`${activeDownloadsCount}`}
                  >
                    {activeDownloadsCount}
                  </span>
                )}
              </span>
              <span
                className={`mt-1 w-1 h-1 rounded-full transition-opacity duration-200 ${
                  isSelected
                    ? 'opacity-100 bg-[#147D83] dark:bg-[#7FF0E8]'
                    : 'opacity-0'
                }`}
                aria-hidden="true"
              />
              <span
                className={`mt-0.5 text-[10px] leading-none whitespace-nowrap transition-all duration-200 ${
                  isSelected ? 'font-bold' : 'font-medium'
                }`}
              >
                {item.label}
              </span>
            </button>
          );
        })}
      </nav>
    </div>
  );
};
