import React, { useRef, useState } from 'react';
import { Camera, Copy, ScanText } from 'lucide-react';

interface OcrScannerPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const OcrScannerPanel: React.FC<OcrScannerPanelProps> = ({ isBangla, onShowToast }) => {
  const [imgUrl, setImgUrl] = useState<string | null>(null);
  const [text, setText] = useState('');
  const [loading, setLoading] = useState(false);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const handlePick = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (imgUrl) URL.revokeObjectURL(imgUrl);
    setImgUrl(URL.createObjectURL(file));
    setText('');
    setLoading(true);
    try {
      const form = new FormData();
      form.append('file', file);
      const res = await fetch('/api/analyze-doc', { method: 'POST', body: form });
      if (res.ok) {
        const data = await res.json();
        setText(data.extractedText || data.summary || '');
      } else {
        setText(
          isBangla
            ? 'ছবি থেকে লেখা পড়া যায়নি। Android APK-তে অফলাইন ML Kit OCR দিয়ে বাংলা ও ইংরেজিসহ সব লেখা কপি করা যাবে।'
            : 'Could not read text on web preview. The Android APK includes offline ML Kit OCR for instant text copy.'
        );
      }
    } catch {
      setText(
        isBangla
          ? 'ছবিটি লোড হয়েছে — Android অ্যাপে অফলাইন ML Kit OCR দিয়ে সাথে সাথে লেখা কপি হবে।'
          : 'Image loaded. Use the Android APK for instant offline ML Kit OCR text extraction.'
      );
    } finally {
      setLoading(false);
      e.target.value = '';
    }
  };

  return (
    <div className="space-y-4">
      <input
        ref={fileRef}
        type="file"
        accept="image/*"
        capture="environment"
        className="hidden"
        onChange={handlePick}
      />
      <button
        type="button"
        onClick={() => fileRef.current?.click()}
        className="w-full min-h-[56px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press"
      >
        <Camera className="w-5 h-5" />
        <span>{isBangla ? 'ছবি বা স্ক্রিনশট বাছুন' : 'Pick Photo or Screenshot'}</span>
      </button>

      {imgUrl && (
        <div className="rounded-3xl app-card border p-4 flex justify-center">
          <img src={imgUrl} alt="OCR source" className="max-h-56 rounded-xl object-contain" />
        </div>
      )}

      {(loading || text) && (
        <div className="rounded-3xl app-card border p-5 space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 text-xs font-extrabold">
              <ScanText className="w-4 h-4" />
              <span>{isBangla ? 'শনাক্তকৃত লেখা' : 'Extracted Text'}</span>
            </div>
            {text && (
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard?.writeText(text);
                  onShowToast(isBangla ? 'কপি করা হয়েছে!' : 'Copied!');
                }}
                className="min-h-[36px] px-3 rounded-xl app-accent-soft text-xs font-bold inline-flex items-center gap-1 cursor-pointer"
              >
                <Copy className="w-3.5 h-3.5" />
                <span>{isBangla ? 'কপি' : 'Copy'}</span>
              </button>
            )}
          </div>
          {loading ? (
            <p className="text-xs app-muted">{isBangla ? 'লেখা পড়া হচ্ছে...' : 'Reading text...'}</p>
          ) : (
            <textarea
              rows={7}
              value={text}
              onChange={(e) => setText(e.target.value)}
              className="w-full p-3.5 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm leading-relaxed"
            />
          )}
        </div>
      )}
    </div>
  );
};
