// Dev server proxy for the demo only (see DEMO.md): npm start -- --proxy-config proxy.demo.conf.mjs
// A transfer with the narration "Lose reply" reaches the server, but its first reply is swapped for
// a 504, as if the connection had timed out. The retry carries the same key and is left alone.
const alreadyLost = new Set();

export default {
  '/api': {
    target: 'http://localhost:8080',
    changeOrigin: true,
    configure(proxy) {
      proxy.on('proxyReq', (_proxyReq, req) => {
        if (req.method === 'POST' && req.url === '/api/v1/transfers') {
          req.demoBody = '';
          req.on('data', (chunk) => (req.demoBody += chunk));
        }
      });
      proxy.on('proxyRes', (proxyRes, req) => {
        const key = req.headers['idempotency-key'];
        if (req.demoBody?.includes('"narration":"Lose reply"') && !alreadyLost.has(key)) {
          alreadyLost.add(key);
          proxyRes.statusCode = 504;
          proxyRes.statusMessage = 'Gateway Timeout';
        }
      });
    },
  },
};
