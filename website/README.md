# ironcue.app

Static website for Ironcue: home, privacy policy, terms, account/data deletion and support.

- Edit `build.py` (facts at the top in `CONFIG`, page text below), then run `python3 build.py` and commit the generated HTML.
- Hosted on Cloudflare Pages from the `website/` folder of this repo: no build command, root directory `website`, output directory `/`. Every push to `main` goes live.
- `_headers` sets security headers; fonts are Plus Jakarta Sans (SIL Open Font License, see `assets/OFL.txt`).

The policies are drafts based on the app's in-app text and have not been reviewed by a lawyer.
