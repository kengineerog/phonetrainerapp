# IMA Trainer website

Static marketing and documentation site for IMA Trainer. No build step, no
dependencies, no trackers and no external requests.

## Host it

Upload the contents of this folder (`index.html`, `styles.css`) to any static
host: GitHub Pages, Cloudflare Pages, Netlify, an S3 bucket or any web server.
`index.html` is the entry point. All links to the repository and its
documentation use absolute GitHub URLs, so the folder works on its own.

## Files

- `index.html`: the page (semantic HTML, inline SVG icons and favicon data URI)
- `styles.css`: one stylesheet with the dark instrument palette, layout,
  responsive rules and reduced-motion handling

## Local preview

Open `index.html` directly in a browser, or serve the folder:

```bash
python -m http.server 8000 --directory website
```

## Content accuracy

Numbers and claims come from the repository specification and docs
(`README.md`, `docs/PROJECT_STATUS.md`, `docs/FEATURES.md`,
`docs/ARCHITECTURE.md`, `docs/TESTING.md`). Update this site when those change.
