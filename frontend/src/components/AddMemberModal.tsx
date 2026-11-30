import { UserPlus, X } from 'lucide-react';
import { useState } from 'react';
import type { User } from '../types/chat';

interface AddMemberModalProps {
  candidates: User[];
  onClose: () => void;
  onAdd: (userId: number) => Promise<void>;
}

export function AddMemberModal({ candidates, onClose, onAdd }: AddMemberModalProps) {
  const [addingId, setAddingId] = useState<number | null>(null);

  const handleAdd = async (userId: number) => {
    setAddingId(userId);
    try {
      await onAdd(userId);
      onClose();
    } finally {
      setAddingId(null);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4">
      <div className="w-full max-w-sm rounded-2xl border border-slate-800 bg-slate-900 p-6 shadow-2xl">
        <div className="mb-4 flex items-center justify-between">
          <div className="flex items-center gap-2 text-white">
            <UserPlus className="h-5 w-5 text-indigo-400" />
            <h2 className="text-base font-semibold">Add Member to Group</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="max-h-60 space-y-2 overflow-y-auto">
          {candidates.length === 0 ? (
            <p className="py-4 text-center text-sm text-slate-400">Everyone is already in this group.</p>
          ) : (
            candidates.map((u) => (
              <div
                key={u.id}
                className="flex items-center justify-between rounded-lg border border-slate-800 bg-slate-950 px-3 py-2"
              >
                <div>
                  <p className="text-sm font-medium text-white">{u.displayName}</p>
                  <p className="text-xs text-slate-400">@{u.username}</p>
                </div>
                <button
                  type="button"
                  disabled={addingId === u.id}
                  onClick={() => handleAdd(u.id)}
                  className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                  {addingId === u.id ? 'Adding...' : 'Add'}
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
