declare const NOVA_R2_ASSET_MAP: Record<string, string> | undefined;
declare const NOVA_R2_PUBLIC_BASE_URL: string | undefined;
declare const NOVA_API_ROOT: string | undefined;

/** Resolve local website assets through the verified map; leave remote URLs intact. */
export function mediaAssetUrl(value: string | null | undefined): string {
  if (!value) return '';
  const input = value.trim();
  if (!input) return '';
  const publicMedia = input.match(/^\/api\/v1\/media\/public\/((?:products\/)?\d+)$/);
  if (publicMedia) {
    const api = typeof NOVA_API_ROOT === 'string' ? NOVA_API_ROOT : 'http://localhost:8081/api/v1';
    return `${api.replace(/\/$/, '')}/media/public/${publicMedia[1]}`;
  }
  if (/^(?:https?:)?\/\//i.test(input) || /^(?:data|blob):/i.test(input)) return input;

  const splitAt = input.search(/[?#]/);
  const path = splitAt < 0 ? input : input.slice(0, splitAt);
  const suffix = splitAt < 0 ? '' : input.slice(splitAt);
  const relativePath = path.replace(/^\/?assets\//, '').replace(/^\/+/, '');
  const map = typeof NOVA_R2_ASSET_MAP === 'undefined' ? {} : NOVA_R2_ASSET_MAP;
  const base = typeof NOVA_R2_PUBLIC_BASE_URL === 'undefined' ? '' : NOVA_R2_PUBLIC_BASE_URL;
  const objectKey = map[relativePath];
  if (!objectKey || !base.startsWith('https://')) {
    return path.startsWith('/') ? `${path}${suffix}` : `/assets/${relativePath}${suffix}`;
  }

  const encodedKey = objectKey.split('/').map(encodeURIComponent).join('/');
  return `${base.replace(/\/+$/, '')}/${encodedKey}${suffix}`;
}

/** A local copy for mapped static assets, used only if the public CDN fails. */
export function localMediaAssetUrl(value: string | null | undefined): string {
  if (!value) return '';
  const input = value.trim();
  const map = typeof NOVA_R2_ASSET_MAP === 'undefined' ? {} : NOVA_R2_ASSET_MAP;
  const base = typeof NOVA_R2_PUBLIC_BASE_URL === 'undefined' ? '' : NOVA_R2_PUBLIC_BASE_URL.replace(/\/+$/, '');
  if (base && input.startsWith(base + '/')) {
    try {
      const key = decodeURIComponent(input.slice(base.length + 1).split(/[?#]/, 1)[0]);
      const match = Object.entries(map).find(([, objectKey]) => objectKey === key);
      return match ? '/assets/' + match[0] : '';
    } catch { return ''; }
  }
  if (/^(?:https?:|data:|blob:|\/\/)/i.test(input)) return '';
  const path = input.split(/[?#]/, 1)[0];
  const relativePath = path.replace(/^\/?assets\//, '').replace(/^\/+/, '');
  return relativePath && !relativePath.split('/').includes('..') && map[relativePath]
    ? '/assets/' + relativePath : '';
}
