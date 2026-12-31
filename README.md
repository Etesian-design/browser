# Etesian Browser

The web browser of Etesian for Android phones. Under its icon it is simply called Browser.

## What this is based on

Etesian Browser is based on Firefox for Android and Mozilla's open source GeckoView engine.
**Etesian Browser and Etesian are not officially associated with Mozilla or its products.** Mozilla doesn't make, support
or endorse it: please report problems with this app here, not to Mozilla.

<!-- version -->
This version is based on Firefox for Android 162.0.2 ([Mozilla's source](https://github.com/mozilla-firefox/firefox/tree/FIREFOX-ANDROID_162_0_2_RELEASE)).
<!-- /version -->

The engine is Mozilla's own ready build, unchanged. The app around it is built from Mozilla's source with the few small
changes in [`patches/`](patches) and the name and icon in [`brand/`](brand). There is no copy of Firefox's source here.

## What we change

<!-- changes -->
- It has its own name, icon and app id, and Mozilla's names, logos and drawings are taken out. Private browsing has a neutral sign.
- Usage data, crash reports, studies and remote changes by Mozilla are off, and so are the welcome pages that ask about them.
- Sponsored shortcuts, stories and Mozilla's VPN offer are off.
- Settings for what is switched off, and Mozilla's choice of app icons, are hidden.
- The About page is short: what the app is based on, and links to our own pages instead of Mozilla's.
- It looks like the rest of Etesian: colours, corners, thin titles, switches, the menu's sign, and squircles for buttons and site icons.
- Page summaries (shaking the phone) are off: they need Mozilla's own service.
- It asks which search engine to use at the first start, with none chosen beforehand.
- Searches carry no partner codes, for any search engine of Mozilla's list.
- On a phone, Back, Refresh, Bookmarks and the menu are in a toolbar at the bottom, under the address field.
- The start page is a list of your own sites in large type, with your bookmarks. No site is put there beforehand.
- In a desktop window and on a large screen, the address field and the tools are at the top and stay there.
- A keyboard has the usual shortcuts: Ctrl+T, W, L, R, F, Tab and Shift+Tab. Websites that use these keys themselves don't get them.
- The phone's backup can take your bookmarks, history, shortcuts, search engines and settings, only where the phone encrypts it first. Passwords, cards, cookies and the account stay out.
<!-- /changes -->

What works less well than in Firefox:

<!-- missing -->
- Websites can't send notifications while the app is closed: that needs Mozilla's key for Google's message service.
- Passkeys may not work: Google and password apps only accept browsers on their own lists.
- Mozilla can't switch off a faulty part from afar, as it can in Firefox; a correction comes with the next version.
- Dangerous sites are checked with the key inside Mozilla's ready-made engine, which is Mozilla's and could stop working for us.
- A new version comes after Mozilla's, once it has been built and tested.
<!-- /missing -->

Pages, security and the engine are Mozilla's work, and so is most of what you see. [`PRIVACY.md`](PRIVACY.md) says
whom the app talks to.

## Source code

Everything the app is made of is public:

- Mozilla's source of the release above, at the link under "What this is based on".
- Our changes to it, in [`patches/`](patches), and our own files, in [`brand/`](brand).
- Mozilla's engine is built from the same source, by Mozilla.

Each of our releases has a tag here with the same number, and [Building](#building) says how to make the app from these.

## Versions

A release has Mozilla's number, so it is plain which security corrections are in it: `162.0.2` is made from Firefox
162.0.2, and `162.0.2-2` is a second one from the same Firefox with a change of our own. Every two hours GitHub looks for
a new Firefox, and if every patch applies and the build passes its checks, our release follows the same day by itself.
Each release has an APK for phones (`EtesianBrowser-<version>-arm64.apk`) and one for PCs and emulators (`-x86_64.apk`),
signed with the Etesian app key, with a SHA-256 file beside each. The two `-rom.zip` files are the same app for the
Etesian ROM, which needs its libraries uncompressed; there is no reason to download them for a phone.

## Building

Needed: JDK 25, Python 3, git, and `ANDROID_HOME` with `platforms;android-37.2` and `build-tools;37.0.0`; about 9 GB on
the disk and 8 GB of memory.

```
tools/fetch.sh        # Mozilla's source at the release in upstream.lock, with the patches
tools/build.sh        # the APKs, in work/apk
```

`BROWSER_WORK=/some/folder` puts the source and the build somewhere else than `work/`.

## Changing the app

- A change to Mozilla's code: run `tools/fetch.sh`, change the files in `work/src`, then `tools/regen.sh <patch name>`.
  Say what it does in `changes.txt` and run `tools/check-docs.py --write`.
- Names, icon and pictures: `brand/`. `tools/brand.py` writes the texts and pictures that replace Mozilla's.
- The look: the colours are in `brand/colors.txt`, one line for each role with light, dark and private browsing; the few
  others are in `brand/res`. The toolbar is drawn in `brand/kotlin/compose-browser-toolbar`, the start page is
  `brand/kotlin/app/EtesianHomepage.kt`, and the layout for desktop windows is decided in `EtesianWindow.kt` beside it.
  The patches only connect them.
- Code of our own: `brand/kotlin`, with a folder for each of Mozilla's modules that gets some. The page that asks for the
  search engine is `app/SearchChoice.kt`; what stays in a search address is listed in `feature-search/NoPartnerCodes.kt`.
- Commits follow [Conventional Commits](https://www.conventionalcommits.org): `feat` and `fix` make a release. `npm install`
  sets up the hook that checks them, and `tools/test-scripts.sh` tests the scripts that the workflows decide with.
- The keyboard shortcuts: `tools/test-keys.py <emulator>` tries them on an emulator with the app. It closes its tabs.
- A newer Firefox: `tools/upstream.sh` finds it, checks that the patches apply and writes it into `upstream.lock`.

## Licence

[Mozilla Public License 2.0](LICENSE), as Firefox. [`NOTICE`](NOTICE) names what comes from others. Firefox and Mozilla
are trademarks of the Mozilla Foundation, named here only to say what the app is based on.
