import React, { useState } from 'react';
import { Field } from '#shared/ui.jsx';
import { money } from '#shared/lib.js';
import { download } from '#shared/exports.js';
import { campaignDraft } from './content.js';

export default function CampaignCopy({ store, product }) {
  const [channel, channelSet] = useState('Social caption'),
    [lang, language] = useState('বাংলা'),
    [copy, draft] = useState('');
  return (
    <fieldset className="campaign-kit">
      <legend>Campaign copy generator</legend>
      <Field label="Content type">
        <select
          value={channel}
          onChange={(e) => {
            channelSet(e.target.value);
            draft('');
          }}
        >
          <option>Social caption</option>
          <option>Ad headline</option>
          <option>Email introduction</option>
        </select>
      </Field>
      <Field label="Content language">
        <select
          value={lang}
          onChange={(e) => {
            language(e.target.value);
            draft('');
          }}
        >
          <option>বাংলা</option>
          <option>English</option>
        </select>
      </Field>
      <button
        className="button light small"
        type="button"
        onClick={() =>
          draft(
            campaignDraft(
              channel,
              lang,
              store,
              `${product.name} · ${money(product.price)} / ${product.unit}`,
            ),
          )
        }
      >
        Generate copy
      </button>
      {copy && (
        <>
          <Field label="Campaign draft">
            <textarea value={copy} onChange={(e) => draft(e.target.value)} rows={3} />
          </Field>
          <button
            className="text-link"
            onClick={() =>
              download(new Blob([copy], { type: 'text/plain;charset=utf-8' }), 'campaign-copy.txt')
            }
          >
            Download copy
          </button>
        </>
      )}
    </fieldset>
  );
}
