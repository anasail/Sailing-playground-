# Sailing Playground

The playable page of the Sailing Playground board game: solo practice, a fleet race against the instructor, and the Ghost race.

## Files
- `index.html` — the whole game (page, rules, game engine, sound). No build step.
- `board.jpg` — the board picture.
- `table.jpg` — the photo used on the page.
- `.nojekyll` — tells GitHub Pages to serve the files as they are.

## Putting it online with GitHub Pages
1. In the repository: Settings → Pages.
2. Under "Build and deployment", Source: "Deploy from a branch". Branch: `main`, folder `/ (root)`. Save.
3. After a minute the site is at `https://<username>.github.io/<repository>/`.

## Using sailingplayground.com
1. Settings → Pages → Custom domain: enter `sailingplayground.com` and save.
2. At the domain registrar add the DNS records GitHub shows on that page (four A records for the bare domain, and a CNAME record for `www` pointing to `<username>.github.io`).
3. When the check turns green, tick "Enforce HTTPS".

## What is different from the version inside Claude
- The online race between players is hidden. It runs on services that only exist inside Claude and needs its own server before it can work here.
- Saved races, the sound setting and the Ghost race best results are kept in the visitor's own browser.
- The committee voice announcement (files `say/*-b.mp3` on the Claude page) is not included yet; until those files are added, only the radio click plays at the start of a race.

## Cards from Lay Line (added 7 Dec 2026)
- **Tactics cards**, held in the hand and won like movement cards (track end, Local knowledge): Cross ahead (sail through one rival boat, which then waits a round), Duck astern (stop one hex short of what blocks you), Quick manoeuvre (one turn without a die), Bear away (a die counts one more or one less; a 6 may become a 7).
- **Circumstance cards**, a third choice on a `?` hex: Squall (up to two hexes straight on), Good coaching (a random tactics card), Calm (everyone rolls one die, the highest sails one boat that far; level rolls all sail, in playing order; not in the solo deck), Gear failure (the boat waits a round unless a card is given up).
- The instructor and the ghosts hold and play the same cards.
- In a race the board leans back a little while the other boats sail and lies flat for your own move.
- The printed rules do not have these cards yet.

## The phone app
`.github/workflows/android-apk.yml` wraps the page with Capacitor and builds `sailing-playground.apk` on every push to `main` or `claude/apk-build`. The file is attached to the run and to the "Latest APK" release.

## Racing on the same Wi-Fi (phone app only, added 7 Dec 2026)
- Menu, "Race on the same Wi-Fi". One phone opens a table and shows a code; the others choose "Join a table" and type it. All phones must be on the same Wi-Fi, or on the hotspot of the phone that opened the table. No internet is needed.
- Two to five skippers, three boats each (two each for five). The tactics and circumstance cards are in play.
- `lan-plugin/` is the small Android plugin that runs the table's server on the phone that opens it. The other phones connect to it from the game page.
- The table lives on the phone that opened it: when that phone leaves, the table closes.

## Updating
Replace `index.html` (and the pictures if they changed) and commit. GitHub Pages republishes by itself.

Sailing Playground™ · A.N.A. d.o.o. · Jezera, Murter, Croatia
