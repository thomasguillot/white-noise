import { hintFor, sectionFromIntersections, type Section } from '../lib/hint';

const hint = document.querySelector<HTMLAnchorElement>('[data-hint]');
const player = document.getElementById('player');
const android = document.getElementById('android');

if (hint && player && android) {
  const faces = {
    android: hint.querySelector<HTMLElement>('[data-face="to-android"]')!,
    player: hint.querySelector<HTMLElement>('[data-face="to-player"]')!,
  };
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  let section: Section = 'player';

  const render = (next: Section) => {
    section = next;
    const { target } = hintFor(next);
    hint.dataset.section = next;
    hint.setAttribute('href', `#${target}`);
    for (const [key, face] of Object.entries(faces)) {
      face.inert = key !== target;
      face.setAttribute('aria-hidden', String(key !== target));
    }
  };

  const io = new IntersectionObserver(
    (entries) => {
      const next = sectionFromIntersections(
        entries.map((entry) => ({ id: entry.target.id, isIntersecting: entry.isIntersecting })),
        section,
      );
      if (next !== section) render(next);
    },
    { rootMargin: '-50% 0px -50% 0px' },
  );
  io.observe(player);
  io.observe(android);

  hint.addEventListener('click', (event) => {
    event.preventDefault();
    const { target } = hintFor(section);
    render(target);
    const destination = document.getElementById(target)!;
    destination.scrollIntoView({ behavior: reduced.matches ? 'auto' : 'smooth' });
    destination.focus({ preventScroll: true });
  });

  render('player');
}
