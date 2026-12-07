export const SOURCE_URL = 'https://github.com/thomasguillot/white-noise';
export const RELEASES_URL = 'https://github.com/thomasguillot/white-noise/releases';
export function apkUrl(versionName: string): string {
  return `${RELEASES_URL}/download/v${versionName}/white-noise-${versionName}.apk`;
}

export const FDROID_URL = '';
export const PLASTC_URL = 'https://plastc.space.fast/';
