import { TestBed } from '@angular/core/testing';
import { DISMISS_DAYS, InstallPromptService } from './install-prompt.service';

function fireInstallPrompt(outcome: 'accepted' | 'dismissed' = 'accepted') {
  const event = new Event('beforeinstallprompt', { cancelable: true });
  const prompt = vi.fn().mockResolvedValue(undefined);
  Object.assign(event, { prompt, userChoice: Promise.resolve({ outcome }) });
  window.dispatchEvent(event);
  return { event, prompt };
}

describe('InstallPromptService', () => {
  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  it('cannot install until the browser offers it, then shows and takes over the prompt', () => {
    const service = TestBed.inject(InstallPromptService);
    expect(service.canInstall()).toBe(false);

    const { event } = fireInstallPrompt();

    expect(service.canInstall()).toBe(true);
    expect(event.defaultPrevented).toBe(true);
  });

  it('opens the OS install dialog once and then hides the banner', async () => {
    const service = TestBed.inject(InstallPromptService);
    const { prompt } = fireInstallPrompt();

    await service.install();

    expect(prompt).toHaveBeenCalledTimes(1);
    expect(service.canInstall()).toBe(false);
    await service.install();
    expect(prompt).toHaveBeenCalledTimes(1);
  });

  it('hides the banner after "Để sau" and remembers it', () => {
    const service = TestBed.inject(InstallPromptService);
    fireInstallPrompt();

    service.dismiss();

    expect(service.canInstall()).toBe(false);
    expect(Number(localStorage.getItem('sotro.installPromptDismissedAt'))).toBeGreaterThan(0);
  });

  it('stays hidden for a recently dismissed user but shows again after the quiet period', () => {
    const day = 24 * 60 * 60 * 1000;
    localStorage.setItem('sotro.installPromptDismissedAt', String(Date.now() - 2 * day));
    TestBed.resetTestingModule();
    const recent = TestBed.inject(InstallPromptService);
    fireInstallPrompt();
    expect(recent.canInstall()).toBe(false);

    localStorage.setItem(
      'sotro.installPromptDismissedAt',
      String(Date.now() - (DISMISS_DAYS + 1) * day),
    );
    TestBed.resetTestingModule();
    const old = TestBed.inject(InstallPromptService);
    fireInstallPrompt();
    expect(old.canInstall()).toBe(true);
  });

  it('hides the banner once the app is installed', () => {
    const service = TestBed.inject(InstallPromptService);
    fireInstallPrompt();

    window.dispatchEvent(new Event('appinstalled'));

    expect(service.canInstall()).toBe(false);
  });
});
