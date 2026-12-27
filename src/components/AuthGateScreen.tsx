import React from 'react';
import { Cloud, ShieldCheck } from 'lucide-react';
import { LanguageCode, ROBOT_ICON_PATH } from '../types/app';
import { StringResources } from '../i18n/strings';

interface AuthGateScreenProps {
  strings: StringResources;
  language: LanguageCode;
  onChangeLanguage: (lang: LanguageCode) => void;
  signingIn: boolean;
  error: string | null;
  onGoogleSignIn: () => void;
}

export const AuthGateScreen: React.FC<AuthGateScreenProps> = ({
  strings,
  language,
  onChangeLanguage,
  signingIn,
  error,
  onGoogleSignIn,
}) => {
  return (
    <div className="min-h-screen app-surface-bg relative flex flex-col items-center justify-center p-5 overflow-hidden">
      <div
        className="pointer-events-none fixed inset-x-0 top-0 h-[420px] app-ambient-layer"
        style={{
          background:
            'radial-gradient(65% 80% at 50% 0%, rgba(27, 138, 143, 0.34) 0%, rgba(22, 34, 74, 0.16) 52%, transparent 100%)',
        }}
        aria-hidden="true"
      />

      {/* Quick language switch */}
      <div className="fixed top-5 right-5 z-20 flex items-center gap-1 p-1 rounded-2xl app-card border soft-3d-card">
        <button
          type="button"
          onClick={() => onChangeLanguage('en')}
          className={`min-h-[34px] px-3 rounded-xl text-xs font-semibold cursor-pointer helper-press ${
            language === 'en'
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-muted'
          }`}
        >
          EN
        </button>
        <button
          type="button"
          onClick={() => onChangeLanguage('bn')}
          className={`min-h-[34px] px-3 rounded-xl text-xs font-semibold cursor-pointer helper-press ${
            language === 'bn'
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-muted'
          }`}
        >
          বাংলা
        </button>
      </div>

      <div className="relative z-10 w-full max-w-sm rounded-[32px] app-card border p-7 sm:p-8 text-center soft-3d-card animate-page-enter">
        <div className="w-24 h-24 mx-auto rounded-[28px] overflow-hidden ring-2 ring-[#7FF0E8]/35 shadow-2xl animate-gentle-float">
          <img
            src={ROBOT_ICON_PATH}
            alt={strings.appName}
            className="w-full h-full object-cover"
          />
        </div>

        <h1 className="mt-6 text-2xl font-extrabold tracking-tight">
          {strings.authTitle}
        </h1>
        <p className="mt-2.5 text-sm leading-relaxed app-muted">
          {strings.authSubtitle}
        </p>

        <button
          type="button"
          onClick={onGoogleSignIn}
          disabled={signingIn}
          className="mt-7 w-full min-h-[52px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black font-bold text-sm flex items-center justify-center gap-3 shadow-lg shadow-[#147D83]/25 dark:shadow-[#7FF0E8]/20 cursor-pointer helper-press disabled:opacity-60"
        >
          <span className="w-6 h-6 rounded-full bg-white flex items-center justify-center shrink-0">
            <svg width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
              <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"/>
              <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"/>
              <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"/>
              <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"/>
            </svg>
          </span>
          <span>{signingIn ? strings.authSigningIn : strings.authSignInGoogle}</span>
        </button>

        {error && (
          <p className="mt-3 text-xs font-medium text-rose-500">{error}</p>
        )}

        <div className="mt-6 pt-4 border-t border-[var(--app-border)] flex items-start gap-2.5 text-left text-xs app-muted">
          <Cloud className="w-4 h-4 shrink-0 mt-0.5 app-accent-text" />
          <span>{strings.authKeepNote}</span>
        </div>
        <div className="mt-2.5 flex items-center justify-center gap-1.5 text-[11px] app-muted">
          <ShieldCheck className="w-3.5 h-3.5 app-accent-text" />
          <span>{strings.localOnlyNote}</span>
        </div>
      </div>
    </div>
  );
};
