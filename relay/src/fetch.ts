/** The only hosts this service ever calls. */
const ALLOWED = new Set(['sessionserver.mojang.com', 'router.huggingface.co']);

export function allowed(fetcher: typeof fetch): typeof fetch {
  return async (input, init) => {
    const url = new URL(input instanceof Request ? input.url : input);
    if (url.protocol !== 'https:' || !ALLOWED.has(url.hostname) || url.port || url.username || url.password) throw new Error('host not allowed');
    return fetcher(url, { ...init, redirect: 'error' });
  };
}
