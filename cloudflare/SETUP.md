# RedLine OS — Auto-Feedback Setup (Zero GitHub Account Needed for Riders)

Anyone using RedLine OS can submit feedback, bug reports, or feature ideas directly into `FEEDBACK_AND_SUGGESTIONS.md` **without a GitHub account** and **without embedding any token inside the APK**.

## 1. Create a Fine-Grained GitHub Token (for the server only)
1. Go to GitHub → **Settings → Developer settings → Personal access tokens → Fine-grained tokens**.
2. Set repository access to **Only select repositories → `Red-Line-OS`**.
3. Under **Permissions → Repository permissions → Contents**, set **Read and write**.
4. Copy the token (keep it private!).

## 2. Deploy the Free Cloudflare Worker
```bash
cd cloudflare
npx wrangler login
npx wrangler deploy
npx wrangler secret put GITHUB_TOKEN
```
Paste your GitHub fine-grained token when prompted. Cloudflare will print your Worker URL, e.g.:
```text
https://redline-os-feedback.<your-subdomain>.workers.dev
```

## 3. Wire the URL into GitHub Actions (and optional local builds)
1. In GitHub repo **Settings → Secrets and variables → Actions → Repository secrets**, add:
   - **Name:** `FEEDBACK_ENDPOINT_URL`
   - **Value:** `https://redline-os-feedback.<your-subdomain>.workers.dev`
2. Optionally add the same line to your local git-ignored `local.properties`:
   ```properties
   FEEDBACK_ENDPOINT_URL=https://redline-os-feedback.<your-subdomain>.workers.dev
   ```

> Never put `GITHUB_FEEDBACK_TOKEN` inside GitHub Actions for public APK builds — keep the token strictly inside Cloudflare Worker secrets.
