const RELEASES: Record<number, string> = {
  26: '8.0',
  27: '8.1',
  28: '9',
  29: '10',
  30: '11',
  31: '12',
  32: '12L',
  33: '13',
  34: '14',
  35: '15',
  36: '16',
  37: '17',
};

export interface AndroidBuild {
  versionName: string;
  minSdk: number;
}

export function parseAndroidBuild(source: string): AndroidBuild {
  const versionName = source.match(/^\s*versionName\s*=\s*"([^"]+)"/m)?.[1];
  const minSdk = source.match(/^\s*minSdk\s*=\s*(\d+)/m)?.[1];
  if (!versionName || !minSdk) throw new Error('versionName or minSdk missing from build.gradle.kts');
  return { versionName, minSdk: Number(minSdk) };
}

export function androidRelease(minSdk: number): string {
  const release = RELEASES[minSdk];
  if (!release) throw new Error(`No Android release name for API level ${minSdk}`);
  return release;
}

export function androidMinimum(minSdk: number): string {
  return `${androidRelease(minSdk)} and later`;
}
