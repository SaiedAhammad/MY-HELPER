import React, { useState } from 'react';
import { ArrowDownToLine, Pause, Play } from 'lucide-react';

interface CircularDownloadButtonProps {
  mode: 'idle' | 'downloading' | 'paused';
  progress: number;
  label: string;
  sublabel?: string;
  onClick: () => void;
  disabled?: boolean;
}

const TICK_COUNT = 60;

export const CircularDownloadButton: React.FC<CircularDownloadButtonProps> = ({
  mode,
  progress,
  label,
  sublabel,
  onClick,
  disabled = false,
}) => {
  const [burstKey, setBurstKey] = useState(0);
  const clamped = Math.max(0, Math.min(1, progress));
  const activeTicks = mode === 'idle' ? 0 : Math.round(clamped * TICK_COUNT);
  const size = 252;
  const center = size / 2;
  const innerTickRadius = 98;
  const outerTickRadius = 114;

  const handlePress = () => {
    setBurstKey((k) => k + 1);
    onClick();
  };

  return (
    <div className="relative flex items-center justify-center w-[252px] h-[252px] select-none">
      {/* Subtle contained ambient glow — stays cleanly around orb without washing out bottom nav */}
      <div
        className={`absolute inset-10 rounded-full transition-opacity duration-300 pointer-events-none ${
          mode === 'downloading'
            ? 'opacity-90 bg-[#147D83]/22 dark:bg-[#7FF0E8]/20 blur-xl'
            : 'opacity-30 bg-[#1B8A8F]/14 dark:bg-[#7FF0E8]/10 blur-xl'
        }`}
        aria-hidden="true"
      />

      {/* Tap burst ring animation */}
      {burstKey > 0 && (
        <span
          key={burstKey}
          aria-hidden="true"
          className="pointer-events-none absolute inset-6 rounded-full border-2 border-[#147D83]/60 dark:border-[#7FF0E8]/75 tap-ring-burst"
        />
      )}

      {/* Concentric outer hairline ring + radial tick-mark progress ring */}
      <svg
        width={size}
        height={size}
        viewBox={`0 0 ${size} ${size}`}
        className="absolute inset-0 pointer-events-none"
        aria-hidden="true"
      >
        <circle
          cx={center}
          cy={center}
          r={121}
          fill="none"
          stroke="currentColor"
          strokeWidth="1"
          className="text-[#16224A]/12 dark:text-white/12"
        />
        <circle
          cx={center}
          cy={center}
          r={91}
          fill="none"
          stroke="currentColor"
          strokeWidth="1.2"
          className="text-[#16224A]/14 dark:text-white/14"
        />

        {Array.from({ length: TICK_COUNT }).map((_, i) => {
          const angleDeg = (i * 360) / TICK_COUNT - 90;
          const angleRad = (angleDeg * Math.PI) / 180;
          const isMajor = i % 5 === 0;
          const r1 = innerTickRadius;
          const r2 = isMajor ? outerTickRadius + 2 : outerTickRadius - 2;
          const x1 = center + Math.cos(angleRad) * r1;
          const y1 = center + Math.sin(angleRad) * r1;
          const x2 = center + Math.cos(angleRad) * r2;
          const y2 = center + Math.sin(angleRad) * r2;
          const isFilled = i < activeTicks;

          return (
            <line
              key={i}
              x1={x1}
              y1={y1}
              x2={x2}
              y2={y2}
              strokeWidth={isMajor ? 2.4 : 1.7}
              strokeLinecap="round"
              className={
                isFilled
                  ? 'stroke-[#147D83] dark:stroke-[#7FF0E8] transition-colors duration-150'
                  : 'stroke-[#16224A]/18 dark:stroke-white/20 transition-colors duration-150'
              }
            />
          );
        })}
      </svg>

      {/* Main soft-3D circular button */}
      <button
        type="button"
        onClick={handlePress}
        disabled={disabled}
        aria-label={label}
        className={`relative z-10 w-[158px] h-[158px] rounded-full flex flex-col items-center justify-center helper-press cursor-pointer disabled:opacity-60 border border-[#16224A]/12 dark:border-[#7FF0E8]/28 download-orb-light dark:download-orb-dark ${
          mode === 'downloading' ? 'dark:download-orb-active-glow' : ''
        }`}
      >
        <div
          className={`flex items-center justify-center transition-transform duration-200 ${
            mode === 'paused'
              ? 'text-amber-500 dark:text-amber-300'
              : 'app-accent-text'
          }`}
        >
          {mode === 'downloading' ? (
            <Pause className="w-10 h-10" strokeWidth={2.2} />
          ) : mode === 'paused' ? (
            <Play className="w-10 h-10 translate-x-0.5" strokeWidth={2.2} />
          ) : (
            <ArrowDownToLine className="w-10 h-10" strokeWidth={2.1} />
          )}
        </div>

        <span className="mt-2 text-sm font-bold tracking-tight">
          {label}
        </span>

        {sublabel && (
          <span className="mt-0.5 font-mono text-xs font-medium tabular-nums app-accent-text">
            {sublabel}
          </span>
        )}
      </button>
    </div>
  );
};
