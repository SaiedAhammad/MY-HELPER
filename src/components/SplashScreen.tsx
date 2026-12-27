import React, { useEffect, useState } from 'react';
import { ROBOT_ICON_PATH } from '../types/app';

interface SplashScreenProps {
  appName: string;
  subtitle: string;
  onFinish: () => void;
}

export const SplashScreen: React.FC<SplashScreenProps> = ({
  appName,
  subtitle,
  onFinish,
}) => {
  const [exiting, setExiting] = useState(false);

  useEffect(() => {
    const prefersReduced =
      typeof window !== 'undefined' &&
      window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced) {
      onFinish();
      return;
    }

    const startExit = window.setTimeout(() => setExiting(true), 780);
    const done = window.setTimeout(() => onFinish(), 1120);
    return () => {
      window.clearTimeout(startExit);
      window.clearTimeout(done);
    };
  }, [onFinish]);

  return (
    <button
      type="button"
      onClick={() => {
        setExiting(true);
        window.setTimeout(onFinish, 180);
      }}
      aria-label={appName}
      className={`fixed inset-0 z-[100] flex flex-col items-center justify-center helper-gradient-surface text-white cursor-pointer border-0 ${
        exiting ? 'splash-exit' : ''
      }`}
    >
      <div className="relative flex flex-col items-center">
        <div className="w-32 h-32 sm:w-36 sm:h-36 rounded-[34px] overflow-hidden shadow-2xl shadow-[#0C1230]/50 ring-2 ring-[#7FF0E8]/35 animate-gentle-float">
          <img
            src={ROBOT_ICON_PATH}
            alt={appName}
            className="w-full h-full object-cover"
          />
        </div>
        <h1 className="mt-6 text-3xl font-extrabold tracking-tight text-white">
          {appName}
        </h1>
        <p className="mt-1.5 text-sm font-medium text-[#7FF0E8]/90 tracking-wide">
          {subtitle}
        </p>
      </div>
    </button>
  );
};
