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

## Updating
Replace `index.html` (and the pictures if they changed) and commit. GitHub Pages republishes by itself.

Sailing Playground™ · A.N.A. d.o.o. · Jezera, Murter, Croatia
