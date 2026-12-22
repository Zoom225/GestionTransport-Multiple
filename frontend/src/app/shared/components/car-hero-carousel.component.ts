import { DOCUMENT } from '@angular/common';
import { AfterViewInit, ChangeDetectionStrategy, Component, DestroyRef, ElementRef, computed, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LanguageService } from '../../core/i18n/language.service';

@Component({
  selector: 'app-car-hero-carousel',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [`
:host { display: block; }
.car-hero {
  position: relative;
  display: grid;
  grid-template-rows: 1fr auto;
  isolation: isolate;
  background: var(--color-primary);
  color: var(--color-surface);
  min-height: clamp(32rem, 68svh, 42rem);
  overflow: clip;
  touch-action: pan-y pinch-zoom;
}
.carousel-photo, .hero-shade, .carousel-photos { position: absolute; inset: 0; pointer-events: none; }
.carousel-photo {
  opacity: 0;
  transition: opacity 650ms cubic-bezier(.22, .61, .36, 1);
}
.carousel-photo.active { opacity: 1; }
.carousel-photo img { display: block; width: 100%; height: 100%; }
.carousel-photo img { object-fit: cover; }
.hero-shade {
  background:
    linear-gradient(90deg, #0b1c30, #092b35 32%, rgb(9 43 53 / 90%) 40%, transparent 64%),
    linear-gradient(0deg, rgb(16 36 58 / 96%), transparent 38%);
}
.hero-progress-track {
  position: absolute;
  inset: 0 0 auto;
  height: 2px;
  z-index: 1;
  background: rgb(245 247 250 / 14%);
  overflow: hidden;
}
.hero-progress-bar {
  height: 100%;
  background: var(--color-accent);
  transform-origin: left;
  animation: progressTick var(--carousel-period) linear infinite;
}
.hero-progress-track.paused .hero-progress-bar { animation: none; transform: scaleX(0); }
@keyframes progressTick { from { transform: scaleX(0); } to { transform: scaleX(1); } }
.hero-inner, .hero-footer {
  position: relative;
  width: min(1312px, calc(100% - var(--space-gutter) * 2));
  margin-inline: auto;
}
.hero-inner {
  display: flex;
  align-items: center;
  padding-block: clamp(3rem, 9vw, 7.5rem) 2.5rem;
}

.hero-copy { max-width:min(48vw, 710px); }
.carousel-photos { left:32%; }
.carousel-photo img { object-position:center; }
.city {
  position:absolute; top:10%; right:7%; display:flex; align-items:center; gap:.6rem;
  padding:.55rem 1rem; border:1px solid #ffffff80; border-radius:2rem;
  background:#082334dc; color:white; font-size:.9rem; font-weight:700;
}
.city::before { content:''; width:.6rem; height:.6rem; border-radius:50%; background:#ffad43; }
.vehicle {
  position:absolute; right:6%; bottom:21%; width:min(62%, 33rem);
  border-radius:1.6rem; border:3px solid #ffffffdd; overflow:hidden;
  box-shadow:0 15px 40px #001c3380; background:#0b2132;
  display:flex; flex-direction:column;
}
.vehicle .model-photo {
  aspect-ratio:1.81; background-position:center 73%; background-size:cover;
}
.vehicle strong {
  display:flex; align-items:center; gap:.65rem; padding:.75rem 1rem;
  color:white; background:#0b2637; font-size:1.12rem;
}
.vehicle .doors {
  margin-left:auto; background:#ffbe61; color:#102337; padding:.25rem .65rem;
  font-size:.8rem; border-radius:1rem; white-space:nowrap; letter-spacing:0;
}
.vehicle strong::before {
  content:''; width:1.6rem; height:.95rem; border-radius:3px;
  background:linear-gradient(90deg,#ff953e 33%,white 33% 66%,#00ad79 66%);
}
.photo-credit a { color:white; text-decoration:underline; text-underline-offset:3px; }
.carousel-photo::before {
  content:''; position:absolute; inset:0;
  background:linear-gradient(transparent 46%,#07213180 65%,#0d2435e8 80%,#081e2f);
}
@media (prefers-reduced-motion:no-preference) {
  .carousel-photo { transform:translateX(5%); transition:opacity .7s ease, transform .9s ease-out; }
  .carousel-photo.active { transform:translateX(0); }
}
.hero-eyebrow {
  display: flex;
  align-items: center;
  gap: .7rem;
  color: var(--ui-hero-accent);
  text-transform: uppercase;
  letter-spacing: .17em;
  font-size: .74rem;
  font-weight: 750;
  margin: 0 0 1.35rem;
}
.hero-eyebrow::before { content: ''; width: 1.7rem; height: 2px; background: var(--color-accent); }
h1 {
  font-size: clamp(2.4rem, 4.65vw, 4.5rem);
  font-weight: 770;
  line-height: .99;
  letter-spacing: -.045em;
  margin: 0;
  text-wrap: balance;
}
h1 em { display: block; font-style: normal; color: #ffcb83; }
.hero-lead {
  font-size: clamp(1rem, 1.45vw, 1.19rem);
  max-width: 40ch;
  line-height: 1.6;
  color: var(--color-surface);
  margin: 1.45rem 0 1.85rem;
}
.hero-actions, .hero-trust { display: flex; flex-wrap: wrap; gap: .7rem; }
.hero-actions a {
  display: inline-flex;
  min-height: 52px;
  align-items: center;
  justify-content: center;
  gap: .75rem;
  padding: .7rem 1.2rem;
  border: 1px solid transparent;
  border-radius: var(--ui-radius-button);
  font-weight: 750;
  text-decoration: none;
  transition: background var(--ui-motion), box-shadow var(--ui-motion), transform var(--ui-motion);
}
.hero-actions .hero-primary { color: #10243a; background: #ffad43; border-color: transparent; box-shadow: var(--ui-shadow-action); }
.hero-actions .hero-secondary { color: var(--color-surface); border-color: rgb(245 247 250 / 58%); background: rgb(16 36 58 / 36%); }
.hero-trust {
  margin: 1.55rem 0 0;
  padding: 0;
  gap: .5rem 1.1rem;
  font-size: .8rem;
  color: var(--color-surface);
}
.hero-trust span { display: inline-flex; gap: .35rem; align-items: center; }
.hero-trust b { display:grid; place-items:center; width:1.2rem; height:1.2rem; border-radius:50%; color:#91f5ca; background:#064c41; }
.hero-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: .7rem 1rem;
  flex-wrap: wrap;
  padding-bottom: 4.35rem;
}
.photo-credit { display: grid; gap: .12rem; font-size: .72rem; margin: 0; color: var(--color-surface); }

.carousel-controls, .carousel-arrows, .carousel-dots { display: flex; align-items: center; }
.carousel-controls { flex-wrap: wrap; gap: .3rem .75rem; }
.carousel-arrows { gap: .35rem; }
.carousel-controls button {
  display: grid;
  place-items: center;
  width: 44px;
  min-width: 44px;
  height: 44px;
  padding: 0;
  border-radius: 50%;
  color: var(--color-surface);
  border: 1px solid rgb(245 247 250 / 54%);
  background: rgb(16 36 58 / 78%);
  cursor: pointer;
  transition: background var(--ui-motion), border-color var(--ui-motion), transform var(--ui-motion);
}
.carousel-controls button:disabled { cursor: not-allowed; opacity: .65; }
.carousel-dots button { background: transparent; border-color: transparent; border-radius: 10px; }
.carousel-dots span { width: 8px; height: 8px; border-radius: 9px; background: var(--color-surface); transition: width var(--ui-motion), background var(--ui-motion); }
.carousel-dots [aria-current=true] span { width: 24px; background: var(--color-accent); }
.car-hero :focus-visible { outline-color: var(--ui-hero-accent); outline-offset: 3px; }
.visually-hidden { position: absolute; width: 1px; height: 1px; margin: -1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
@media (hover: hover) {
  .hero-actions .hero-primary:hover { background: #ffcc81; }
  .hero-secondary:hover, .carousel-controls button:hover:not(:disabled) { background: var(--ui-primary-strong); border-color: var(--color-surface); }
  .hero-actions a:hover { transform: translateY(-2px); }
}
.hero-actions a:active { transform: translateY(0); }
@media (prefers-reduced-motion: no-preference) {
  .hero-copy { animation: hero-enter 480ms var(--ease-ui) both; }
}
@keyframes hero-enter { from { opacity: .84; transform: translateY(10px); } to { opacity: 1; transform: translateY(0); } }

@media (max-width: 900px) {
  .car-hero { min-height: auto; }

  .carousel-photos { inset:0 0 auto; height:clamp(13rem,56vw,22rem); }

  .vehicle { width:min(61%, 22rem); bottom:8%; right:4%; border-radius:1rem; border-width:2px; }
  .vehicle strong { font-size:.81rem; padding:.4rem .5rem; gap:.3rem; }
  .vehicle .doors { font-size:.68rem; padding:.2rem .38rem; }
  .city { top:5%; left:4%; right:auto; padding:.35rem .7rem; font-size:.74rem; }
  .hero-shade { background:linear-gradient(transparent 88%,#0b2132); height:clamp(13rem,56vw,22rem); }
  .car-hero { background:#0b2132; }
  .hero-copy { max-width:100%; }
  .hero-inner { padding-block:clamp(12rem,53vw,21rem) 1rem; align-items:start; }
  h1 { font-size: clamp(2.63rem, 10vw, 4.3rem); }
  .hero-eyebrow { margin-bottom: .95rem; font-size: .68rem; letter-spacing: .12em; }
  .hero-lead { margin: 1rem 0 1.2rem; max-width: 36ch; }
  .hero-actions { max-width: 29rem; }
  .hero-actions a { flex: 1 0 min(100%, 14rem); }
  .hero-trust { margin-top: 1rem; text-shadow: 0 1px 4px var(--color-primary); }
  .hero-footer { padding-bottom: 2.65rem; }
}
@media (max-width: 420px) {
  .vehicle strong::before { display:none; }
}
@media (max-width: 365px) {
  .carousel-controls { justify-content: space-between; width: 100%; gap: .15rem; }
  .carousel-arrows { gap: .15rem; }
  .carousel-dots button { width: 36px; min-width: 36px; }
}
@media (prefers-reduced-motion: reduce) {
  .hero-actions a:hover { transform: none; }
  .hero-progress-bar { animation: none; transform: scaleX(0); }
}
  `],
  template: `
    <section class="car-hero" role="region" [attr.aria-label]="language.t('carousel.label')"
      [attr.aria-roledescription]="language.t('carousel.description')"
      [style.--carousel-period]="rotationMs + 'ms'"
      (pointerenter)="onHover($event)" (pointerleave)="hovered.set(false)"
      (pointerdown)="beginSwipe($event)" (pointerup)="endSwipe($event)" (pointercancel)="cancelSwipe()"
      (focusin)="onFocus($event)" (keydown)="onKey($event)">
      <div class="hero-progress-track" [class.paused]="!canRotate()" aria-hidden="true">
        <div class="hero-progress-bar"></div>
      </div>
      <div class="carousel-photos" aria-live="off">
        @for (slide of slides; track slide.name; let i = $index) {
          @if (prepared().has(i)) {
            <div class="carousel-photo" [class.active]="current() === i" [attr.aria-hidden]="current() !== i"
              role="group" [attr.aria-roledescription]="language.t('carousel.slide')"
              [attr.aria-label]="language.t('carousel.position', {current: i + 1, total: slides.length})">
              <img [src]="failed().has(i) ? 'images/mobilite-transport.svg' : 'images/hero/' + slide.name + '.webp'"
                width="1280" height="853" [alt]="failed().has(i) ? language.t('design.carAlt') : slide.city"
                [attr.loading]="i === 0 ? 'eager' : 'lazy'" [attr.fetchpriority]="i === 0 ? 'high' : 'low'"
                decoding="async" (load)="onImageLoad(i)" (error)="onImageError(i)" />
              @if (!failed().has(i)) {
                <span class="city" aria-hidden="true">{{ slide.city }}</span>
                <span class="vehicle">
                  <span class="model-photo" [style.background-image]="'url(images/hero/' + slide.photo + '.jpg)'"></span>
                  <strong>{{ slide.model }} <span class="doors">{{ language.t('carousel.doors') }}</span></strong>
                </span>
              }
            </div>
          }
        }
      </div>
      <div class="hero-shade" aria-hidden="true"></div>
      <div class="hero-inner">
        <div class="hero-copy">
          <p class="hero-eyebrow">{{ language.t('transport.eyebrow') }}</p>
          <h1>{{ language.t('transport.together') }} <em>{{ language.t('transport.simply') }}</em></h1>
          <p class="hero-lead">{{ language.t('carousel.subtitle') }}</p>
          <div class="hero-actions">
            <a href="#recherche" class="hero-primary">{{ language.t('transport.search') }} <span aria-hidden="true">↓</span></a>
            <a routerLink="/voyageur/trajets/new" class="hero-secondary">{{ language.t('carousel.propose') }} <span aria-hidden="true">↗</span></a>
          </div>
          <div class="hero-trust">
            <span><b aria-hidden="true">✓</b> {{ language.t('transport.driverKnown') }}</span>
            <span><b aria-hidden="true">✓</b> {{ language.t('transport.maximum') }}</span>
            <span><b aria-hidden="true">✓</b> {{ language.t('transport.price') }}</span>
          </div>
        </div>
      </div>

      <div class="hero-footer">
        <p class="photo-credit">
          {{ language.t('carousel.illustration') }}
          <span><a [href]="slides[current()].source" target="_blank" rel="noopener">{{ slides[current()].author }}</a>
          · <a [href]="slides[current()].license" target="_blank" rel="noopener">{{ slides[current()].terms }}</a></span>
        </p>
        <div class="carousel-controls" role="group" [attr.aria-label]="language.t('carousel.controls')">
          <div class="carousel-arrows">
            <button type="button" class="carousel-previous" (click)="select(current() - 1)" [attr.aria-label]="language.t('carousel.previous')"><span aria-hidden="true">←</span></button>
            <button type="button" class="carousel-pause" (click)="toggleRotation()" [disabled]="reducedMotion()"
              [attr.aria-label]="language.t(reducedMotion() ? 'carousel.motionOff' : paused() ? 'carousel.play' : 'carousel.pause')">
              <span aria-hidden="true">{{ paused() || reducedMotion() ? '▶' : 'Ⅱ' }}</span>
            </button>
            <button type="button" class="carousel-next" (click)="select(current() + 1)" [attr.aria-label]="language.t('carousel.next')"><span aria-hidden="true">→</span></button>
          </div>
          <div class="carousel-dots" role="group" [attr.aria-label]="language.t('carousel.pagination')">
            @for (slide of slides; track slide.name; let i = $index) {
              <button type="button" (click)="select(i)" [attr.aria-current]="current() === i ? 'true' : null"
                [attr.aria-label]="language.t('carousel.goTo', {current: i + 1, total: slides.length})"><span aria-hidden="true"></span></button>
            }
          </div>
        </div>
      </div>
      <p class="visually-hidden" role="status" aria-live="polite" aria-atomic="true">{{ announcement() }}</p>
    </section>
  `,
})
export class CarHeroCarouselComponent implements AfterViewInit {
  readonly language = inject(LanguageService);
  private readonly document = inject(DOCUMENT);
  private readonly destroyRef = inject(DestroyRef);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private swipeStart?: { pointerId: number; x: number; y: number };
  readonly rotationMs = 6000;
  readonly slides = [
    {name:'abidjan-plateau', city:'Abidjan · Plateau', photo:'clio', model:'Renault Clio',
      author:'Alexander-93', source:'https://commons.wikimedia.org/wiki/File:Renault_Clio_V_1X7A1979.jpg',
      terms:'CC BY-SA 4.0', license:'https://creativecommons.org/licenses/by-sa/4.0/'},
    {name:'san-pedro', city:'San-Pédro', photo:'308', model:'Peugeot 308',
      author:'Rutger van der Maar', source:'https://commons.wikimedia.org/wiki/File:Peugeot_308_%28front%29.jpg',
      terms:'CC BY 2.0', license:'https://creativecommons.org/licenses/by/2.0/'},
    {name:'bouake', city:'Bouaké', photo:'c3', model:'Citroën C3',
      author:'MichalPL', source:'https://commons.wikimedia.org/wiki/File:Citro%C3%ABn_C3_%283rd_generation%29.jpg',
      terms:'CC BY-SA 4.0', license:'https://creativecommons.org/licenses/by-sa/4.0/'},
    {name:'yamoussoukro', city:'Yamoussoukro', photo:'yaris', model:'Toyota Yaris',
      author:'Andra Febrian', source:'https://commons.wikimedia.org/wiki/File:Toyota_Yaris_2020_%28XP210%2C_Japan%29_front_view.jpg',
      terms:'CC BY-SA 4.0', license:'https://creativecommons.org/licenses/by-sa/4.0/'},
  ] as const;
  readonly current = signal(0);
  readonly paused = signal(false);
  readonly hovered = signal(false);
  readonly inViewport = signal(true);
  readonly hidden = signal(this.document.hidden);
  readonly reducedMotion = signal(false);
  readonly prepared = signal<ReadonlySet<number>>(new Set([0]));
  readonly failed = signal<ReadonlySet<number>>(new Set());
  readonly announcement = signal('');
  readonly canRotate = computed(() =>
    !this.paused() && !this.hovered() && this.inViewport() && !this.hidden() && !this.reducedMotion(),
  );

  constructor() {
    const motion = typeof window.matchMedia === 'function' ? window.matchMedia('(prefers-reduced-motion: reduce)') : null;
    this.reducedMotion.set(motion?.matches ?? false);
    const onMotion = (event: MediaQueryListEvent) => this.reducedMotion.set(event.matches);
    const onVisibility = () => this.hidden.set(this.document.hidden);
    motion?.addEventListener('change', onMotion);
    this.document.addEventListener('visibilitychange', onVisibility);
    this.destroyRef.onDestroy(() => {
      motion?.removeEventListener('change', onMotion);
      this.document.removeEventListener('visibilitychange', onVisibility);
    });
    effect((onCleanup) => {
      if (!this.canRotate()) return;
      const timer = window.setInterval(() => this.advance(this.current() + 1), this.rotationMs);
      onCleanup(() => window.clearInterval(timer));
    });
  }

  ngAfterViewInit(): void {
    if (typeof IntersectionObserver === 'undefined') return;
    const observer = new IntersectionObserver(([entry]) => {
      this.inViewport.set(entry.isIntersecting && entry.intersectionRatio >= .25);
    }, { threshold: .25 });
    observer.observe(this.host.nativeElement);
    this.destroyRef.onDestroy(() => observer.disconnect());
  }



  pause(): void { this.paused.set(true); }

  onHover(event: PointerEvent): void {
    if (event.pointerType !== 'touch') this.hovered.set(true);
  }

  onFocus(event: FocusEvent): void {
    if (!(event.relatedTarget instanceof Node) || !this.host.nativeElement.contains(event.relatedTarget)) {
      this.pause();
    }
  }

  beginSwipe(event: PointerEvent): void {
    if (event.pointerType !== 'touch' || (event.target instanceof Element && event.target.closest('button, a'))) return;
    this.swipeStart = { pointerId: event.pointerId, x: event.clientX, y: event.clientY };
  }

  cancelSwipe(): void { this.swipeStart = undefined; }

  endSwipe(event: PointerEvent): void {
    const start = this.swipeStart;
    this.cancelSwipe();
    if (!start || start.pointerId !== event.pointerId) return;
    const horizontal = event.clientX - start.x;
    const vertical = event.clientY - start.y;
    if (Math.abs(horizontal) >= 50 && Math.abs(horizontal) > Math.abs(vertical) * 1.35) {
      this.select(this.current() + (horizontal < 0 ? 1 : -1));
    }
  }

  // Commande la pause ou la reprise du carrousel.
  toggleRotation(): void {
    if (!this.reducedMotion()) this.paused.update(paused => !paused);
  }

  // Affiche le visuel choisi et annonce sa position aux lecteurs d’écran.
  select(index: number): void {
    this.pause();
    this.advance(index);
    this.announcement.set(this.language.t('carousel.position', {current:this.current()+1, total:this.slides.length}));
  }

  onKey(event: KeyboardEvent): void {
    const index = event.key === 'ArrowLeft' ? this.current()-1 : event.key === 'ArrowRight' ? this.current()+1
      : event.key === 'Home' ? 0 : event.key === 'End' ? this.slides.length-1 : null;
    if (index === null) return;
    event.preventDefault(); this.select(index);
  }

  onImageLoad(index: number): void {
    if (index === this.current()) this.prepare((index + 1) % this.slides.length);
  }

  // Remplace une photo indisponible par une illustration locale.
  onImageError(index: number): void {
    this.failed.update(values => new Set([...values,index]));
  }

  // Passe à la diapositive suivante et revient au début après la dernière voiture.
  private advance(index: number): void {
    const next = (index + this.slides.length) % this.slides.length;
    this.prepare(next); this.current.set(next);
  }

  private prepare(index: number): void {
    if (!this.prepared().has(index)) this.prepared.update(values => new Set([...values,index]));
  }
}
