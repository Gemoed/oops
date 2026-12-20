<p class="oops-legal-meta"><strong>Effective Date:</strong> December 21, 2026 · <strong>Last Updated:</strong> December 21, 2026<br><strong>Operator:</strong> Oops Project (by Gemoed) · <strong>Contact:</strong> <a href="mailto:oopsbrowser@proton.me">oopsbrowser@proton.me</a></p>

This Privacy Policy explains what the Oops Android browser and the Oops website at `https://gemoed.github.io/oops/` do with information. It is written in plain English so you can see exactly where your data stays and when a request leaves your device.

## 1. Privacy at a Glance (Plain-English Summary) {#privacy-summary}

- **No accounts.** Oops has no sign-up, login, profile, or subscription.
- **No tracking.** Oops does not include analytics, telemetry, crash-reporting SDKs, advertising SDKs, or behavioral profiling.
- **No ads.** Oops serves no advertising and does not sell or share personal information.
- **Local-only browsing data.** Tabs, history, bookmarks, preferences, and downloads are stored on your device, not in a server database controlled by Oops Project.
- **Direct connections.** When you visit a site, run a search, or update bundled extensions, your device connects directly to the relevant destination. Oops Project does not proxy your browsing.
- **Cloud backup is off by default.** Android cloud backup and device-to-device transfer are disabled for Oops app data.

## 2. Information We Do Not Collect or Sell {#privacy-no-collection}

Oops Project does not collect, store, or sell personal information about how you browse. In particular:

- We do not build behavioral profiles or track activity across other apps or websites.
- We do not serve cross-context targeted advertising and do not sell or share personal information to data brokers or advertisers.
- We do not embed analytics, telemetry, crash-reporting SDKs, or advertising SDKs in the Oops Android app.
- We do not place cookies, analytics beacons, tracking pixels, or third-party tracking scripts on the Oops website.
- We do not require an email address, phone number, or account to download or use Oops.

Because Oops Project operates no user accounts and no central browsing database, the maintainers do not hold your browsing history or other local app data.

## 3. Data Stored Locally on Your Device {#privacy-local-storage}

Oops stores the information needed to run a browser directly on your Android device, including:

- Open tabs and tab previews
- Browsing history
- Bookmarks and archived tabs
- Recent searches
- Downloads and download records
- App preferences and settings
- Site permissions you grant (for example, camera, microphone, or location for a specific site)
- Extension state for the bundled extensions

This information stays in the app's private on-device storage. **Android cloud backup and device transfer are disabled by default** for Oops app data, so Oops does not copy your browsing data to Google cloud backup or transfer it to another device through Android backup services.

## 4. Network Requests Triggered Directly From Your Device {#privacy-network}

Oops is a browser, so it must send network requests to load the pages and services you choose to use. These requests come directly from your device, not through Oops Project servers.

| Destination | What is sent | Why |
| --- | --- | --- |
| Websites you choose to visit | Standard HTTP/HTTPS request data such as your IP address, requested URL, and browser headers | To load the pages, scripts, styles, and media you request |
| Your selected search provider | Your search query and standard request metadata | To return search results when you search or request live suggestions. Oops supports Google, DuckDuckGo, Kagi, Brave, or a custom search URL you enter |
| Remote `!bang` shortcut catalog (`https://services.helium.imput.net/bangs.json`) | A standard anonymous network request to fetch the shortcut catalog; Oops does not attach an account identifier | To keep remote `!bang` shortcuts available. Oops Project does not operate this catalog |
| Favicons and page assets | Requests to the websites you visit and their asset hosts | To display site icons, images, and other page resources |
| Bundled extension filter lists and updates | Standard network requests to the update locations configured for uBlock Origin and Dark Reader | To fetch ad-blocking filter lists, cosmetic rules, and dark-mode updates |

Each third-party destination (a website, search provider, the `!bang` catalog host, or an extension update host) handles requests under its own privacy policy. Oops Project does not control those services and does not receive a copy of your browsing through them.

## 5. Optional Device Permissions & OS Integrations {#privacy-permissions}

Oops requests Android permissions only when a feature or website needs them. You can decline or revoke permissions in Android settings, and site-specific prompts can be denied per site.

- **Camera:** requested when a website asks for camera access, such as for a QR scanner or file upload; only granted per site and when you approve the prompt.
- **Microphone:** requested when a website asks for audio input or when you use voice search; only granted per site and when you approve the prompt.
- **Location:** requested when a website asks for location; only granted per site and when you approve the prompt.
- **Notifications:** requested only when you enable downloads or other features that show progress notifications.
- **Clipboard:** read or written only after a user-initiated action, such as copying a link or pasting into the address bar.
- **Voice Search:** voice input is delegated to the Android operating system's speech recognizer and is handled under the policy of your device's speech provider.
- **Private-Mode Screenshot Detection:** Oops uses Android's `DETECT_SCREEN_CAPTURE` callback strictly to show a local warning when a screenshot is taken in private mode. No screenshot image is uploaded or stored by Oops Project.

## 6. This Website & Static Hosting {#privacy-website}

The Oops website is a static site hosted on GitHub Pages. Oops Project does not add cookies, tracking scripts, analytics beacons, external web-font CDNs, or third-party embeds to this website. Your browser loads pages and styles directly from the `gemoed.github.io` site, and a light/dark theme preference may be saved in your browser's `localStorage` only when you use the theme toggle.

GitHub Pages, as the hosting provider, may process standard server access logs such as IP addresses, request timestamps, and user-agent strings to operate and secure the service. Those logs are governed by GitHub's privacy statement: [GitHub General Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).

## 7. Direct Communications {#privacy-communications}

If you email `oopsbrowser@proton.me`, Oops Project uses your email address and the contents of your message only to respond to you and resolve your request. Please do not send passwords, sensitive personal data, or private browsing URLs unless they are strictly needed for your request.

If you open a public GitHub Issue, your GitHub username and issue content are public. **Never post passwords, authentication tokens, sensitive personal data, or private URLs in public GitHub Issues.**

## 8. Data Retention, Deletion & Privacy Rights {#privacy-rights}

Oops Project operates no central database and no user accounts, so the maintainers hold no browsing data to access, export, or erase.

- **Local app data:** To delete everything Oops stores on your device, use **Clear browsing data** in the app or uninstall Oops. Uninstalling removes the app's private local data, subject to Android's own backup settings. Because cloud backup is disabled by default, Oops Project does not keep a copy.
- **Email correspondence:** You may request deletion of email correspondence at any time by writing to `oopsbrowser@proton.me`. We will delete correspondence that is no longer needed to handle your request or meet a legal obligation.
- **Privacy rights:** Depending on where you live, you may have rights to access, correct, delete, restrict, or object to processing of your personal information, and to appeal or complain to a local authority. Because Oops Project does not maintain accounts or central personal data, there is generally no stored profile for us to retrieve; the most direct way to exercise control over local browsing data is to clear it in the app or uninstall Oops. You can still contact us with any privacy question or request.

## 9. Do Not Track & Global Privacy Signals {#privacy-dnt}

Oops does not track you and does not sell or share your personal information, regardless of whether your browser or device sends a Do Not Track signal or another global privacy preference.

## 10. Children's Privacy {#privacy-children}

Oops is not directed at children under 13, or under 18 where a higher local minimum-age threshold applies (including under India's data-protection framework). Oops has no account registration and does not knowingly collect personal information from children. If you believe a child has sent personal information to `oopsbrowser@proton.me`, contact us so we can delete it.

## 11. Security & Limitations {#privacy-security}

Oops includes privacy and security features such as HTTPS-Only mode, tracking protection, private-mode tab isolation, optional private screenshot blocking, Android's app sandbox, and disabled Android cloud backups. We also limit what the app stores and avoid third-party tracking SDKs.

No software or internet transmission can guarantee 100% security. Websites you visit, your device operating system, your network, and third-party services can have their own vulnerabilities. Keep your Android device updated, use a screen lock, and be cautious about entering sensitive information into websites you do not trust.

## 12. International Transfers {#privacy-international}

Oops Project does not maintain a central service that transfers your browsing data internationally. This section applies to:

- **Direct third-party services** you visit or select, such as websites, search providers, the `!bang` catalog host, and extension update hosts, which process requests under their own policies and in their own locations.
- **Email correspondence** you send to `oopsbrowser@proton.me`, which is encrypted and hosted by Proton and may be processed in the locations where Proton operates.

## 13. Updates & Contact {#privacy-updates}

We may update this Privacy Policy to reflect changes to Oops or applicable law. When we do, we will publish the revised policy on this page and update the **Last Updated** date above. Continued use of Oops or this website after an update means the revised policy applies to future activity.

### Contact {#privacy-contact}

Questions, privacy requests, and deletion requests can be sent to [oopsbrowser@proton.me](mailto:oopsbrowser@proton.me). Oops Project is operated by Gemoed and its source code is available at [https://github.com/Gemoed/oops](https://github.com/Gemoed/oops).
