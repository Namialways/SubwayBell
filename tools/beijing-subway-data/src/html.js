export function extractTables(html) {
  return html.match(/<table[\s\S]*?<\/table>/gi) || [];
}

export function extractRows(tableHtml) {
  return (tableHtml.match(/<tr[\s\S]*?<\/tr>/gi) || []).map(extractCells);
}

export function extractCells(rowHtml) {
  return [...rowHtml.matchAll(/<t[dh]([^>]*)>([\s\S]*?)<\/t[dh]>/gi)].map((match) => ({
    text: cleanText(match[2]),
    colspan: Number(match[1].match(/colspan=["']?(\d+)/i)?.[1] || 1),
  }));
}

export function cleanText(raw) {
  return decodeEntities(
    raw
      .replace(/<br\s*\/?>/gi, " ")
      .replace(/<[^>]+>/g, "")
      .replace(/\u00a0/g, " ")
      .replace(/\s+/g, " ")
      .trim(),
  );
}

export function decodeEntities(value) {
  return value
    .replace(/&nbsp;|&ensp;|&emsp;/g, " ")
    .replace(/&mdash;/g, "——")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&#(\d+);/g, (_, code) => String.fromCharCode(Number(code)))
    .trim();
}

export function normalizeStationName(name) {
  return cleanText(name)
    .replace(/[（(].*?[）)]/g, "")
    .replace(/[＊*]+/g, "")
    .trim();
}

export function tableTitle(tableHtml) {
  const firstColspanCell = tableHtml.match(/<t[dh][^>]*colspan=["']?\d+["']?[^>]*>([\s\S]*?)<\/t[dh]>/i);
  if (firstColspanCell) return cleanText(firstColspanCell[1]);
  return extractRows(tableHtml)[0]?.[0]?.text || "";
}
