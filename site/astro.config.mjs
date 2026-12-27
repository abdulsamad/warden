// @ts-check
import { defineConfig } from 'astro/config';

export default defineConfig({
  site: 'https://warden.abdulsamad.dev',
  // Minifying drops the spaces between a line break and a link ("by<a>"). The page is small and
  // Cloudflare compresses it anyway.
  compressHTML: false,
  // No Markdown here, and Shiki's inline styles would break the CSP.
  markdown: { syntaxHighlight: false },
  security: {
    // A <meta> CSP with hashes for every script and style Astro emits. Directives a <meta> CSP
    // can't carry (frame-ancestors) are sent as headers from public/_headers.
    csp: {
      directives: [
        "default-src 'self'",
        "img-src 'self' data:",
        // The page reads the latest release (version, size, SHA-256) from GitHub's API.
        // Cloudflare Web Analytics reports to its own domain, or to /cdn-cgi/rum on this site,
        // depending on how it is turned on in the dashboard.
        "connect-src 'self' https://api.github.com https://cloudflareinsights.com",
        "object-src 'none'",
        "base-uri 'none'",
        "form-action 'none'",
        "require-trusted-types-for 'script'",
      ],
      // Cloudflare adds its Web Analytics script to the page. No other outside script is allowed.
      scriptDirective: {
        resources: ["'self'", 'https://static.cloudflareinsights.com'],
      },
    },
  },
});
