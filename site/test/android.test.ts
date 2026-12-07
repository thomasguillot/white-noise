import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { describe, expect, it } from 'vitest';
import { androidMinimum, androidRelease, parseAndroidBuild } from '../src/lib/android';
import { apkUrl } from '../src/lib/links';
import Index from '../src/pages/index.astro';
import gradle from '../../android/app/build.gradle.kts?raw';

describe('parseAndroidBuild', () => {
  it('reads versionName and minSdk', () => {
    expect(parseAndroidBuild('minSdk = 26\n        versionName = "2.3.4"\n')).toEqual({ versionName: '2.3.4', minSdk: 26 });
  });
  it('throws when a field is missing', () => {
    expect(() => parseAndroidBuild('minSdk = 26')).toThrow();
  });
});

describe('androidRelease', () => {
  it('names the release for an API level', () => {
    expect(androidRelease(26)).toBe('8.0');
    expect(androidRelease(32)).toBe('12L');
    expect(androidRelease(36)).toBe('16');
  });
  it('throws for an unknown API level', () => {
    expect(() => androidRelease(99)).toThrow();
  });
});

describe('androidMinimum', () => {
  it('words the minimum release', () => {
    expect(androidMinimum(26)).toBe('8.0 and later');
  });
});

describe('the Android section', () => {
  it('shows the version and minimum Android from build.gradle.kts', async () => {
    const versionName = gradle.match(/versionName\s*=\s*"([^"]+)"/)![1];
    const minSdk = Number(gradle.match(/minSdk\s*=\s*(\d+)/)![1]);
    const container = await AstroContainer.create();
    const html = await container.renderToString(Index);
    expect(html).toMatch(new RegExp(`>Version</dt>\\s*<dd[^>]*>${versionName.replaceAll('.', '\\.')}</dd>`));
    expect(html).toMatch(new RegExp(`>Android</dt>\\s*<dd[^>]*>${androidMinimum(minSdk)}</dd>`));
  });
  it('links the download button to the APK for that version', async () => {
    const versionName = gradle.match(/versionName\s*=\s*"([^"]+)"/)![1];
    const container = await AstroContainer.create();
    const html = await container.renderToString(Index);
    expect(html).toContain(`href="${apkUrl(versionName)}"`);
  });
});

describe('apkUrl', () => {
  it('points at the versioned APK on the GitHub release', () => {
    expect(apkUrl('1.2.3')).toBe('https://github.com/thomasguillot/white-noise/releases/download/v1.2.3/white-noise-1.2.3.apk');
  });
});
