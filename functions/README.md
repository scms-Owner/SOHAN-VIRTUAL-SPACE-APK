# VertexBazaar API — Firebase Cloud Functions Setup

These Cloud Functions keep your **VertexBazaar API Key strictly in Google Cloud Secret Manager** (never inside the Android APK, GitHub repo, or Firestore).

## Allowed Endpoints Only
- `GET https://vertexbazaar.com/api/v1/reseller/products`
- `GET https://vertexbazaar.com/api/v1/reseller/products/{id}`
- `POST https://vertexbazaar.com/api/v1/reseller/player-id-check`

> Order creation, wallet, and automated recharge endpoints are **strictly blocked** in code. All orders, bKash/Nagad/Rocket payments, and manual diamond deliveries happen strictly inside your Firebase app & Admin Panel.

## 1. Prerequisites
- Firebase project: `gen-lang-client-0125384767`
- Named Firestore database: `ai-studio-android-sohanspa-8926832b-98e9-45cb-9f1f-b015db83f3f0`
- Upgrade project to **Blaze (pay-as-you-go)** plan in Firebase Console (required for Secret Manager & outbound HTTPS requests from Cloud Functions).

## 2. Configure API Key in Google Cloud Secret Manager
Run locally with Firebase CLI logged in as the project owner:

```bash
firebase login
firebase use gen-lang-client-0125384767

firebase functions:secrets:set VERTEXBAZAAR_API_KEY
```

> Paste your real VertexBazaar `X-Api-Key` value directly when prompted. **Never** commit it to GitHub or store it in Firestore.

## 3. IP Whitelisting
If VertexBazaar requires IP whitelisting for your reseller key, verify whether your Firebase Cloud Functions region (`asia-south1`) needs a Cloud NAT static egress IP or disable IP restriction in the VertexBazaar partner dashboard.

## 4. Install & Deploy
```bash
cd functions
npm install
cd ..
firebase deploy --only functions
```

Deployed functions (region: `asia-south1`, default product: `Bigo Live#134`):
- `verifyBigoAccount` — verifies BIGO ID via `POST /api/v1/reseller/player-id-check` (defaults to `product_id: "134"`), returns real nickname, saves short-lived server proof in `bigo_verifications/{uid}`.
- `createVerifiedDiamondOrder` — creates an immutable manual order snapshot in Firestore **only** after verifying the `bigo_verifications/{uid}` proof (never calls VertexBazaar order/wallet endpoints).
- `syncBotxDiamondPrices` — admin-only manual trigger for syncing normal customer-facing `price` field (**never** `reseller_price`), matching product `#134` (`Bigo Live`) with fallback to `GET /api/v1/reseller/products/134`.
- `scheduledBotxPriceSync` — automatically runs every 1 hour to keep package prices & stock status synced without altering existing order snapshots.

## 5. Price Verification Note
The sync parser strictly inspects the explicit `"price"` field and **refuses to substitute `"reseller_price"`**. After deploying with your real `VERTEXBAZAAR_API_KEY`, run **Sync Prices** in the Admin Panel and confirm the status message confirms updates from the `"price"` field. If your VertexBazaar account omits `"price"`, the sync safely aborts and reports it.
