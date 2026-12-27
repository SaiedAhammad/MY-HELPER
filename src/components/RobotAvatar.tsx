import React from 'react';
import { ROBOT_ICON_PATH, ROBOT_WORKING_ICON_PATH } from '../types/app';

interface RobotAvatarProps {
  alt: string;
  isWorking?: boolean;
  className?: string;
}

export const RobotAvatar: React.FC<RobotAvatarProps> = ({
  alt,
  isWorking = false,
  className = 'w-11 h-11 rounded-2xl',
}) => {
  return (
    <div className="relative shrink-0">
      {/* Subtle breathing cyan aura when the robot sits down to work */}
      <div
        aria-hidden="true"
        className={`absolute -inset-1 rounded-[20px] pointer-events-none transition-opacity duration-500 ${
          isWorking
            ? 'opacity-100 bg-[#147D83]/30 dark:bg-[#7FF0E8]/30 blur-md animate-robot-glow'
            : 'opacity-0'
        }`}
      />

      <div
        className={`relative overflow-hidden shadow-lg helper-press transition-all duration-500 ${className} ${
          isWorking
            ? 'ring-2 ring-[#147D83] dark:ring-[#7FF0E8] animate-robot-sit-sway'
            : 'ring-1 ring-[#16224A]/10 dark:ring-[#7FF0E8]/35'
        }`}
      >
        {/* Standing idle HD robot */}
        <img
          src={ROBOT_ICON_PATH}
          alt={alt}
          className={`absolute inset-0 w-full h-full object-cover transition-all duration-500 ${
            isWorking ? 'opacity-0 scale-90 translate-y-1.5' : 'opacity-100 scale-100 translate-y-0'
          }`}
        />

        {/* Sitting cross-legged laptop-typing HD robot */}
        <img
          src={ROBOT_WORKING_ICON_PATH}
          alt={alt}
          aria-hidden={!isWorking}
          className={`absolute inset-0 w-full h-full object-cover transition-all duration-500 ${
            isWorking ? 'opacity-100 scale-105 translate-y-0' : 'opacity-0 scale-110 translate-y-2'
          }`}
        />
      </div>

      {/* Tiny floating typing sparkles near the laptop corner while working */}
      {isWorking && (
        <span
          aria-hidden="true"
          className="pointer-events-none absolute -top-1 -right-1 flex items-center justify-center"
        >
          <span className="w-2 h-2 rounded-full bg-[#147D83] dark:bg-[#7FF0E8] shadow-[0_0_8px_#7FF0E8] animate-robot-spark" />
          <span className="w-1.5 h-1.5 rounded-full bg-[#7FF0E8] absolute -top-1 -left-1.5 animate-robot-spark-delay" />
        </span>
      )}
    </div>
  );
};
