import fs from "node:fs/promises";
import path from "node:path";
import crypto from "node:crypto";

export async function readJson(filePath) {
  return JSON.parse(await fs.readFile(filePath, "utf8"));
}

export async function ensureDir(dirPath) {
  await fs.mkdir(dirPath, { recursive: true });
}

export async function writeJson(filePath, data) {
  await ensureDir(path.dirname(filePath));
  await fs.writeFile(`${filePath}.tmp`, `${JSON.stringify(data, null, 2)}\n`, "utf8");
  await fs.rename(`${filePath}.tmp`, filePath);
}

export async function writeText(filePath, text) {
  await ensureDir(path.dirname(filePath));
  await fs.writeFile(`${filePath}.tmp`, text, "utf8");
  await fs.rename(`${filePath}.tmp`, filePath);
}

export function contentHash(textOrBuffer) {
  return `sha256:${crypto.createHash("sha256").update(textOrBuffer).digest("hex")}`;
}

export async function fetchText(url, { encoding = "utf-8", snapshotPath } = {}) {
  try {
    const response = await fetch(url, { headers: { "User-Agent": "Mozilla/5.0 subwaybell-data-generator" } });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const buffer = Buffer.from(await response.arrayBuffer());
    if (snapshotPath) {
      await ensureDir(path.dirname(snapshotPath));
      await fs.writeFile(snapshotPath, buffer);
    }
    return {
      text: decodeBuffer(buffer, encoding),
      hash: contentHash(buffer),
      fromSnapshot: false,
      fetchedAt: new Date().toISOString(),
    };
  } catch (error) {
    if (!snapshotPath) throw error;
    const buffer = await fs.readFile(snapshotPath);
    return {
      text: decodeBuffer(buffer, encoding),
      hash: contentHash(buffer),
      fromSnapshot: true,
      fetchedAt: new Date().toISOString(),
      error: String(error.message || error),
    };
  }
}

function decodeBuffer(buffer, encoding) {
  if (encoding === "mixed") {
    const utf8 = new TextDecoder("utf-8").decode(buffer);
    if (!utf8.includes("\uFFFD")) return utf8;
    return new TextDecoder("gb18030").decode(buffer);
  }
  return new TextDecoder(encoding).decode(buffer);
}
