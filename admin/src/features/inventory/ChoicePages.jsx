import React, { useState, useEffect } from 'react';
import { envelope } from '#shared/api/client.js';
import { ErrorNote } from '#shared/ui.jsx';

// Preserve already selected options. Only fetch another page when the editor asks for it.
export function useChoices(path, token, initialRows) {
  const [rows, setRows] = useState(initialRows),
    [page, next] = useState(0);
  const [loading, wait] = useState(true),
    [more, setMore] = useState(false);
  const [error, fail] = useState(''),
    [attempt, retry] = useState(0);
  useEffect(() => {
    const abort = new AbortController();
    wait(true);
    fail('');
    const url = path + (path.includes('?') ? '&' : '?') + new URLSearchParams({ page, size: 25 });
    envelope(url, { token, signal: abort.signal })
      .then((dto) => {
        if (abort.signal.aborted) return;
        setRows((previous) =>
          page === 0
            ? dto.content
            : [...new Map([...previous, ...dto.content].map((r) => [r.id, r])).values()],
        );
        setMore(dto.pagination.hasNext);
      })
      .catch((e) => !abort.signal.aborted && fail(e.message))
      .finally(() => !abort.signal.aborted && wait(false));
    return () => abort.abort();
  }, [path, token, page, attempt]);
  return {
    rows,
    loading,
    more,
    error,
    load: () => next((n) => n + 1),
    retry: () => retry((n) => n + 1),
  };
}
export function ChoicePages({ choices, label }) {
  if (choices.loading) return <small role="status">Loading {label}…</small>;
  if (choices.error)
    return (
      <div>
        <ErrorNote message={choices.error} />
        <button type="button" className="text-link" onClick={choices.retry}>
          Retry {label}
        </button>
      </div>
    );
  if (choices.more)
    return (
      <button type="button" className="text-link" onClick={choices.load}>
        Load more {label}
      </button>
    );
  return null;
}
