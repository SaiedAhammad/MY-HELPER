import React, { useEffect, useRef, useState } from 'react';
import { Trash2, X } from 'lucide-react';

const COLORS = ['#0F172A', '#0284C7', '#059669', '#DC2626', '#7C3AED', '#F59E0B'];

interface DrawingModalProps {
  onClose: () => void;
  onAttach: (dataUrl: string) => void;
}

export const DrawingModal: React.FC<DrawingModalProps> = ({ onClose, onAttach }) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const drawingRef = useRef(false);
  const [color, setColor] = useState(COLORS[0]);
  const [hasInk, setHasInk] = useState(false);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
  }, []);

  const getPos = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const scaleX = e.currentTarget.width / rect.width;
    const scaleY = e.currentTarget.height / rect.height;
    return { x: (e.clientX - rect.left) * scaleX, y: (e.clientY - rect.top) * scaleY };
  };

  const start = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    canvas.setPointerCapture(e.pointerId);
    const { x, y } = getPos(e);
    ctx.strokeStyle = color;
    ctx.lineWidth = 5;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.beginPath();
    ctx.moveTo(x, y);
    drawingRef.current = true;
    setHasInk(true);
  };

  const move = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (!drawingRef.current) return;
    const ctx = canvasRef.current?.getContext('2d');
    if (!ctx) return;
    const { x, y } = getPos(e);
    ctx.lineTo(x, y);
    ctx.stroke();
  };

  const end = () => {
    drawingRef.current = false;
  };

  const clearCanvas = () => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    setHasInk(false);
  };

  const save = () => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    onAttach(canvas.toDataURL('image/png', 0.88));
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-lg rounded-3xl app-card border p-4 space-y-3 shadow-2xl">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-extrabold">Sketch / Drawing</h3>
          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={clearCanvas}
              className="p-2 rounded-xl hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer"
              aria-label="Clear"
            >
              <Trash2 className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-2 rounded-xl hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer"
              aria-label="Close"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        </div>

        <canvas
          ref={canvasRef}
          width={640}
          height={400}
          onPointerDown={start}
          onPointerMove={move}
          onPointerUp={end}
          onPointerLeave={end}
          className="w-full rounded-2xl border border-[var(--app-border)] bg-white touch-none cursor-crosshair"
        />

        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            {COLORS.map((c) => (
              <button
                key={c}
                type="button"
                onClick={() => setColor(c)}
                className={`w-7 h-7 rounded-full cursor-pointer border-2 ${
                  color === c ? 'border-[#147D83] scale-110' : 'border-gray-300'
                }`}
                style={{ backgroundColor: c }}
                aria-label={c}
              />
            ))}
          </div>
          <button
            type="button"
            disabled={!hasInk}
            onClick={save}
            className="px-4 py-2 rounded-xl bg-[#147D83] text-white text-xs font-bold cursor-pointer disabled:opacity-50"
          >
            Attach
          </button>
        </div>
      </div>
    </div>
  );
};
