/** 輕量請求驗證：拒絕型別錯誤與過大的輸入，避免把垃圾資料或超長內容轉送給 Claude。 */
export class BadRequest extends Error {}

export const str = (v, name, { max = 20_000, optional = false } = {}) => {
  if (v === undefined || v === null) {
    if (optional) return null;
    throw new BadRequest(`${name} 必填`);
  }
  if (typeof v !== 'string') throw new BadRequest(`${name} 必須是字串`);
  if (v.length > max) throw new BadRequest(`${name} 過長（上限 ${max} 字元）`);
  return v;
};

export const num = (v, name, fallback) => (typeof v === 'number' && Number.isFinite(v) ? v : fallback);

export const strList = (v, name, { maxItems = 50, maxLen = 4_000 } = {}) => {
  if (v === undefined || v === null) return [];
  if (!Array.isArray(v) || v.length > maxItems) throw new BadRequest(`${name} 必須是最多 ${maxItems} 項的陣列`);
  return v.map((x, i) => str(x, `${name}[${i}]`, { max: maxLen }));
};

/** 轉成 Messages API 需要的 user/assistant 交替格式，且第一則必須是 user。 */
export const turns = (v, name, { maxItems = 80 } = {}) => {
  if (v === undefined || v === null) return [];
  if (!Array.isArray(v) || v.length > maxItems) throw new BadRequest(`${name} 必須是最多 ${maxItems} 項的陣列`);
  const out = [];
  for (const [i, m] of v.entries()) {
    if (!m || (m.role !== 'user' && m.role !== 'assistant')) throw new BadRequest(`${name}[${i}].role 必須是 user 或 assistant`);
    const content = str(m.content, `${name}[${i}].content`, { max: 8_000 }).trim();
    if (!content) continue;
    if (out.length && out.at(-1).role === m.role) out.at(-1).content += `\n${content}`;
    else out.push({ role: m.role, content });
  }
  while (out.length && out[0].role !== 'user') out.shift();
  return out;
};
