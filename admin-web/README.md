# SOHAN DIAMOND STORE — Separate Web Admin Control Panel

This directory contains the **separate Web Admin Control Panel** connected to the **exact same Cloud Firestore database** as the customer Android app:

- **Firebase Project ID**: `gen-lang-client-0125384767`
- **Firestore Database ID**: `ai-studio-android-sohanspa-8926832b-98e9-45cb-9f1f-b015db83f3f0`
- **Verified Owner Account**: `singer.sohanbd@gmail.com`
- **VertexBazaar Secret Name**: `VERTEXBAZAAR_API_KEY` (stored strictly in Google Cloud Secret Manager; never inside `admin-web/`, APK, GitHub, or Firestore)

## One Database, Two Separate Systems
- **Customer Android App** (`app/`): Opens directly to the free **SOHAN DIAMOND STORE** storefront. Customers sign in with Google to verify their BIGO ID (via `Bigo Live#134` Cloud Function), submit bKash/Nagad/Rocket TrxID, track diamond order status, and receive notifications.
- **Web Admin Panel** (`admin-web/`): Owner/admin web console for **Diamond Orders** (payment verification, manual Processing / Complete / Reject actions, customer notifications), **Diamond Packages & Pricing** (global/individual margins in BDT, active/stock toggles, **VertexBazaar Price Sync** calling `syncBotxDiamondPrices`), plus all preserved systems (Users, Live Monitoring, Legacy Payments, Subscription Plans, Payment Methods, Announcements, Settings, Admin Roles, and immutable Audit Logs).

## How to Run / Deploy the Admin Website
1. In **Firebase Console → Authentication → Settings → Authorized domains**, add your hosting domain (or `localhost` for local testing).
2. Host `admin-web/` on **Firebase Hosting**, Vercel, Netlify, or any HTTPS static host (no build step required):
   ```bash
   npx serve admin-web
   ```
   Or deploy via Firebase CLI:
   ```bash
   firebase deploy --only hosting
   ```
3. Open the site and sign in with **`singer.sohanbd@gmail.com`**.
4. Click **Initialize Defaults** once in the header to create Monthly / 3 Months / 6 Months / Yearly plans, bKash / Nagad / Rocket payment methods, and global settings.
5. Immediately update your real **bKash / Nagad / Rocket** Personal numbers inside **Payment Methods**.

## Security Note
No admin password is stored in source code or the Android APK. Access is enforced server-side by `firestore.rules` (`request.auth.token.email == 'singer.sohanbd@gmail.com' && request.auth.token.email_verified == true` or active entries in `/admin_users/{uid}`).

## Platform Note
This AI Studio environment provisions **Cloud Firestore Enterprise** + **Firebase Auth (Google Sign-In)** automatically rather than a hosted PostgreSQL/Node.js server. All 12 requested data entities (`users`, `user_devices`, `login_sessions`, `subscription_plans`, `payment_methods`, `payments`, `subscriptions`, `announcements`, `app_settings`, `admin_users`, `admin_activity_logs`, plus per-user `shortcuts`) are modeled and secured directly in Firestore so both the Android app and Admin Website share one live real-time database.
