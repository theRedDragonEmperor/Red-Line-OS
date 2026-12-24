/**
 * RedLine OS — Zero-Account Automatic Feedback Proxy (Cloudflare Worker)
 *
 * Accepts POST JSON from RedLine OS Android app:
 *   { "category": "Bug Report" | "Feature Request" | "UI / Audio Feedback",
 *     "title": "...",
 *     "markdown": "| `rider-xxxx` | ... |" }
 *
 * Commits the formatted row directly into FEEDBACK_AND_SUGGESTIONS.md on `main`
 * using a server-side GitHub token secret (NEVER embedded in the public APK).
 */

const REPO_OWNER = "theRedDragonEmperor";
const REPO_NAME = "Red-Line-OS";
const TARGET_FILE = "FEEDBACK_AND_SUGGESTIONS.md";
const TARGET_BRANCH = "main";

const SECTION_MAP = {
  "Bug Report": "## 2. Bug Reports & Glitches",
  "UI / Audio Feedback": "## 3. UI, Ergonomics & Audio Feedback",
  "Feature Request": "## 4. Feature Suggestions & Future Ideas",
};

const MAX_TITLE_LEN = 160;
const MAX_MARKDOWN_LEN = 900;

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    },
  });
}

function encodeBase64Utf8(str) {
  const bytes = new TextEncoder().encode(str);
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function decodeBase64Utf8(b64) {
  const clean = b64.replace(/[\r\n]/g, "");
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return new TextDecoder().decode(bytes);
}

function insertRow(currentMd, sectionHeader, row) {
  if (!currentMd.includes(sectionHeader)) {
    return `${currentMd.trimEnd()}\n\n${sectionHeader}\n\n${row}\n`;
  }
  const secIdx = currentMd.indexOf(sectionHeader);
  const sepIdx = currentMd.indexOf("| :--- |", secIdx);
  const lineEnd = sepIdx !== -1 ? currentMd.indexOf("\n", sepIdx) : -1;
  if (lineEnd !== -1) {
    return currentMd.slice(0, lineEnd + 1) + row + "\n" + currentMd.slice(lineEnd + 1);
  }
  return currentMd.replace(sectionHeader, `${sectionHeader}\n${row}`);
}

async function appendToGitHub(token, category, title, row) {
  const url = `https://api.github.com/repos/${REPO_OWNER}/${REPO_NAME}/contents/${TARGET_FILE}`;
  const headers = {
    Authorization: `Bearer ${token}`,
    Accept: "application/vnd.github+json",
    "User-Agent": "RedLineOS-Feedback-Worker",
    "Content-Type": "application/json",
  };

  for (let attempt = 0; attempt < 2; attempt++) {
    const getRes = await fetch(`${url}?ref=${TARGET_BRANCH}`, { headers });
    if (!getRes.ok) {
      throw new Error(`GitHub GET failed: ${getRes.status}`);
    }
    const fileData = await getRes.json();
    const currentMd = decodeBase64Utf8(fileData.content);
    const updatedMd = insertRow(currentMd, SECTION_MAP[category], row);

    const putRes = await fetch(url, {
      method: "PUT",
      headers,
      body: JSON.stringify({
        message: `feedback(${category.toLowerCase()}): ${title}`,
        content: encodeBase64Utf8(updatedMd),
        sha: fileData.sha,
        branch: TARGET_BRANCH,
      }),
    });

    if (putRes.ok) return true;
    // Retry once on SHA conflict (409) when two riders submit simultaneously
    if (putRes.status !== 409) {
      throw new Error(`GitHub PUT failed: ${putRes.status}`);
    }
  }
  throw new Error("SHA conflict after retry");
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return jsonResponse({ ok: true });
    }
    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }
    if (!env.GITHUB_TOKEN) {
      return jsonResponse({ error: "Server missing GITHUB_TOKEN secret" }, 500);
    }

    let payload;
    try {
      payload = await request.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON" }, 400);
    }

    const category = String(payload?.category ?? "").trim();
    const title = String(payload?.title ?? "").replace(/[\r\n|]+/g, " ").trim().slice(0, MAX_TITLE_LEN);
    const rawRow = String(payload?.markdown ?? "").replace(/[\r\n]+/g, " ").trim().slice(0, MAX_MARKDOWN_LEN);

    if (!SECTION_MAP[category]) {
      return jsonResponse({ error: "Invalid category" }, 400);
    }
    if (!title || !rawRow.startsWith("|") || !rawRow.endsWith("|")) {
      return jsonResponse({ error: "Invalid feedback payload" }, 400);
    }

    try {
      await appendToGitHub(env.GITHUB_TOKEN, category, title, rawRow);
      return jsonResponse({ ok: true, saved: true });
    } catch (err) {
      return jsonResponse({ ok: false, error: String(err?.message ?? err) }, 502);
    }
  },
};
