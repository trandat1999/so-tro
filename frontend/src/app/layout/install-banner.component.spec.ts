import { TestBed } from '@angular/core/testing';
import { InstallPromptService } from '../core/pwa/install-prompt.service';
import { InstallBannerComponent } from './install-banner.component';

describe('InstallBannerComponent', () => {
  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  function offerInstall(): ReturnType<typeof vi.fn> {
    const event = new Event('beforeinstallprompt', { cancelable: true });
    const prompt = vi.fn().mockResolvedValue(undefined);
    Object.assign(event, { prompt, userChoice: Promise.resolve({ outcome: 'accepted' }) });
    window.dispatchEvent(event);
    return prompt;
  }

  it('is hidden until the browser offers installation', async () => {
    const fixture = TestBed.createComponent(InstallBannerComponent);
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('');
  });

  it('shows "Cài đặt ứng dụng", installs on tap and can be dismissed', async () => {
    TestBed.inject(InstallPromptService);
    const prompt = offerInstall();
    const fixture = TestBed.createComponent(InstallBannerComponent);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const buttons = [...el.querySelectorAll('button')];
    expect(buttons.map((b) => b.textContent?.trim())).toEqual(['Cài đặt ứng dụng', 'Để sau']);

    buttons[0].click();
    await fixture.whenStable();
    expect(prompt).toHaveBeenCalledTimes(1);
    expect(el.querySelector('.banner')).toBeNull();
  });

  it('hides after "Để sau"', async () => {
    TestBed.inject(InstallPromptService);
    offerInstall();
    const fixture = TestBed.createComponent(InstallBannerComponent);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;

    [...el.querySelectorAll('button')].find((b) => b.textContent?.includes('Để sau'))!.click();
    await fixture.whenStable();

    expect(el.querySelector('.banner')).toBeNull();
  });
});
