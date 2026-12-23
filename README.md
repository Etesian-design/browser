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
- It has its own name, icon and app id, and Mozilla's names, logos and drawings are taken out.
- Usage data, crash reports, studies and remote changes by Mozilla are off, and so are the welcome pages that ask about them.
- Sponsored shortcuts, stories and Mozilla's VPN offer are off.
- Settings for what is switched off, and Mozilla's choice of app icons, are hidden.
- The About page says what the app is based on.
<!-- /changes -->

What works less well than in Firefox:

<!-- missing -->
- Websites can't send notifications while the app is closed: that needs Mozilla's key for Google's message service.
- Passkeys may not work: Google and password apps only accept browsers on their own lists.
- The browser doesn't know which country you are in, so it doesn't choose a search engine by country.
- Mozilla can't switch off a faulty part from afar, as it can in Firefox; a correction comes with the next version.
- A new version comes after Mozilla's, once it has been built and tested.
<!-- /missing -->

Pages, security and the engine are Mozilla's work, and so is most of what you see. The same lists are in the app, under
Settings, About.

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
- A newer Firefox: `tools/upstream.sh` finds it, checks that the patches apply and writes it into `upstream.lock`.

## Licence

[Mozilla Public License 2.0](LICENSE), as Firefox. [`NOTICE`](NOTICE) names what comes from others. Firefox and Mozilla
are trademarks of the Mozilla Foundation, named here only to say what the app is based on.
