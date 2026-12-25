import { z } from 'zod'

// The server sends a strict Content-Security-Policy without 'unsafe-eval'. Zod's optional JIT probes for
// `new Function` on first use, which the browser reports as a CSP violation; jitless mode skips the probe.
z.config({ jitless: true })
