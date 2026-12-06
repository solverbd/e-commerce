import React, { useEffect, useRef } from 'react';

export default function Messages({ thread, rep = false }) {
  const ref = useRef(null);
  useEffect(() => {
    if (ref.current) ref.current.scrollTop = ref.current.scrollHeight;
  }, [thread?.messages?.length]);
  return (
    <div className="chat-log" ref={ref} aria-live="polite">
      {thread?.messages.map((m) => (
        <div
          className={
            'bubble ' + ((rep ? m.speaker === 'Representative' : m.speaker === 'You') ? 'mine' : '')
          }
          key={m.id}
        >
          <b>{rep && m.speaker === 'You' ? 'Customer' : m.speaker}</b>
          {m.bodyText}
        </div>
      ))}
    </div>
  );
}
