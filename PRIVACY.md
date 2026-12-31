# Privacy notice

Etesian Browser has no account, no advertising and no server of its own. We, the people who make it, receive nothing
from it: no usage data, no crash reports, no addresses you visit. If you write to us on GitHub, GitHub shows us what you
write there.

A browser talks to many others on your behalf, and some of them learn something about you, at least your IP address.
This page says which ones.

## On your phone

History, bookmarks, passwords, open tabs, cookies and settings are kept in the app, on your phone. Removing the app
removes them. Pages opened in a private tab leave no history or cookies behind once all private tabs are closed.
If the backup of your phone is on, it takes bookmarks, history, shortcuts, search engines and settings, but only where the
phone encrypts the backup before it leaves. Passwords, cards, cookies, open tabs and a Mozilla account are never in it.
Where the backup goes is up to you and your phone.
If the app crashes, it keeps a report in its own storage on the phone. It is not sent.

## The pages you open

Every website sees your IP address and what its page asks your browser for, as with any browser. Websites follow their
own privacy rules. Known trackers are blocked by the engine's tracking protection, which you can set under Settings.

## Searching

The first time you start the app or search, it asks which search engine you want. Nothing is searched and nothing you
type is sent to a search engine before you have chosen. To show the engines used in your country, the app reads the
country from the phone's SIM card, mobile network or language; it does not send it anywhere.

What you search for goes to the search engine you have chosen. While you type in the address bar, what you type goes to
it too, so that it can suggest searches. You can turn this off under Settings, Search; it is off in private tabs unless
you allow it. The list of search engines comes from Mozilla. The app takes out the codes in it that tell a search engine
which partner sent you. Google's suggestions need the word "firefox" in the request, as the name of the form the answer
comes in; searches don't have it. When you search by voice, the speech service of your phone (often Google's)
turns what you say into text.

## Mozilla

The app is built on Mozilla's Firefox and uses these services of Mozilla, which see your IP address. Mozilla's own
[privacy notice](https://www.mozilla.org/privacy/firefox/) says what Mozilla does with that.

| Service | What for | When |
|---|---|---|
| Settings and signatures (`firefox.settings.services.mozilla.com`, `content-signature-2.cdn.mozilla.net`) | Lists the browser needs: search engines, certificates that are no longer valid, dangerous add-ons, tracker lists | From the first start, then regularly |
| Attachments (`firefox-settings-attachments.cdn.mozilla.net`) | The larger files of those lists, such as the pictures of search engines | From the first start, then when they change |
| Icons of well-known websites (`prod-images.merino.prod.webservices.mozgcp.net`) | Sharp icons for top sites and tabs. Which icon is asked for shows which well-known site you have there | When such an icon is first shown |
| Add-ons (`addons.mozilla.org`) | The add-on list, installing and updating | When you open Extensions, and regularly for the add-ons you have |
| Translation (Mozilla's settings service) | The language files. The page is translated on your phone and not sent | When you translate a page |
| Mozilla account (`accounts.firefox.com`, `firefox.com`) | Carries your bookmarks, history, tabs and passwords to your other devices, encrypted so that Mozilla can't read them | Only if you sign in |

Help links inside the app open pages on Mozilla's support website.

## Dangerous websites

The browser warns you about websites known to be dangerous. For this the engine uses Google's Safe Browsing service with
the key inside Mozilla's ready-made engine. It downloads lists and compares the addresses on your phone. When an address
looks like one on the lists, a short piece of a scrambled form of it is sent to Google to ask for the details, not the
address itself. There is no switch for this in the app yet.

## What we have switched off

Mozilla's usage data, crash reports, studies and remote experiments, sponsored shortcuts and stories, page summaries, and
Mozilla's VPN offer. `changes.txt` has the whole list.

## Permissions

The app asks for the camera, the microphone, your location or your files only when a website or something you do needs
it, and you can say no.

## Changes and questions

This file's history on GitHub shows every change to it. Questions: https://github.com/Etesian-design/browser/issues
