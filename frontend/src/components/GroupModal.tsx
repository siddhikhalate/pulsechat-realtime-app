import { Users, X } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import type { User } from '../types/chat';

interface GroupModalProps {
  users: User[];
  onClose: () => void;
  onCreate: (name: string, memberIds: number[]) => Promise<void>;
}

export function GroupModal({ users, onClose, onCreate }: GroupModalProps) {
  const [name, setName] = useState('');
  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const toggleUser = (userId: number) => {
    setSelectedIds((prev) =>
      prev.includes(userId) ? prev.filter((id) => id !== userId) : [...prev, userId]
    );
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (selectedIds.length === 0) {
      setError('Select at least one member');
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      await onCreate(name, selectedIds);
      onClose();
    } catch {
      setError('Could not create group room');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4">
      <div className="w-full max-w-md rounded-2xl border border-slate-800 bg-slate-900 p-6 shadow-2xl">
        <div className="mb-4 flex items-center justify-between">
          <div className="flex items-center gap-2 text-white">
            <Users className="h-5 w-5 text-indigo-400" />
            <h2 className="text-lg font-semibold">New Group Chat</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {error && (
          <div className="mb-3 rounded-lg border border-rose-500/40 bg-rose-950/50 px-3 py-2 text-xs text-rose-200">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label htmlFor="groupName" className="mb-1 block text-xs font-medium text-slate-300">
              Group Name
            </label>
            <input
              id="groupName"
              type="text"
              required
              minLength={2}
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Backend Study Group"
              className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <p className="mb-2 text-xs font-medium text-slate-300">Select Members</p>
            <div className="max-h-48 space-y-1.5 overflow-y-auto rounded-lg border border-slate-800 bg-slate-950 p-2">
              {users.length === 0 ? (
                <p className="p-2 text-center text-xs text-slate-500">No other users found</p>
              ) : (
                users.map((u) => {
                  const checked = selectedIds.includes(u.id);
                  return (
                    <label
                      key={u.id}
                      className="flex cursor-pointer items-center justify-between rounded-lg px-2.5 py-2 hover:bg-slate-900"
                    >
                      <div className="flex items-center gap-2.5">
                        <input
                          type="checkbox"
                          checked={checked}
                          onChange={() => toggleUser(u.id)}
                          className="h-4 w-4 rounded border-slate-600 bg-slate-800 text-indigo-600"
                        />
                        <div>
                          <p className="text-sm font-medium text-slate-100">{u.displayName}</p>
                          <p className="text-xs text-slate-400">@{u.username}</p>
                        </div>
                      </div>
                      <span
                        className={`h-2 w-2 rounded-full ${u.online ? 'bg-emerald-400' : 'bg-slate-600'}`}
                      />
                    </label>
                  );
                })
              )}
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg px-4 py-2 text-sm text-slate-300 hover:bg-slate-800"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-500 disabled:opacity-50"
            >
              {submitting ? 'Creating...' : 'Create Group'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
