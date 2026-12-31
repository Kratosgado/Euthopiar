# Privacy Policy for Euthopiar

**Last updated:** November 6, 2026

**Euthopiar** is an open-source, client-side Android application designed for media discovery, personal watchlist management, and viewing history tracking. We value your privacy and are committed to transparency.

---

## 1. Information Collection & Storage
* **Zero Personal Data Collection:** Euthopiar does not collect, log, track, or transmit your personal information, IP addresses, or browsing history to any centralized or private servers.
* **On-Device Storage:** All preferences, cached metadata, and local watch progress remain stored strictly on your local device storage.
* **Open Source Transparency:** The entire source code of Euthopiar is publicly available on [GitHub](https://github.com/TheARCreactorGUY/Euthopiar).

---

## 2. Third-Party Integrations & Authentication
Euthopiar allows users to optionally connect third-party tracking services to synchronize their media watchlists and scrobbles:

### A. MDBList Integration
* **Authentication:** You paste your personal MDBList API key (from mdblist.com/preferences). Euthopiar never sees your MDBList password.
* **Credentials Security:** The API key is stored locally on your device in app preferences and is excluded from configuration backups.
* **Data Transmission:** Scrobbles, watchlist, watch history, resume points and ratings are sent directly from your device to MDBList (`https://api.mdblist.com`).
* **Disclaimer:** *Euthopiar uses MDBList but is not endorsed or certified by MDBList.*

### B. Nuvio Sync (optional)
* **Authentication:** Sign in with the email and password of a Nuvio account on the server you choose (the official `api.nuvio.tv` or a self-hosted server). The session token is stored locally.
* **Data Transmission:** Library, watch progress, watched items, addons and settings are exchanged directly between your device and the Nuvio server you selected.

### C. Skip times
* **Data Transmission:** While an episode plays, its IMDb id, season and episode number are sent to IntroDB (`https://api.introdb.app`) to look up recap, intro and credits times. Anime episodes are also looked up on AniSkip by title. No account or key is used.

---

## 3. Revoking Access
You can disconnect third-party integrations at any time:
1. **Inside the App:** Navigate to **Settings > Integrations** and tap **Disconnect**. This instantly deletes your stored access tokens from the device.
2. **From the Service:** You can revoke Euthopiar's access by deleting the API key in your [MDBList preferences](https://mdblist.com/preferences/) or by signing out of your Nuvio account.

---

## 4. Contact & Inquiries
If you have questions or feedback regarding this privacy policy, please open an issue on our [GitHub Issues](https://github.com/TheARCreactorGUY/Euthopiar/issues) page.
